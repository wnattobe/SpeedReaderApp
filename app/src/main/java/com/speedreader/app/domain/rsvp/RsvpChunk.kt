package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.text.graphemeRanges
import com.speedreader.app.domain.text.isWhitespaceAt

data class RsvpChunk(
    val startIndex: Int,
    val words: List<String>,
    val endExclusiveIndex: Int
) {
    init {
        require(startIndex >= 0) { "Chunk start index must not be negative: $startIndex" }
        require(endExclusiveIndex >= startIndex) {
            "Chunk end $endExclusiveIndex must not precede start $startIndex"
        }
        // Tiling guarantee: a chunk covers exactly its index range with one word per index. A
        // chunk that silently dropped words (for example across a document index gap) would
        // desynchronise playback from the typography planner and break Auto Fit page tiling.
        require(words.size == endExclusiveIndex - startIndex) {
            "Chunk [$startIndex, $endExclusiveIndex) must hold ${endExclusiveIndex - startIndex} " +
                "words but held ${words.size}"
        }
    }

    val size: Int get() = words.size
    val text: String get() = words.joinToString(" ")
}

data class RsvpFocalGlyph(
    val startIndex: Int,
    val endExclusive: Int,
    val selectedCharacter: String = ""
)

sealed interface RsvpAnchor {
    val focalGlyph: RsvpFocalGlyph

    /**
     * Single-word mode: align the visual center of the ORP character to the focus marker.
     */
    data class OrpChar(
        val charIndex: Int,
        override val focalGlyph: RsvpFocalGlyph = RsvpFocalGlyph(charIndex, charIndex + 1)
    ) : RsvpAnchor

    /**
     * Three-word mode: align the visual center of the middle word (or its ORP character) to the focus marker.
     */
    data class WordSpan(
        val startChar: Int,
        val endCharExclusive: Int,
        val orpCharIndex: Int = startChar,
        override val focalGlyph: RsvpFocalGlyph = RsvpFocalGlyph(orpCharIndex, orpCharIndex + 1)
    ) : RsvpAnchor

    /**
     * Two-word / Multi-word / Smart Group mode:
     * Contains candidate ORP character indices for each word in the group,
     * ensuring the layout aligns to a real visible character (never whitespace).
     */
    data class MultiWord(
        val candidateOrpIndices: List<Int>,
        val wordCharRanges: List<IntRange> = emptyList(),
        val selectedFocalIndex: Int = candidateOrpIndices.firstOrNull() ?: 0,
        override val focalGlyph: RsvpFocalGlyph = RsvpFocalGlyph(selectedFocalIndex, selectedFocalIndex + 1)
    ) : RsvpAnchor

    /**
     * Two-word / Multi-word fallback: align the visual center of the entire rendered group
     * (resolved at layout time to the nearest visible non-whitespace glyph).
     */
    data object GroupCenter : RsvpAnchor {
        override val focalGlyph: RsvpFocalGlyph = RsvpFocalGlyph(0, 1)
    }
}

object RsvpChunkManager {

    // Regex to match sentence end even with trailing quotes/brackets: e.g. "dedi.", 'gitti."', 'oldu!)', "«hayır!»"
    private val SENTENCE_END_REGEX = Regex(".*[.!?…][\"'’‘”»)\\]}]*$")
    private val CLAUSE_END_REGEX = Regex(".*[,;:][\"'’‘”»)\\]}]*$")

    // Common abbreviations that end in dot but should not trigger a sentence break
    private val ABBREVIATIONS = setOf(
        "dr.", "prof.", "vb.", "vs.", "sn.", "no.", "av.", "cad.", "sok.", "st.", "jr.", "mr.", "mrs.", "ms."
    )

    /**
     * Whether [word] closes a sentence, honouring the abbreviation whitelist and trailing closing
     * quotes/brackets. Shared by the chunker and the sentence-seek navigation so both agree on
     * what a sentence boundary is.
     */
    fun isSentenceEnding(word: String): Boolean {
        val clean = word.trim().lowercase()
        if (clean in ABBREVIATIONS) return false
        return word.matches(SENTENCE_END_REGEX)
    }

    /**
     * Computes the word chunk to display starting from [startIndex] based on [chunkMode].
     */
    fun computeChunk(
        document: ParsedDocument,
        startIndex: Int,
        chunkMode: String
    ): RsvpChunk {
        val total = document.totalWords
        if (total <= 0) return RsvpChunk(0, emptyList(), 0)

        // Documents are normalised to gap-free indices, but a defensive lookup keeps the chunk
        // contract true even for a document that still contains an index gap: start at the next
        // real word instead of emitting a chunk whose span is larger than its word list.
        val start = firstWordIndexAtOrAfter(document, startIndex, total)
            ?: return RsvpChunk(total, emptyList(), total)

        return when (chunkMode) {
            "İkili" -> computeFixedChunk(document, start, targetSize = 2)
            "Üçlü" -> computeFixedChunk(document, start, targetSize = 3)
            "Akıllı Grup" -> computeSmartChunk(document, start)
            else -> {
                // "Tek Kelime"
                val w = document.getWordAt(start)?.text.orEmpty()
                RsvpChunk(
                    startIndex = start,
                    words = listOf(w),
                    endExclusiveIndex = start + 1
                )
            }
        }
    }

    /** Next index at or after [startIndex] that actually holds a word, or null when none exists. */
    private fun firstWordIndexAtOrAfter(
        document: ParsedDocument,
        startIndex: Int,
        total: Int
    ): Int? {
        var index = startIndex.coerceAtLeast(0)
        while (index < total) {
            if (document.getWordAt(index) != null) return index
            index++
        }
        return null
    }

    private fun computeFixedChunk(
        document: ParsedDocument,
        startIndex: Int,
        targetSize: Int
    ): RsvpChunk {
        val words = mutableListOf<String>()
        var end = startIndex
        val total = document.totalWords

        while (end < total && words.size < targetSize) {
            val w = document.getWordAt(end)?.text ?: break
            words.add(w)
            val isParagraphEnd = end in document.paragraphEndWordIndices
            val isSentenceEnd = isSentenceEnding(w)
            end++

            // Do not cross sentence or paragraph boundary in multi-word groups
            if ((isParagraphEnd || isSentenceEnd) && words.size < targetSize) {
                break
            }
        }

        if (words.isEmpty()) {
            val fallback = document.getWordAt(startIndex)?.text.orEmpty()
            return RsvpChunk(startIndex, listOf(fallback), startIndex + 1)
        }

        return RsvpChunk(
            startIndex = startIndex,
            words = words,
            endExclusiveIndex = end
        )
    }

    private fun computeSmartChunk(
        document: ParsedDocument,
        startIndex: Int
    ): RsvpChunk {
        val total = document.totalWords
        // computeChunk already resolved the start to a real word; keep a single-word fallback so a
        // degenerate document can never produce a chunk that fails the tiling contract.
        val w0 = document.getWordAt(startIndex)?.text
            ?: return RsvpChunk(startIndex, listOf(""), minOf(startIndex + 1, total))

        // If the initial word is exceptionally long (e.g. 11+ letters) or ends with sentence punctuation,
        // display it alone so the reader can comfortably process it.
        if (w0.length >= 11 || isSentenceEnding(w0) || startIndex in document.paragraphEndWordIndices) {
            return RsvpChunk(startIndex, listOf(w0), startIndex + 1)
        }

        val words = mutableListOf(w0)
        var totalChars = w0.length
        var end = startIndex + 1
        val maxChars = 18
        val maxWords = 3

        while (end < total && words.size < maxWords) {
            val nextWord = document.getWordAt(end)?.text ?: break
            val addedLen = nextWord.length + 1 // +1 for the space

            if (totalChars + addedLen > maxChars) {
                break
            }

            val prevWord = words.last()
            val prevIsClauseEnd = prevWord.matches(CLAUSE_END_REGEX)
            // Break at clause boundaries if we already have 2 words
            if (prevIsClauseEnd && words.size >= 2) {
                break
            }

            words.add(nextWord)
            totalChars += addedLen
            val isSentenceEnd = isSentenceEnding(nextWord)
            val isParagraphEnd = end in document.paragraphEndWordIndices
            end++

            if (isSentenceEnd || isParagraphEnd) {
                break
            }
        }

        return RsvpChunk(
            startIndex = startIndex,
            words = words,
            endExclusiveIndex = end
        )
    }

    /**
     * Calculates grapheme cluster length starting at [startIndex] to guarantee
     * Unicode combining marks, decomposed diacritics, and surrogate pairs are never split.
     */
    fun getGraphemeClusterLength(text: String, startIndex: Int): Int =
        text.graphemeRanges().firstOrNull { it.first == startIndex }?.let { it.last - it.first + 1 } ?: 0

    /**
     * Determines the focal alignment anchor and unified focal glyph for a given word group and mode.
     * In Single Word mode, established single-word ORP calculation is strictly preserved.
     * In Multi-Word modes (Two-Word, Three-Word, Smart Group), the Optical Centering Engine V2
     * selects the valid visible character candidate that minimizes distance to the optical center
     * C = (L + R) / 2, guaranteeing balanced group rendering without whitespace anchoring.
     */
    fun determineAnchor(
        words: List<String>,
        chunkMode: String,
        orpCalculator: ORPCalculator = ORPCalculator()
    ): RsvpAnchor {
        val joinedText = words.joinToString(" ")
        if (words.isEmpty() || joinedText.isBlank()) return RsvpAnchor.GroupCenter
        val graphemes = joinedText.graphemeRanges()
        fun glyphAt(offset: Int): RsvpFocalGlyph {
            val range = graphemes.first { offset in it }
            return RsvpFocalGlyph(range.first, range.last + 1, joinedText.substring(range))
        }

        // Mode 1: Single Word mode always preserves established single-word ORP calculation
        if (words.size == 1 || chunkMode == "Tek Kelime") {
            val orp = orpCalculator.calculateORPIndex(words[0])
            val glyph = glyphAt(safeNonWhitespaceOffset(joinedText, graphemes, orp))
            return RsvpAnchor.OrpChar(glyph.startIndex, glyph)
        }

        // Mode 2: Multi-Word Groups (Two-Word, Three-Word, Smart Group, 4+ Words)
        // Optical Group Centering Engine V2:
        // Evaluates optical bounds and selects the valid visible character candidate closest
        // to the optical group center C = (L + R) / 2.
        val candidateOrps = mutableListOf<Int>()
        val ranges = mutableListOf<IntRange>()
        var currentOffset = 0
        for (w in words) {
            val start = currentOffset
            val end = start + w.length
            ranges.add(start until end)
            if (w.isNotBlank()) {
                val orp = start + orpCalculator.calculateORPIndex(w)
                candidateOrps.add(safeNonWhitespaceOffset(joinedText, graphemes, orp))
            }
            currentOffset = end + 1 // accounts for space between words
        }

        val opticalIndex = findOpticalFocalIndex(joinedText, graphemes, candidateOrps)

        // For Three-Word mode, maintain middle-word reading principle if middleOrp is within
        // reasonable optical distance (<= 2 chars) of group center.
        if (words.size == 3) {
            val w1 = words[0]
            val w2 = words[1]
            val startChar = w1.length + 1
            val endChar = startChar + w2.length
            val middleOrp = startChar + orpCalculator.calculateORPIndex(w2)
            val safeMiddleOrp = safeNonWhitespaceOffset(joinedText, graphemes, middleOrp)
            val chosenFocal = if (kotlin.math.abs(safeMiddleOrp - opticalIndex) <= 2) {
                safeMiddleOrp
            } else {
                opticalIndex
            }
            val glyph = glyphAt(chosenFocal)
            return RsvpAnchor.WordSpan(startChar, endChar, glyph.startIndex, glyph)
        }

        // For Two-Word, Smart Group, or N-word groups, construct MultiWord
        val glyph = glyphAt(opticalIndex)
        return RsvpAnchor.MultiWord(candidateOrps, ranges, glyph.startIndex, glyph)
    }

    /**
     * Optical weight estimation for proportional Latin and Turkish glyphs.
     * Takes into account narrow characters (e.g. 'i', 'l', 'r'), wide characters (e.g. 'm', 'w', 'G'),
     * spaces, and standard letters.
     */
    fun opticalCharWidth(c: Char): Float {
        return when (c) {
            'i', 'ı', 'l', 'j', 'f', 't', 'r', '!', '\'', '.', ':', ',', ';', '|', '1' -> 0.55f
            'm', 'w', 'M', 'W', '%', '@', 'O', 'Q', 'D', 'G', 'B' -> 1.35f
            ' ' -> 0.55f
            else -> 1.0f
        }
    }

    /**
     * Finds the optical focal character index for a multi-word phrase by:
     * 1. Measuring optical positions of all characters based on proportional glyph widths.
     * 2. Calculating the visual group bounds [L, R] and optical center C = (L + R) / 2.
     * 3. Filtering valid candidates (non-whitespace, non-boundary punctuation).
     * 4. Selecting the candidate whose center minimizes distance to C, with an affinity bonus
     *    for word-level ORPs when they reside within the balanced central optical zone.
     */
    private fun findOpticalFocalIndex(
        joinedText: String,
        graphemes: List<IntRange>,
        candidateOrps: List<Int>
    ): Int {
        val visible = graphemes.indices.filterNot { joinedText.isWhitespaceAt(graphemes[it].first) }
        if (visible.isEmpty()) return 0

        val positions = FloatArray(graphemes.size + 1)
        for ((index, range) in graphemes.withIndex()) {
            positions[index + 1] = positions[index] + opticalCharWidth(joinedText[range.first])
        }
        val opticalCenter = (positions[visible.first()] + positions[visible.last() + 1]) / 2f

        val boundaryPunctuation = ".,!?;:'\"-—()[]{}«»"
        val candidates = visible.filterNot { index ->
            joinedText[graphemes[index].first] in boundaryPunctuation &&
                (index == 0 || index == graphemes.lastIndex ||
                    joinedText.isWhitespaceAt(graphemes[index - 1].first) ||
                    joinedText.isWhitespaceAt(graphemes[index + 1].first))
        }.ifEmpty { visible }

        var bestOffset = graphemes[candidates.first()].first
        var minCost = Float.MAX_VALUE
        for (index in candidates) {
            val offset = graphemes[index].first
            val center = (positions[index] + positions[index + 1]) / 2f
            val dist = kotlin.math.abs(center - opticalCenter)
            val penalty = if (Character.isLetterOrDigit(joinedText.codePointAt(offset))) 0f else 0.5f
            val orpBonus = if (offset in candidateOrps) 0.75f else 0f
            val cost = dist - orpBonus + penalty
            if (cost < minCost - 0.001f) {
                minCost = cost
                bestOffset = offset
            }
        }
        return bestOffset
    }

    /**
     * Ensures an anchor offset never points to whitespace by checking surrounding characters.
     */
    fun findSafeNonWhitespaceOffset(text: String, desiredOffset: Int): Int =
        safeNonWhitespaceOffset(text, text.graphemeRanges(), desiredOffset)

    private fun safeNonWhitespaceOffset(text: String, graphemes: List<IntRange>, desiredOffset: Int): Int {
        if (text.isEmpty()) return 0
        val clamped = desiredOffset.coerceIn(0, text.length - 1)
        return graphemes.asSequence().filterNot { text.isWhitespaceAt(it.first) }
            .minByOrNull { kotlin.math.abs(clamped - clamped.coerceIn(it)) }?.first ?: 0
    }

    /**
     * Selects the candidate ORP offset for multi-word reading.
     * Follows the cognitive reading rule recommended by Claude Sonnet 5.5:
     * - In 2-word groups, defaults to Word 1's ORP so Word 2 falls into the expansive right parafoveal span (14-15 chars).
     * - Only shifts to Word 2 if Word 1 is a short function word (<= 3 chars) and Word 2 is significantly longer (>= len1 + 3).
     * - For 3+ words or arbitrary groups, targets ~0.45f of total length with Word 1 / middle bias.
     */
    fun selectCandidateOrpOffset(
        text: String,
        candidates: List<Int>,
        wordCharRanges: List<IntRange> = emptyList()
    ): Int {
        if (candidates.isEmpty()) return findSafeNonWhitespaceOffset(text, (text.length * 0.45f).toInt())
        if (candidates.size == 1) return findSafeNonWhitespaceOffset(text, candidates[0])

        if (candidates.size == 2 && wordCharRanges.size == 2) {
            val len1 = wordCharRanges[0].last - wordCharRanges[0].first + 1
            val len2 = wordCharRanges[1].last - wordCharRanges[1].first + 1
            val chosenIndex = if (len1 <= 3 && len2 >= len1 + 3) 1 else 0
            return findSafeNonWhitespaceOffset(text, candidates[chosenIndex])
        }

        // 3+ candidates fallback: evaluate against 0.45f target
        val targetChar = (text.length * 0.45f)
        var best = candidates[0]
        var bestDist = Float.MAX_VALUE
        for (c in candidates) {
            val safe = findSafeNonWhitespaceOffset(text, c)
            val dist = kotlin.math.abs(safe - targetChar)
            if (dist < bestDist - 0.1f) {
                bestDist = dist
                best = safe
            }
        }
        return best
    }

    /** Places the selected text pivot exactly on the fixed focal marker, regardless of text width. */
    fun calculateStartX(markerXPx: Float, anchorCenterXPx: Float): Float = markerXPx - anchorCenterXPx
}
