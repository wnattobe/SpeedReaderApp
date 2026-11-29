package com.speedreader.app.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubTextExtractorTest {
    @Test
    fun `extracts readable text from div based epub and ignores noncontent elements`() {
        val paragraphs = EpubTextExtractor.paragraphs(
            """
                <html><body>
                  <nav>contents should not be read</nav>
                  <div class="chapter">
                    <div><h1>Chapter title</h1></div>
                    <div><span>The first readable paragraph.</span></div>
                    <div><span>The second readable paragraph.</span></div>
                    <script>hidden javascript words</script>
                    <style>.hidden { color: red; }</style>
                  </div>
                </body></html>
            """.trimIndent()
        )

        assertEquals("Chapter title", paragraphs.first())
        assertTrue(paragraphs.joinToString(" ").contains("The first readable paragraph."))
        assertTrue(paragraphs.joinToString(" ").contains("The second readable paragraph."))
        assertTrue(paragraphs.none { it.contains("contents should not") || it.contains("hidden javascript") })
    }

    @Test
    fun `extracts body text when html uses only inline markup`() {
        val paragraphs = EpubTextExtractor.paragraphs(
            "<html><body><span>Words</span> <em>inside inline content</em></body></html>"
        )

        assertEquals(listOf("Words inside inline content"), paragraphs)
    }
}
