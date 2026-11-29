package com.speedreader.app.domain.training

import android.content.Context
import android.net.Uri
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.data.parser.EpubParser
import com.speedreader.app.data.parser.PdfParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import dagger.hilt.android.qualifiers.ApplicationContext

interface ExerciseContentProvider {
    suspend fun getWords(source: ExerciseContentSource): List<String>
    suspend fun getPhrases(source: ExerciseContentSource): List<String>
}

@Singleton
class DocumentExerciseContentProvider @Inject constructor(
    private val bookDao: BookDao,
    private val epubParser: EpubParser,
    private val pdfParser: PdfParser,
    @ApplicationContext private val context: Context
) : ExerciseContentProvider {

    // Cache the last parsed content to avoid re-parsing if the same source is used consecutively
    private var cachedUri: String? = null
    private var cachedWords: List<String> = emptyList()
    private var cachedPhrases: List<String> = emptyList()

    override suspend fun getWords(source: ExerciseContentSource): List<String> {
        return when (source) {
            is ExerciseContentSource.BuiltIn -> TextCorpus.getShuffledWords()
            is ExerciseContentSource.Book -> fetchFromBook(source.bookUri, source.startLocation).first
        }
    }

    override suspend fun getPhrases(source: ExerciseContentSource): List<String> {
        return when (source) {
            is ExerciseContentSource.BuiltIn -> TextCorpus.getSentences().shuffled()
            is ExerciseContentSource.Book -> fetchFromBook(source.bookUri, source.startLocation).second
        }
    }

    private suspend fun fetchFromBook(uriString: String, location: ExerciseSourceLocation?): Pair<List<String>, List<String>> = withContext(Dispatchers.IO) {
        // Since caching needs to account for location, let's include it in the cache key
        val cacheKey = uriString + "_" + location.toString()
        if (cachedUri == cacheKey && cachedWords.isNotEmpty()) {
            return@withContext Pair(cachedWords, cachedPhrases)
        }

        val bookEntity = bookDao.getBookByUri(uriString)
        if (bookEntity == null) {
            return@withContext Pair(emptyList(), emptyList())
        }

        val uri = Uri.parse(uriString)
        
        val words = mutableListOf<String>()
        val phrases = mutableListOf<String>()
        var wordCount = 0

        // Function to process raw text into words and phrases
        fun processText(text: String) {
            // Replace non-breaking spaces with normal spaces and remove zero-width chars
            val cleanedText = text.replace('\u00A0', ' ').replace("\u200B", "").replace("\u00AD", "")
            val paragraphs = cleanedText.split(Regex("\\n+")).filter { it.isNotBlank() }
            for (paragraph in paragraphs) {
                phrases.add(paragraph)
                val rawWords = paragraph.split(Regex("\\s+"))
                for (w in rawWords) {
                    val clean = w.trim()
                    if (clean.isNotBlank()) {
                        words.add(clean)
                        wordCount++
                    }
                }
                if (wordCount >= 2000) break
            }
        }

        if (location != null) {
            // Scoped extraction
            when (location) {
                is ExerciseSourceLocation.PdfPage -> {
                    var currentPage = location.pageIndex
                    val maxPages = bookEntity.totalPdfPages
                    if (maxPages <= 0 || currentPage !in 1..maxPages) {
                        return@withContext Pair(emptyList(), emptyList())
                    }
                    var direction = 1 // 1 for forward, -1 for backward
                    var steps = 0
                    
                    while (wordCount < 100 && steps < 10 && currentPage in 1..maxPages) {
                        val text = try { pdfParser.extractPageText(context, uri, currentPage) } catch (e: Exception) { "" }
                        if (text.isNotBlank()) {
                            processText(text)
                        }
                        
                        // Neighbor fallback search if not enough text
                        if (wordCount < 100) {
                            if (direction == 1) {
                                currentPage = location.pageIndex - ((steps + 1) / 2) // switch to backward
                                direction = -1
                            } else {
                                currentPage = location.pageIndex + ((steps + 2) / 2) // switch to forward
                                direction = 1
                            }
                            steps++
                        }
                    }
                }
                is ExerciseSourceLocation.EpubSection -> {
                    val readableSections = try {
                        epubParser.parse(context, uri, null).sections
                    } catch (_: Exception) {
                        emptyList()
                    }
                    val startIndex = readableSections.indexOfFirst { it.sectionIndex == location.sectionIndex }
                    if (startIndex < 0) return@withContext Pair(emptyList(), emptyList())

                    for (section in readableSections.drop(startIndex).take(5)) {
                        if (wordCount >= 100) break
                        processText(section.fullText)
                    }
                }
            }
        } else {
            // Whole document parsing (fallback for older API usages if any)
            val isEpub = bookEntity.format.equals("EPUB", ignoreCase = true)
            val parsedDoc = try {
                if (isEpub) {
                    epubParser.parse(context, uri, null)
                } else {
                    pdfParser.parse(context, uri, null)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }

            if (parsedDoc != null && parsedDoc.sections.isNotEmpty()) {
                for (section in parsedDoc.sections) {
                    processText(section.fullText)
                    if (wordCount >= 2000) break
                }
            }
        }

        cachedUri = cacheKey
        cachedWords = words
        cachedPhrases = phrases

        Pair(words, phrases)
    }
}
