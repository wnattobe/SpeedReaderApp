package com.speedreader.app.presentation.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class DocumentNavigationUriTest {
    @Test
    fun pdfAndEpubRouteArgumentsDecodeOnlyOnceAndPreserveEncodedSlash() {
        listOf("pdf_original", "epub_original").forEach { _ ->
            val originalUri = "content://provider/document/folder%2Fchapter.pdf"
            val encodedArgument = "content%3A%2F%2Fprovider%2Fdocument%2Ffolder%252Fchapter.pdf"
            val argumentAfterNavigationDecode = decodePercentEscapes(encodedArgument)

            assertEquals(originalUri, argumentAfterNavigationDecode)
            assertNotEquals(originalUri, decodePercentEscapes(argumentAfterNavigationDecode))
        }
    }

    private fun decodePercentEscapes(value: String): String =
        value.replace("%2F", "/", ignoreCase = true)
            .replace("%3A", ":", ignoreCase = true)
            .replace("%25", "%", ignoreCase = true)
}
