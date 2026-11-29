package com.speedreader.app.data.parser

import android.content.Context
import android.net.Uri
import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import com.speedreader.app.domain.parser.DocumentParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.siegmann.epublib.epub.EpubReader
import org.jsoup.Jsoup
import javax.inject.Inject

class EpubParser @Inject constructor() : DocumentParser {

    override suspend fun parse(
        context: Context,
        uri: Uri,
        onProgress: ((Int, Int, String) -> Unit)?
    ): ParsedDocument = withContext(Dispatchers.IO) {
        val sections = mutableListOf<ParsedSection>()
        val paragraphEndWordIndices = mutableSetOf<Int>()
        var globalWordIndex = 0
        var title = "EPUB Document"

        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw java.io.IOException("EPUB dosyası açılamadı. Kitabı yeniden seçip deneyin.")
        inputStream.use { stream ->
            val book = EpubReader().readEpub(stream)
            title = book.metadata.firstTitle ?: "EPUB Document"

            val spineReferences = book.spine.spineReferences
            spineReferences.forEachIndexed { index, spineReference ->
                val htmlContent = spineReference.resource.reader.use { it.readText() }
                val document = Jsoup.parse(htmlContent)
                val sectionTitle = document.select("h1, h2, h3").firstOrNull()?.text()
                    ?: "Bölüm ${index + 1}"
                val paragraphs = EpubTextExtractor.paragraphs(htmlContent)
                val parsedWords = mutableListOf<ParsedWord>()

                paragraphs.forEach { paragraph ->
                    paragraph.split(Regex("\\s+")).filter(String::isNotBlank).forEach { word ->
                        parsedWords.add(ParsedWord(text = word, globalIndex = globalWordIndex++))
                    }
                    if (globalWordIndex > 0) paragraphEndWordIndices.add(globalWordIndex - 1)
                }

                if (parsedWords.isNotEmpty()) {
                    sections.add(
                        ParsedSection(
                            sectionIndex = index,
                            sourcePage = -1,
                            title = sectionTitle,
                            fullText = paragraphs.joinToString("\n\n"),
                            paragraphs = paragraphs,
                            words = parsedWords
                        )
                    )
                }
            }
        }

        ParsedDocument(
            title = title,
            sections = sections,
            totalWords = globalWordIndex,
            totalSourcePages = 0,
            isPdf = false,
            paragraphEndWordIndices = paragraphEndWordIndices
        ).normalized()
    }

    suspend fun extractSectionText(context: Context, uri: Uri, sectionIndex: Int): String = withContext(Dispatchers.IO) {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw java.io.IOException("EPUB dosyası açılamadı. Kitabı yeniden seçip deneyin.")
        inputStream.use { stream ->
            val spine = EpubReader().readEpub(stream).spine.spineReferences
            if (sectionIndex !in spine.indices) return@withContext ""
            val html = spine[sectionIndex].resource.reader.use { it.readText() }
            EpubTextExtractor.paragraphs(html).joinToString("\n\n")
        }
    }
}
