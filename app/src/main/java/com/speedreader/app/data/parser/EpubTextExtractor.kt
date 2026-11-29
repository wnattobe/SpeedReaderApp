package com.speedreader.app.data.parser

import org.jsoup.Jsoup

/** Shared HTML-to-text extraction used by both whole-book and single-section parsing. */
internal object EpubTextExtractor {
    private val blockSelector = "p, h1, h2, h3, h4, h5, h6, li, blockquote, pre, dt, dd, div, section, article"

    fun paragraphs(html: String): List<String> {
        val document = Jsoup.parse(html)
        val body = document.body() ?: return emptyList()
        body.select("script, style, noscript, svg, nav").remove()

        val blocks = body.select(blockSelector)
        val leafBlocks = blocks.filter { element ->
            element.children().none { child ->
                child.`is`(blockSelector) || child.select(blockSelector).isNotEmpty()
            }
        }
        val paragraphs = leafBlocks
            .map { it.text().trim() }
            .filter(String::isNotBlank)
        if (paragraphs.isNotEmpty()) return paragraphs

        val bodyText = body.text().trim()
        return if (bodyText.isBlank()) emptyList() else listOf(bodyText)
    }
}
