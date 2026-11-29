package com.speedreader.app.presentation.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderPagePositionTest {
    @Test
    fun savedWordAtTheEndOfABookRestoresItsLastPage() {
        val pages = listOf(ReaderPage("Test", listOf("bir"), 0), ReaderPage("Test", listOf("iki"), 1))

        assertEquals(1, pages.pageIndexForPosition(globalIndex = 2))
    }

    @Test
    fun savedPdfPageTakesPrecedenceOverAnOlderWordIndex() {
        val pages = listOf(
            ReaderPage("Test", listOf("bir"), 0, sourcePdfPage = 1),
            ReaderPage("Test", listOf("iki"), 1, sourcePdfPage = 3),
            ReaderPage("Test", listOf("üç"), 2, sourcePdfPage = 5)
        )

        assertEquals(1, pages.pageIndexForPosition(globalIndex = 0, pdfPage = 3))
        assertEquals(1, pages.pageIndexForPosition(globalIndex = 0, pdfPage = 4))
    }
}
