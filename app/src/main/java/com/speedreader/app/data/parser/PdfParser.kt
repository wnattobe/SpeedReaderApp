package com.speedreader.app.data.parser

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.data.local.OcrCacheEntity
import com.speedreader.app.data.repository.SettingsRepository
import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import com.speedreader.app.domain.parser.DocumentParser
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

class PdfParser @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val ocrService: PdfOcrService,
    private val bookDao: BookDao
) : DocumentParser {

    override suspend fun parse(
        context: Context,
        uri: Uri,
        onProgress: ((Int, Int, String) -> Unit)?
    ): ParsedDocument = withContext(Dispatchers.IO) {
        val sections = mutableListOf<ParsedSection>()
        val paragraphEndWordIndices = mutableSetOf<Int>()
        var globalWordIndex = 0
        var pdfTitle = "PDF Document"
        var totalPdfPages = 0

        val isOcrEnabled = settingsRepository.enablePdfOcrFallbackFlow.first()
        val fingerprint = getFileFingerprint(context, uri)

        // Page text is extracted first so that split-word repair can use the whole document as
        // evidence (see PdfTextReflow); paragraphs are built in the second pass.
        val pageTexts = mutableListOf<String>()

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val document = PDDocument.load(inputStream)
            try {
                totalPdfPages = document.numberOfPages

                val info = document.documentInformation
                if (!info.title.isNullOrBlank()) {
                    pdfTitle = info.title
                }

                val stripper = PDFTextStripper()
                stripper.sortByPosition = true

                for (pageNum in 1..totalPdfPages) {
                    stripper.startPage = pageNum
                    stripper.endPage = pageNum

                    var pageText = stripper.getText(document)
                    var statusMsg = "Ayrıştırılıyor..."

                    if (isOcrEnabled && !isMeaningfulText(pageText)) {
                        statusMsg = "OCR İşleniyor..."
                        onProgress?.invoke(pageNum, totalPdfPages, statusMsg)

                        val cache = bookDao.getOcrCache(uri.toString(), pageNum, fingerprint)
                        if (cache != null) {
                            pageText = cache.extractedText
                        } else {
                            val ocrText = ocrService.extractTextFromPage(uri, pageNum)
                            if (ocrText.isNotBlank()) {
                                pageText = ocrText
                                bookDao.insertOcrCache(
                                    OcrCacheEntity(uri.toString(), pageNum, fingerprint, ocrText)
                                )
                            }
                        }
                    } else {
                        onProgress?.invoke(pageNum, totalPdfPages, statusMsg)
                    }

                    pageTexts.add(pageText)
                }
            } finally {
                // Native memory is held by the loaded document: closing it on the error path matters
                // as much as on the success path.
                runCatching { document.close() }
            }
        }

        val lexicon = PdfTextReflow.buildLexicon(pageTexts)

        pageTexts.forEachIndexed { index, pageText ->
            val pageNum = index + 1
            val lines = pageText.split('\n').map { it.trimEnd() }.filter { it.isNotEmpty() }
            val parsedParagraphs = PdfTextReflow.buildParagraphs(lines, lexicon)
            val fullText = parsedParagraphs.joinToString("\n\n")
            val parsedWords = mutableListOf<ParsedWord>()

            for (paragraph in parsedParagraphs) {
                val rawWords = paragraph.split(Regex("\\s+"))
                for (raw in rawWords) {
                    if (raw.isNotBlank()) {
                        parsedWords.add(ParsedWord(text = raw, globalIndex = globalWordIndex))
                        globalWordIndex++
                    }
                }
                if (globalWordIndex > 0) paragraphEndWordIndices.add(globalWordIndex - 1)
            }

            if (parsedWords.isNotEmpty() || fullText.isNotBlank()) {
                sections.add(
                    ParsedSection(
                        sectionIndex = pageNum,
                        sourcePage = pageNum,
                        title = "Sayfa $pageNum",
                        fullText = fullText,
                        paragraphs = parsedParagraphs,
                        words = parsedWords
                    )
                )
            }
        }

        ParsedDocument(
            title = pdfTitle,
            sections = sections,
            totalWords = globalWordIndex,
            totalSourcePages = totalPdfPages,
            isPdf = true,
            paragraphEndWordIndices = paragraphEndWordIndices
        ).normalized()
    }

    suspend fun extractPageText(context: Context, uri: Uri, pageIndex: Int): String = withContext(Dispatchers.IO) {
        var pageText = ""
        val isOcrEnabled = settingsRepository.enablePdfOcrFallbackFlow.first()
        val fingerprint = getFileFingerprint(context, uri)

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            val document = PDDocument.load(inputStream)
            try {
                if (pageIndex in 1..document.numberOfPages) {
                    val stripper = PDFTextStripper()
                    stripper.sortByPosition = true
                    stripper.startPage = pageIndex
                    stripper.endPage = pageIndex

                    pageText = stripper.getText(document)

                    if (isOcrEnabled && !isMeaningfulText(pageText)) {
                        val cache = bookDao.getOcrCache(uri.toString(), pageIndex, fingerprint)
                        if (cache != null) {
                            pageText = cache.extractedText
                        } else {
                            val ocrText = ocrService.extractTextFromPage(uri, pageIndex)
                            if (ocrText.isNotBlank()) {
                                pageText = ocrText
                                bookDao.insertOcrCache(
                                    OcrCacheEntity(uri.toString(), pageIndex, fingerprint, ocrText)
                                )
                            }
                        }
                    }
                }
            } finally {
                runCatching { document.close() }
            }
        }

        // Same paragraph building logic as the full parse, so both views read identically.
        val lines = pageText.split('\n').map { it.trimEnd() }.filter { it.isNotEmpty() }
        PdfTextReflow.buildParagraphs(lines).joinToString("\n\n")
    }

    private fun isMeaningfulText(text: String): Boolean {
        if (text.isBlank()) return false
        val cleanText = text.replace(Regex("\\s+"), "")
        if (cleanText.isEmpty()) return false

        // Eğer PDFBox text extraction başarısız olmuşsa genellikle bolca control character döner veya bomboş olur.
        val hasAlphanumeric = cleanText.any { it.isLetterOrDigit() }
        if (!hasAlphanumeric) return false

        val controlCharsCount = text.count { it.isISOControl() && it != '\n' && it != '\r' && it != '\t' }
        if (controlCharsCount > text.length * 0.3) return false // Gürültülü/Bozuk sayfa

        return true
    }

    private fun getFileFingerprint(context: Context, uri: Uri): String {
        var size = "0"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex != -1) {
                        size = cursor.getString(sizeIndex) ?: "0"
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return "${uri.lastPathSegment}_$size"
    }
}
