package com.speedreader.app.domain.rsvp

/** Width and focal-glyph measurements taken at the same reference font size. */
data class RsvpGroupMeasurement(
    val textWidthPx: Float,
    val focalGlyphCenterPx: Float,
    val textHeightPx: Float = 0f
) {
    init {
        require(textWidthPx >= 0f)
        require(focalGlyphCenterPx >= 0f)
        require(textHeightPx >= 0f)
    }
}

data class RsvpPageRange(val startIndex: Int, val endExclusiveIndex: Int) {
    init {
        require(startIndex >= 0)
        require(endExclusiveIndex >= startIndex)
    }
}

data class RsvpPageTypographyPlan(
    val pageRange: RsvpPageRange,
    val fontSizeSp: Float,
    val chunks: List<RsvpChunk>,
    /** Single-word constraints that prevent this page from being rendered larger. */
    val fontSizeLimiters: List<RsvpChunk> = emptyList()
) {
    init {
        require(fontSizeSp > 0f)
        if (pageRange.startIndex < pageRange.endExclusiveIndex) {
            require(chunks.isNotEmpty())
            var expectedStart = pageRange.startIndex
            chunks.forEach { chunk ->
                require(chunk.startIndex == expectedStart)
                require(chunk.endExclusiveIndex > chunk.startIndex)
                require(chunk.endExclusiveIndex <= pageRange.endExclusiveIndex)
                expectedStart = chunk.endExclusiveIndex
            }
            require(expectedStart == pageRange.endExclusiveIndex)
        } else {
            require(chunks.isEmpty())
        }
    }
}

data class RsvpMeasuredChunk(
    val chunk: RsvpChunk,
    val measurement: RsvpGroupMeasurement,
    val splitCandidates: List<RsvpMeasuredChunk> = emptyList()
)

/** Word offsets of one contiguous candidate group inside a measured playback group. */
data class RsvpWordRange(val startOffset: Int, val endExclusiveOffset: Int) {
    init {
        require(startOffset >= 0)
        require(endExclusiveOffset > startOffset)
    }
}

/**
 * Enumerates the contiguous word ranges that may replace one playback group.
 *
 * Every range is produced exactly once and the whole group is included, so callers can measure
 * each layout a single time and reuse the full-group result as the group's own measurement.
 */
object RsvpSubgroupPlanner {
    fun contiguousRanges(wordCount: Int): List<RsvpWordRange> {
        if (wordCount <= 0) return emptyList()
        return buildList {
            for (startOffset in 0 until wordCount) {
                for (endExclusiveOffset in startOffset + 1..wordCount) {
                    add(RsvpWordRange(startOffset, endExclusiveOffset))
                }
            }
        }
    }
}

/** Deterministic RSVP page typography calculations; one size is shared by every group on a page. */
object RsvpTypographyCalculator {
    const val MIN_READABLE_FONT_SIZE_SP = 16f
    const val MAX_FONT_SIZE_SP = 80f

    /**
     * Chooses one font size that fits every supplied measured group. RSVP Auto Fit supplies only
     * the current page's planned groups. Widths and focal offsets must be measured at
     * [referenceFontSizeSp] with the active font, weight, and styled text. If a single token cannot
     * fit at the recommended minimum, the result is allowed below that minimum (down to 1sp)
     * rather than clipping or dropping text.
     */
    fun calculateSessionFontSize(
        groups: List<RsvpGroupMeasurement>,
        viewportWidthPx: Float,
        markerXPx: Float,
        horizontalPaddingPx: Float,
        availableHeightPx: Float = Float.POSITIVE_INFINITY,
        referenceFontSizeSp: Float = MAX_FONT_SIZE_SP,
        minimumFontSizeSp: Float = MIN_READABLE_FONT_SIZE_SP,
        maximumFontSizeSp: Float = MAX_FONT_SIZE_SP,
        safetyFactor: Float = 0.99f
    ): Float {
        require(viewportWidthPx >= 0f)
        require(referenceFontSizeSp > 0f)
        require(minimumFontSizeSp > 0f)
        require(maximumFontSizeSp >= minimumFontSizeSp)
        require(safetyFactor in 0f..1f)
        if (groups.isEmpty() || viewportWidthPx <= 0f) return minimumFontSizeSp

        val leftAvailable = (markerXPx - horizontalPaddingPx).coerceAtLeast(0f)
        val rightAvailable = (viewportWidthPx - horizontalPaddingPx - markerXPx).coerceAtLeast(0f)
        var largestScaleThatFits = Float.POSITIVE_INFINITY

        for (group in groups) {
            val focal = group.focalGlyphCenterPx.coerceIn(0f, group.textWidthPx)
            val leftExtent = focal
            val rightExtent = group.textWidthPx - focal
            if (leftExtent > 0f) largestScaleThatFits = minOf(largestScaleThatFits, leftAvailable / leftExtent)
            if (rightExtent > 0f) largestScaleThatFits = minOf(largestScaleThatFits, rightAvailable / rightExtent)
            if (group.textHeightPx > 0f && availableHeightPx.isFinite()) {
                largestScaleThatFits = minOf(largestScaleThatFits, availableHeightPx / group.textHeightPx)
            }
        }

        if (!largestScaleThatFits.isFinite()) return maximumFontSizeSp
        val fitted = referenceFontSizeSp * largestScaleThatFits * safetyFactor
        // The readability minimum is advisory: an unusually long token may require a smaller size.
        return fitted.coerceIn(1f, maximumFontSizeSp)
    }

    /**
     * Builds one page-locked plan from groups measured at the same reference size and styled with
     * the active font, weight, letter spacing, and annotated/bionic text. It first finds the largest
     * size that can fit every word, then partitions oversized playback groups at word boundaries,
     * preferring the largest fitting contiguous groups at that size. This avoids shrinking a page
     * just to preserve an oversized multi-word RSVP group.
     */
    fun calculatePagePlan(
        pageRange: RsvpPageRange,
        measuredGroups: List<RsvpMeasuredChunk>,
        viewportWidthPx: Float,
        markerXPx: Float,
        horizontalPaddingPx: Float,
        availableHeightPx: Float,
        referenceFontSizeSp: Float = MAX_FONT_SIZE_SP,
        minimumFontSizeSp: Float = MIN_READABLE_FONT_SIZE_SP,
        maximumFontSizeSp: Float = MAX_FONT_SIZE_SP,
        safetyFactor: Float = 1f
    ): RsvpPageTypographyPlan {
        require(referenceFontSizeSp > 0f)
        val splitOptions = measuredGroups.map { group ->
            val candidates = (group.splitCandidates + group).distinctBy {
                it.chunk.startIndex to it.chunk.endExclusiveIndex
            }
            val singleWordCandidates = (group.chunk.startIndex until group.chunk.endExclusiveIndex).mapNotNull { start ->
                candidates.firstOrNull {
                    it.chunk.startIndex == start && it.chunk.endExclusiveIndex == start + 1
                }
            }
            val canPartitionAtEveryWord = singleWordCandidates.size == group.chunk.size
            val options = if (canPartitionAtEveryWord) candidates else listOf(group)
            val sizeConstraints = if (canPartitionAtEveryWord) singleWordCandidates else listOf(group)
            Triple(group, options, sizeConstraints)
        }

        // Any partition must still display every individual word. These are the true lower bounds;
        // using the original multi-word measurements here would shrink the page unnecessarily.
        val sizeConstraints = splitOptions.flatMap { it.third }
        val size = calculateSessionFontSize(
            groups = sizeConstraints.map { it.measurement },
            viewportWidthPx = viewportWidthPx,
            markerXPx = markerXPx,
            horizontalPaddingPx = horizontalPaddingPx,
            availableHeightPx = availableHeightPx,
            referenceFontSizeSp = referenceFontSizeSp,
            minimumFontSizeSp = minimumFontSizeSp,
            maximumFontSizeSp = maximumFontSizeSp,
            safetyFactor = safetyFactor
        )

        val planned = mutableListOf<RsvpMeasuredChunk>()
        for ((group, options, _) in splitOptions) {
            if (options.size == 1) {
                planned += group
                continue
            }
            var cursor = group.chunk.startIndex
            while (cursor < group.chunk.endExclusiveIndex) {
                val candidate = options
                    .asSequence()
                    .filter { it.chunk.startIndex == cursor && it.chunk.endExclusiveIndex <= group.chunk.endExclusiveIndex }
                    .sortedByDescending { it.chunk.endExclusiveIndex }
                    .firstOrNull { fitsAtSize(
                        it.measurement, size, referenceFontSizeSp,
                        viewportWidthPx, markerXPx, horizontalPaddingPx, availableHeightPx
                    ) }
                    ?: error("Missing fitting single-word fallback at index $cursor")
                planned += candidate
                cursor = candidate.chunk.endExclusiveIndex
            }
        }

        val limiterChunks = if (size < maximumFontSizeSp) {
            sizeConstraints.filter {
                !fitsAtSize(
                    it.measurement, size + 0.01f, referenceFontSizeSp,
                    viewportWidthPx, markerXPx, horizontalPaddingPx, availableHeightPx
                )
            }.map { it.chunk }.distinctBy { it.startIndex to it.endExclusiveIndex }
        } else emptyList()
        val chunksByStart = planned.groupBy { it.chunk.startIndex }.mapValues { (_, alternatives) ->
            alternatives.maxBy { it.chunk.endExclusiveIndex }.chunk
        }
        return RsvpPageTypographyPlan(
            pageRange = pageRange,
            fontSizeSp = size,
            chunks = chunksByStart.toSortedMap().values.toList(),
            fontSizeLimiters = limiterChunks
        )
    }

    private fun fitsAtSize(
        group: RsvpGroupMeasurement,
        fontSizeSp: Float,
        referenceFontSizeSp: Float,
        viewportWidthPx: Float,
        markerXPx: Float,
        horizontalPaddingPx: Float,
        availableHeightPx: Float
    ): Boolean {
        val scale = fontSizeSp / referenceFontSizeSp
        val focal = group.focalGlyphCenterPx * scale
        val width = group.textWidthPx * scale
        val height = group.textHeightPx * scale
        return markerXPx - focal >= horizontalPaddingPx &&
            markerXPx + (width - focal) <= viewportWidthPx - horizontalPaddingPx &&
            height <= availableHeightPx
    }

    /** Places the selected focal glyph center on the fixed marker, with no edge clamping. */
    fun textStartX(markerXPx: Float, focalGlyphCenterPx: Float): Float = markerXPx - focalGlyphCenterPx

    /** Checks both asymmetric extents against the padded viewport. */
    fun overflows(
        group: RsvpGroupMeasurement,
        viewportWidthPx: Float,
        markerXPx: Float,
        horizontalPaddingPx: Float
    ): Boolean {
        val startX = textStartX(markerXPx, group.focalGlyphCenterPx)
        return startX < horizontalPaddingPx || startX + group.textWidthPx > viewportWidthPx - horizontalPaddingPx
    }
}
