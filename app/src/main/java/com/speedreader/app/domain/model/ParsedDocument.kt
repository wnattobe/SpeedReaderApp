package com.speedreader.app.domain.model

data class ParsedWord(
    val text: String,
    val globalIndex: Int
)

data class ParsedSection(
    val sectionIndex: Int,      // Page number for PDF, Chapter index for EPUB
    val sourcePage: Int = -1,   // Real PDF page number (1-based), -1 for EPUB
    val title: String = "",
    var fullText: String = "",
    var paragraphs: List<String> = emptyList(), // Structured paragraphs from parser
    var words: List<ParsedWord>
)

data class ParsedDocument(
    val title: String,
    val sections: List<ParsedSection>,
    val totalWords: Int,
    val totalSourcePages: Int = 0, // Real PDF page count (0 for EPUB)
    val isPdf: Boolean = false,
    val paragraphEndWordIndices: Set<Int> = emptySet()
) {
    /**
     * Sections that actually contain words, cached for the lifetime of this document.
     *
     * Parsers build the section word lists once and never mutate them afterwards, so a document is
     * treated as immutable by playback. Keeping the filtered list lets every word lookup use a
     * binary search over section start indices instead of a linear scan through all sections.
     */
    private val nonEmptySections: List<ParsedSection> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        sections.filter { it.words.isNotEmpty() }
    }

    fun getWordAt(index: Int): ParsedWord? {
        if (index < 0 || index >= totalWords) return null
        val section = sectionContaining(index) ?: return null
        val offset = index - section.words.first().globalIndex
        return section.words.getOrNull(offset)
    }

    fun getSectionAt(index: Int): ParsedSection? {
        if (index < 0 || index >= totalWords) return null
        return sectionContaining(index)
    }

    /**
     * Last section whose first global word index is <= [index].
     *
     * Sections are ordered by their word ranges, so this binary search is O(log n) and returns the
     * only section that can contain the index. A gap between sections resolves to null in
     * [getWordAt] instead of silently reading a neighbouring section's word.
     */
    private fun sectionContaining(index: Int): ParsedSection? {
        val ordered = nonEmptySections
        var low = 0
        var high = ordered.size - 1
        var candidate = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val first = ordered[mid].words.first().globalIndex
            if (first <= index) {
                candidate = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return if (candidate >= 0) ordered[candidate] else null
    }

    /**
     * Returns a document whose global word indices are gap-free (0 until totalWords), whose empty
     * sections are dropped, and whose paragraph-end indices are remapped to the new indices.
     *
     * The RSVP engine assumes a contiguous global word array: chunk spans, Auto Fit page ranges and
     * playback positions are all expressed in that index space. A document that is already
     * contiguous is returned unchanged (this), so calling this defensively is cheap.
     */
    fun normalized(): ParsedDocument {
        var expected = 0
        var contiguous = true
        var hasEmptySections = false

        scan@ for (section in sections) {
            if (section.words.isEmpty()) {
                hasEmptySections = true
                continue
            }
            for (word in section.words) {
                if (word.globalIndex != expected) {
                    contiguous = false
                    break@scan
                }
                expected++
            }
        }

        if (contiguous && !hasEmptySections && expected == totalWords) return this

        val rebuiltSections = ArrayList<ParsedSection>(sections.size)
        val rebuiltParagraphEnds = LinkedHashSet<Int>()
        var cursor = 0

        for (section in sections) {
            if (section.words.isEmpty()) continue

            val reindexed = ArrayList<ParsedWord>(section.words.size)
            for (word in section.words) {
                if (word.globalIndex in paragraphEndWordIndices) {
                    rebuiltParagraphEnds.add(cursor)
                }
                reindexed.add(
                    if (word.globalIndex == cursor) word else word.copy(globalIndex = cursor)
                )
                cursor++
            }
            rebuiltSections.add(section.copy(words = reindexed))
        }

        return ParsedDocument(
            title = title,
            sections = rebuiltSections,
            totalWords = cursor,
            totalSourcePages = totalSourcePages,
            isPdf = isPdf,
            paragraphEndWordIndices = rebuiltParagraphEnds
        )
    }
}
