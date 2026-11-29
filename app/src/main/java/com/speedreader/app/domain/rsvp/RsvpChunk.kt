package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument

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
    fun getGraphemeClusterLength(text: String, startIndex: Int): Int {
        if (text.isEmpty() || startIndex !in text.indices) return 0
        val it = java.text.BreakIterator.getCharacterInstance()
        it.setText(text)
        val nextBoundary = it.following(startIndex)
        return if (nextBoundary != java.text.BreakIterator.DONE && nextBoundary > startIndex) {
            (nextBoundary - startIndex).coerceAtMost(text.length - startIndex)
        } else {
            if (Character.isHighSurrogate(text[startIndex]) && startIndex + 1 < text.length) 2 else 1
        }
    }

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

        // Mode 1: Single Word mode always preserves established single-word ORP calculation
        if (words.size == 1 || chunkMode == "Tek Kelime") {
            val w = words[0]
            val orp = orpCalculator.calculateORPIndex(w).coerceIn(0, maxOf(0, w.length - 1))
            val safeOrp = findSafeNonWhitespaceOffset(joinedText, orp)
            val len = getGraphemeClusterLength(joinedText, safeOrp).coerceAtLeast(1).coerceAtMost(joinedText.length - safeOrp)
            val glyph = RsvpFocalGlyph(
                startIndex = safeOrp,
                endExclusive = safeOrp + len,
                selectedCharacter = joinedText.substring(safeOrp, safeOrp + len)
            )
            return RsvpAnchor.OrpChar(safeOrp, glyph)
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
            val orpInWord = orpCalculator.calculateORPIndex(w).coerceIn(0, maxOf(0, w.length - 1))
            candidateOrps.add(start + orpInWord)
            currentOffset = end + 1 // accounts for space between words
        }

        val opticalIndex = findOpticalFocalIndex(joinedText, words, candidateOrps)

        // For Three-Word mode, maintain middle-word reading principle if middleOrp is within
        // reasonable optical distance (<= 2 chars) of group center.
        if (words.size == 3) {
            val w1 = words[0]
            val w2 = words[1]
            val startChar = w1.length + 1
            val endChar = startChar + w2.length
            val middleOrp = startChar + orpCalculator.calculateORPIndex(w2).coerceIn(0, maxOf(0, w2.length - 1))
            val safeMiddleOrp = findSafeNonWhitespaceOffset(joinedText, middleOrp)
            val chosenFocal = if (kotlin.math.abs(safeMiddleOrp - opticalIndex) <= 2) {
                safeMiddleOrp
            } else {
                opticalIndex
            }
            val safeFocal = findSafeNonWhitespaceOffset(joinedText, chosenFocal)
            val len = getGraphemeClusterLength(joinedText, safeFocal).coerceAtLeast(1).coerceAtMost(joinedText.length - safeFocal)
            val glyph = RsvpFocalGlyph(
                startIndex = safeFocal,
                endExclusive = safeFocal + len,
                selectedCharacter = joinedText.substring(safeFocal, safeFocal + len)
            )
            return RsvpAnchor.WordSpan(startChar, endChar, safeFocal, glyph)
        }

        // For Two-Word, Smart Group, or N-word groups, construct MultiWord
        val safeFocalIndex = findSafeNonWhitespaceOffset(joinedText, opticalIndex)
        val len = getGraphemeClusterLength(joinedText, safeFocalIndex).coerceAtLeast(1).coerceAtMost(joinedText.length - safeFocalIndex)
        val glyph = RsvpFocalGlyph(
            startIndex = safeFocalIndex,
            endExclusive = safeFocalIndex + len,
            selectedCharacter = joinedText.substring(safeFocalIndex, safeFocalIndex + len)
        )
        return RsvpAnchor.MultiWord(candidateOrps, ranges, safeFocalIndex, glyph)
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
    fun findOpticalFocalIndex(
        joinedText: String,
        words: List<String> = emptyList(),
        candidateOrps: List<Int> = emptyList()
    ): Int {
        if (joinedText.isBlank()) return 0
        val n = joinedText.length

        // Calculate running optical bounds
        val startPositions = FloatArray(n)
        val endPositions = FloatArray(n)
        val centerPositions = FloatArray(n)
        var curr = 0.0f
        for (i in 0 until n) {
            val w = opticalCharWidth(joinedText[i])
            startPositions[i] = curr
            endPositions[i] = curr + w
            centerPositions[i] = curr + (w / 2.0f)
            curr += w
        }

        var firstVis = 0
        while (firstVis < n && joinedText[firstVis].isWhitespace()) {
            firstVis++
        }
        var lastVis = n - 1
        while (lastVis >= 0 && joinedText[lastVis].isWhitespace()) {
            lastVis--
        }
        if (firstVis > lastVis) return 0

        val leftBound = startPositions[firstVis]
        val rightBound = endPositions[lastVis]
        val opticalCenter = (leftBound + rightBound) / 2.0f

        // Candidate filtering: exclude whitespace and boundary punctuation
        val boundaryPunctuation = setOf('.', ',', '!', '?', ';', ':', '\'', '"', '-', '—', '(', ')', '[', ']', '{', '}', '«', '»')
        val eligibleCandidates = mutableListOf<Int>()

        for (i in firstVis..lastVis) {
            val c = joinedText[i]
            if (c.isWhitespace()) continue

            // Exclude boundary punctuation (punctuation with adjacent space or at start/end of string)
            if (c in boundaryPunctuation) {
                val isPrevSpace = (i == 0 || joinedText[i - 1].isWhitespace())
                val isNextSpace = (i == n - 1 || joinedText[i + 1].isWhitespace())
                if (isPrevSpace || isNextSpace) {
                    continue
                }
            }
            eligibleCandidates.add(i)
        }

        val candidates = if (eligibleCandidates.isNotEmpty()) {
            eligibleCandidates
        } else {
            (firstVis..lastVis).filter { !joinedText[it].isWhitespace() }
        }

        if (candidates.isEmpty()) return 0

        var bestIndex = candidates[0]
        var minCost = Float.MAX_VALUE

        for (idx in candidates) {
            val gCenter = centerPositions[idx]
            val dist = kotlin.math.abs(gCenter - opticalCenter)
            val c = joinedText[idx]
            val penalty = if (c.isLetterOrDigit()) 0.0f else 0.5f
            val orpBonus = if (idx in candidateOrps) 0.75f else 0.0f
            val cost = dist - orpBonus + penalty
            if (cost < minCost - 0.001f) {
                minCost = cost
                bestIndex = idx
            }
        }

        return bestIndex
    }

    /**
     * Ensures an anchor offset never points to whitespace by checking surrounding characters.
     */
    fun findSafeNonWhitespaceOffset(text: String, desiredOffset: Int): Int {
        if (text.isEmpty()) return 0
        val clamped = desiredOffset.coerceIn(0, text.length - 1)
        if (!text[clamped].isWhitespace()) {
            return clamped
        }
        var left = clamped - 1
        var right = clamped + 1
        while (left >= 0 || right < text.length) {
            if (left >= 0 && !text[left].isWhitespace()) return left
            if (right < text.length && !text[right].isWhitespace()) return right
            left--
            right++
        }
        return clamped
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
