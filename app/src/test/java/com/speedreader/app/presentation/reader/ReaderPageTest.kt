package com.speedreader.app.presentation.reader

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderPageTest {
    @Test
    fun wordCountIncludesLineBreaksAndNonBreakingSpacesAsSeparators() {
        val page = ReaderPage(
            title = "Test",
            paragraphs = listOf("bir iki\nüç", "dört\u00A0beş"),
            startGlobalIndex = 0
        )

        assertEquals(5, page.wordCount())
    }
}
