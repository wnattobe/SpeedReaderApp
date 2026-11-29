package com.speedreader.app.data.parser

/**
 * Turns the raw lines PDFBox produces into readable paragraphs.
 *
 * PDFBox ends a visual line wherever the page does, so a word that does not fit on the line is
 * handed back as two pieces. If those pieces are simply concatenated with a space, one word becomes
 * two tokens ("pence" + "reye" instead of "pencereye") and RSVP shows the fragments one by one.
 *
 * Two signals are used to tell a real line break from a split word:
 *
 * 1. A trailing hyphen is always a hyphenation break: the hyphen is dropped and the pieces are
 *    joined without a space.
 * 2. Without a hyphen the document itself is the evidence. The lexicon is built from the extracted
 *    text *before* the lines are rejoined, and two neighbour tokens are glued only when their
 *    joined form appears elsewhere in the document as a word. That is positive evidence: if the
 *    book writes "pencereye" somewhere, then "pence" + "reye" at a line end is that word.
 *
 * Every other line break keeps its space, so no two real words are ever run together.
 */
object PdfTextReflow {

    private const val MIN_MERGED_LENGTH = 5
    private const val MAX_MERGED_LENGTH = 20
    private const val SHORT_PARAGRAPH_LENGTH = 39

    private val WHITESPACE = Regex("\\s+")

    /** Word counts for a whole document, lowercased and stripped of punctuation. */
    class Lexicon internal constructor(private val counts: Map<String, Int>) {
        fun count(word: String): Int = if (word.isEmpty()) 0 else counts[normalize(word)] ?: 0
    }

    /** Builds the fragment/word evidence used by [buildParagraphs]. */
    fun buildLexicon(pageTexts: List<String>): Lexicon {
        val counts = HashMap<String, Int>()
        for (pageText in pageTexts) {
            for (raw in pageText.split(WHITESPACE)) {
                val word = normalize(raw)
                if (word.length >= 2) counts[word] = (counts[word] ?: 0) + 1
            }
        }
        return Lexicon(counts)
    }

    /**
     * Builds paragraphs from the visual lines of one page.
     *
     * When [lexicon] is null no split-word repair is attempted (the hyphen rule still applies),
     * which keeps callers that only have a single page working exactly as before.
     */
    fun buildParagraphs(lines: List<String>, lexicon: Lexicon? = null): List<String> {
        if (lines.isEmpty()) return emptyList()

        val paragraphs = mutableListOf<String>()
        var current = StringBuilder()

        for (rawLine in lines) {
            val trimmed = normalizeSoftHyphen(rawLine)
            if (trimmed.isEmpty()) continue

            if (current.isEmpty()) {
                current.append(trimmed)
                continue
            }

            val currentText = current.toString()
            val lastChar = currentText.lastOrNull()
            val endsWithPunctuation = lastChar == '.' || lastChar == '?' || lastChar == '!' ||
                lastChar == ':' || lastChar == '"' || lastChar == '»'

            when {
                currentText.endsWith("-") -> {
                    val nextFirst = trimmed.firstOrNull()
                    if (nextFirst != null && nextFirst.isLowerCase()) {
                        current.setLength(current.length - 1)
                        current.append(trimmed)
                    } else {
                        current.append(" ").append(trimmed)
                    }
                }

                endsWithPunctuation -> {
                    if (currentText.length < SHORT_PARAGRAPH_LENGTH) {
                        paragraphs.add(currentText)
                        current = StringBuilder(trimmed)
                    } else {
                        current.append(" ").append(trimmed)
                    }
                }

                shouldMergeFragments(currentText, trimmed, lexicon) -> current.append(trimmed)

                else -> current.append(" ").append(trimmed)
            }
        }

        if (current.isNotEmpty()) paragraphs.add(current.toString())
        return paragraphs
    }

    /**
     * Whether the last token of [currentText] and the first token of [nextLine] are two halves of a
     * single word that the PDF broke across the line end.
     */
    internal fun shouldMergeFragments(
        currentText: String,
        nextLine: String,
        lexicon: Lexicon?
    ): Boolean {
        val previous = lastToken(currentText)
        val next = firstToken(nextLine)
        if (previous.isEmpty() || next.isEmpty()) return false

        // Split words never carry punctuation and never start the next line with a capital letter.
        if (!previous.last().isLetter() || !next.first().isLetter()) return false
        if (!next.first().isLowerCase()) return false

        val mergedLength = previous.length + next.length
        if (mergedLength < MIN_MERGED_LENGTH || mergedLength > MAX_MERGED_LENGTH) return false

        // Without positive evidence a space is the safer choice: two real words joined by mistake
        // ("sırra sahipti" → "sırrasahipti") damage the text far more than a missed repair.
        // The joined word must actually occur elsewhere in the document.
        if (lexicon == null) return false
        return lexicon.count(normalize(previous + next)) > 0
    }

    /**
     * A soft hyphen (U+00AD) marks a word that the PDF itself hyphenated at the line end. It
     * carries no visible glyph, so it must become a real hyphen here (the joining rule above then
     * removes it) and must be dropped when it is not at the end of the line.
     */
    private fun normalizeSoftHyphen(line: String): String {
        val trimmed = line.trim()
        if (!trimmed.contains('\u00AD')) return trimmed
        val withoutSoftHyphens = trimmed.replace("\u00AD", "")
        return if (trimmed.endsWith("\u00AD")) "$withoutSoftHyphens-" else withoutSoftHyphens
    }

    private fun lastToken(text: String): String {
        val trimmed = text.trimEnd()
        val spaceIndex = trimmed.indexOfLast { it.isWhitespace() }
        return if (spaceIndex >= 0) trimmed.substring(spaceIndex + 1) else trimmed
    }

    private fun firstToken(text: String): String {
        val trimmed = text.trimStart()
        val spaceIndex = trimmed.indexOfFirst { it.isWhitespace() }
        return if (spaceIndex >= 0) trimmed.substring(0, spaceIndex) else trimmed
    }

    private fun normalize(word: String): String =
        // "İ".lowercase() keeps a combining dot, which would hide every word starting with it.
        word.lowercase().replace("\u0307", "").filter { it.isLetterOrDigit() }
}
