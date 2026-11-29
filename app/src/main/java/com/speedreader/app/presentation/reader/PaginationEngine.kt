package com.speedreader.app.presentation.reader

import com.speedreader.app.domain.model.ParsedDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.pow

data class ReaderPage(
    val title: String,
    val paragraphs: List<String>,   // Structured paragraphs for rendering
    val startGlobalIndex: Int,
    val endGlobalIndex: Int = 0,
    val pageIndex: Int = 0,
    val sourcePdfPage: Int = -1      // Real PDF page number (-1 = EPUB reflow page)
) {
    fun wordCount(): Int = paragraphs.sumOf { paragraph ->
        paragraph.split(Regex("[\\s\\u00A0]+")).count(String::isNotBlank)
    }
}

/** Restore a saved source page when available, otherwise the page containing the word position. */
internal fun List<ReaderPage>.pageIndexForPosition(globalIndex: Int, pdfPage: Int = -1): Int {
    if (pdfPage > 0) {
        val index = indexOfLast { it.sourcePdfPage in 1..pdfPage }
        if (index >= 0) return index
    }
    return indexOfLast { it.startGlobalIndex <= globalIndex }.coerceAtLeast(0)
}

object PaginationEngine {

    /**
     * Paginates a document into ReaderPages.
     *
     * PDF mode: Each real PDF page becomes one ReaderPage. No reflow.
     * EPUB mode: Text is reflowed into screen-sized pages using character capacity.
     */
    suspend fun paginate(
        document: ParsedDocument,
        fontSizeSp: Float
    ): List<ReaderPage> = withContext(Dispatchers.Default) {
        val pages = mutableListOf<ReaderPage>()
        var globalIndexTracker = 0

        if (document.isPdf) {
            // For PDFs, we DO NOT paginate into small screens. 
            // 1 PDF Page = 1 ReaderPage (Scrollable)
            for (section in document.sections) {
                val pageParagraphs = section.paragraphs
                val wordsCount = section.words.size
                
                pages.add(
                    ReaderPage(
                        pageIndex = pages.size,
                        title = section.title,
                        paragraphs = pageParagraphs,
                        startGlobalIndex = globalIndexTracker,
                        endGlobalIndex = globalIndexTracker + maxOf(0, wordsCount - 1),
                        sourcePdfPage = section.sourcePage
                    )
                )
                globalIndexTracker += wordsCount
            }
            return@withContext pages
        } else {
            paginateEpub(document, fontSizeSp)
        }
    }

    /**
     * EPUB mode: Reflows text into screen-sized pages based on character capacity.
     * Paragraphs are preserved as structured lists within each page.
     */
    private fun paginateEpub(document: ParsedDocument, fontSizeSp: Float): List<ReaderPage> {
        val pages = mutableListOf<ReaderPage>()

        // Character capacity formula based on font size
        val baseCapacity = 1100f
        val baseFontSize = 18f
        val scaleFactor = (baseFontSize / fontSizeSp).pow(2)
        val charLimit = (baseCapacity * scaleFactor).toInt().coerceAtLeast(100)
        val minThreshold = (charLimit * 0.25).toInt()

        for ((sectionIndex, section) in document.sections.withIndex()) {
            val sourceParagraphs = section.paragraphs.ifEmpty {
                section.fullText.split("\n\n")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
            }

            var currentPageParagraphs = mutableListOf<String>()
            var currentCharCount = 0
            var currentGlobalIndex = section.words.firstOrNull()?.globalIndex ?: 0
            var wordCountInPage = 0
            // Track how many pages this section has added (for same-section merge check)
            val sectionStartPageCount = pages.size

            for (paragraph in sourceParagraphs) {
                if (paragraph.isBlank()) continue

                val pLen = paragraph.length

                // If adding this paragraph exceeds limit and we already have content
                if (currentCharCount + pLen > charLimit && currentPageParagraphs.isNotEmpty()) {
                    val pList = currentPageParagraphs.toList()
                    val pWords = pList.joinToString(" ").split(Regex("\\s+")).filter { it.isNotBlank() }
                    
                    pages.add(
                        ReaderPage(
                            title = section.title,
                            paragraphs = pList,
                            startGlobalIndex = currentGlobalIndex,
                            sourcePdfPage = -1
                        )
                    )
                    currentGlobalIndex += wordCountInPage
                    currentPageParagraphs = mutableListOf()
                    currentCharCount = 0
                    wordCountInPage = 0
                }

                // If a single paragraph is larger than charLimit, split it
                if (pLen > charLimit && currentPageParagraphs.isEmpty()) {
                    var remaining = paragraph
                    while (remaining.isNotEmpty()) {
                        var breakPoint = remaining.take(charLimit)
                            .lastIndexOf(' ')
                            .takeIf { it > 0 } ?: charLimit.coerceAtMost(remaining.length)
                            
                        // LOOK-AHEAD: If the leftover tail is very small, consume it now 
                        // to avoid creating a tiny standalone page.
                        val remainingAfterThis = remaining.substring(breakPoint).trimStart()
                        if (remainingAfterThis.isNotEmpty() && remainingAfterThis.length < minThreshold) {
                            breakPoint = remaining.length
                        }

                        val chunk = remaining.substring(0, breakPoint)
                        val wordsInChunk = chunk.split(Regex("\\s+")).count { it.isNotBlank() }

                        pages.add(
                            ReaderPage(
                                title = section.title,
                                paragraphs = listOf(chunk.trim()),
                                startGlobalIndex = currentGlobalIndex,
                                sourcePdfPage = -1
                            )
                        )
                        currentGlobalIndex += wordsInChunk
                        remaining = remaining.substring(breakPoint).trimStart()
                    }
                } else {
                    currentPageParagraphs.add(paragraph)
                    currentCharCount += pLen
                    wordCountInPage += paragraph.split(Regex("\\s+")).count { it.isNotBlank() }
                }
            }

            // Flush remaining paragraphs for this section
            if (currentPageParagraphs.isNotEmpty()) {
                val pList = currentPageParagraphs.toList()

                // If remaining content is very short, try to merge it into the
                // last page of THIS SAME SECTION (not a different section).
                val lastSameSectionPageIndex = pages.indices.lastOrNull { it >= sectionStartPageCount }
                if (currentCharCount < minThreshold && lastSameSectionPageIndex != null) {
                    val lastPage = pages.removeAt(lastSameSectionPageIndex)
                    val mergedParagraphs = lastPage.paragraphs + currentPageParagraphs
                    pages.add(lastPage.copy(paragraphs = mergedParagraphs))
                } else if (currentCharCount < minThreshold && pages.isNotEmpty()) {
                    // Section itself is tiny (no prior pages in this section) — 
                    // append to the very last page regardless to avoid orphan pages
                    val lastPage = pages.removeLast()
                    val mergedParagraphs = lastPage.paragraphs + currentPageParagraphs
                    pages.add(lastPage.copy(paragraphs = mergedParagraphs))
                } else {
                    pages.add(
                        ReaderPage(
                            title = section.title,
                            paragraphs = pList,
                            startGlobalIndex = currentGlobalIndex,
                            sourcePdfPage = -1
                        )
                    )
                }
            }

        }

        if (pages.isEmpty()) {
            pages.add(ReaderPage("Boş", listOf("İçerik bulunamadı."), 0, -1))
        }

        return pages
    }


}
