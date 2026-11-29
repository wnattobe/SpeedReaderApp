import os

base_dir = r"C:\Users\Administrator\Documents\Projeler\kolay_izleme\SpeedReaderApp"

def create_file(path, content):
    full_path = os.path.join(base_dir, path)
    os.makedirs(os.path.dirname(full_path), exist_ok=True)
    with open(full_path, "w", encoding="utf-8") as f:
        f.write(content.strip() + "\n")

# Models
create_file("app/src/main/java/com/speedreader/app/domain/model/ParsedDocument.kt", """
package com.speedreader.app.domain.model

data class ParsedWord(
    val text: String,
    val globalIndex: Int
)

data class ParsedSection(
    val sectionIndex: Int, // Page number for PDF, Chapter index for EPUB
    val words: List<ParsedWord>
)

data class ParsedDocument(
    val title: String,
    val sections: List<ParsedSection>,
    val totalWords: Int
) {
    fun getWordAt(index: Int): ParsedWord? {
        if (index < 0 || index >= totalWords) return null
        for (section in sections) {
            if (section.words.isNotEmpty()) {
                val first = section.words.first().globalIndex
                val last = section.words.last().globalIndex
                if (index in first..last) {
                    return section.words[index - first]
                }
            }
        }
        return null
    }
}
""")

# DocumentParser interface
create_file("app/src/main/java/com/speedreader/app/domain/parser/DocumentParser.kt", """
package com.speedreader.app.domain.parser

import android.content.Context
import android.net.Uri
import com.speedreader.app.domain.model.ParsedDocument

interface DocumentParser {
    suspend fun parse(context: Context, uri: Uri): ParsedDocument
}
""")

# PdfParser
create_file("app/src/main/java/com/speedreader/app/data/parser/PdfParser.kt", """
package com.speedreader.app.data.parser

import android.content.Context
import android.net.Uri
import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import com.speedreader.app.domain.parser.DocumentParser
import com.tomroush.pdfbox.pdmodel.PDDocument
import com.tomroush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

class PdfParser @Inject constructor() : DocumentParser {

    override suspend fun parse(context: Context, uri: Uri): ParsedDocument = withContext(Dispatchers.IO) {
        val sections = mutableListOf<ParsedSection>()
        var globalWordIndex = 0

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val document = PDDocument.load(inputStream)
            val stripper = PDFTextStripper()

            for (i in 1..document.numberOfPages) {
                stripper.startPage = i
                stripper.endPage = i
                val text = stripper.getText(document) ?: ""
                
                // Preprocessing text
                val rawWords = text.trim().split(Regex("\\\\s+"))
                val parsedWords = mutableListOf<ParsedWord>()

                for (raw in rawWords) {
                    if (raw.isNotBlank()) {
                        parsedWords.add(ParsedWord(text = raw, globalIndex = globalWordIndex))
                        globalWordIndex++
                    }
                }

                if (parsedWords.isNotEmpty()) {
                    sections.add(ParsedSection(sectionIndex = i, words = parsedWords))
                }
            }
            document.close()
        }

        ParsedDocument(
            title = "PDF Document", // Title can be parsed from metadata if needed
            sections = sections,
            totalWords = globalWordIndex
        )
    }
}
""")

# EpubParser
create_file("app/src/main/java/com/speedreader/app/data/parser/EpubParser.kt", """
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
    override suspend fun parse(context: Context, uri: Uri): ParsedDocument = withContext(Dispatchers.IO) {
        val sections = mutableListOf<ParsedSection>()
        var globalWordIndex = 0
        var title = "EPUB Document"

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val book = EpubReader().readEpub(inputStream)
            title = book.metadata.firstTitle ?: "EPUB Document"

            val spine = book.spine
            for ((index, spineReference) in spine.spineReferences.withIndex()) {
                val resource = spineReference.resource
                val htmlContent = String(resource.data, Charsets.UTF_8)
                
                // Use Jsoup to extract text cleanly from HTML
                val doc = Jsoup.parse(htmlContent)
                val text = doc.text()

                val rawWords = text.trim().split(Regex("\\\\s+"))
                val parsedWords = mutableListOf<ParsedWord>()

                for (raw in rawWords) {
                    if (raw.isNotBlank()) {
                        parsedWords.add(ParsedWord(text = raw, globalIndex = globalWordIndex))
                        globalWordIndex++
                    }
                }

                if (parsedWords.isNotEmpty()) {
                    sections.add(ParsedSection(sectionIndex = index, words = parsedWords))
                }
            }
        }

        ParsedDocument(
            title = title,
            sections = sections,
            totalWords = globalWordIndex
        )
    }
}
""")

gradle_file = os.path.join(base_dir, "app", "build.gradle.kts")
with open(gradle_file, "a", encoding="utf-8") as f:
    f.write('    implementation("org.jsoup:jsoup:1.17.2")\\n')
