package com.speedreader.app.presentation.reader

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.data.parser.EpubParser
import com.speedreader.app.data.parser.PdfParser
import com.speedreader.app.data.repository.EpubViewMode
import com.speedreader.app.data.repository.PdfViewMode
import com.speedreader.app.data.repository.SettingsRepository
import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedWord
import com.speedreader.app.domain.statistics.ReadingSessionTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NormalReaderViewModel @Inject constructor(
    private val pdfParser: PdfParser,
    private val epubParser: EpubParser,
    private val bookDao: BookDao,
    val settingsRepository: SettingsRepository,
    val sessionTracker: ReadingSessionTracker,
    private val applicationScope: CoroutineScope,
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    val bookUriString: String = savedStateHandle.get<String>("bookUri") ?: ""
    internal val sessionOwner = Any()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _document = MutableStateFlow<ParsedDocument?>(null)
    val document: StateFlow<ParsedDocument?> = _document.asStateFlow()
    internal val readingTimeCosts = observeReadingTimeCosts(document, settingsRepository, viewModelScope)

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _readerViewMode = MutableStateFlow("Loading")
    val readerViewMode: StateFlow<String> = _readerViewMode.asStateFlow()

    // Saved PDF page to restore on load
    private val _savedPdfPage = MutableStateFlow(0)
    val savedPdfPage: StateFlow<Int> = _savedPdfPage.asStateFlow()

    // Saved global word index for EPUBs
    private val _savedGlobalIndex = MutableStateFlow(0)
    val savedGlobalIndex: StateFlow<Int> = _savedGlobalIndex.asStateFlow()

    fun loadDocument(context: Context) {
        if (bookUriString.isEmpty()) {
            _isLoading.value = false
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val bookEntity = bookDao.getBookByUri(bookUriString)
                val uri = Uri.parse(bookUriString)
                
                val isEpub = bookEntity?.format == "EPUB" || bookUriString.contains(".epub", ignoreCase = true)
                
                if (isEpub) {
                    val epubModePref = settingsRepository.epubViewModeFlow.first()
                    android.util.Log.d("EPUB_DEBUG", "NormalReaderViewModel epubViewMode = ${epubModePref.name}")
                    
                    if (epubModePref == EpubViewMode.ORIGINAL_PAGE) {
                        _readerViewMode.value = "OriginalEpub"
                    } else if (epubModePref == EpubViewMode.TEXT) {
                        val parsedDoc = epubParser.parse(context, uri)
                        _document.value = parsedDoc
                        _readerViewMode.value = "Text"
                    } else { // Auto
                        // Default auto for EPUB is Text mode for now
                        val parsedDoc = epubParser.parse(context, uri)
                        _document.value = parsedDoc
                        _readerViewMode.value = "Text"
                    }
                } else {
                    val modePref = settingsRepository.pdfViewModeFlow.first()
                    android.util.Log.d("PDF_DEBUG", "NormalReaderViewModel pdfViewMode = ${modePref.name}")
                    
                    if (modePref == PdfViewMode.ORIGINAL_PAGE) {
                        _readerViewMode.value = "OriginalPage"
                    } else if (modePref == PdfViewMode.TEXT) {
                        val parsedDoc = pdfParser.parse(context, uri)
                        _document.value = parsedDoc
                        _readerViewMode.value = "Text"
                    } else { // Auto
                        val parsedDoc = pdfParser.parse(context, uri)
                        _document.value = parsedDoc
                        
                        // User's Auto logic:
                        val hasMeaningfulText = parsedDoc.totalWords > 0 
                        
                        if (hasMeaningfulText) {
                            _readerViewMode.value = "Text"
                        } else {
                            _readerViewMode.value = "OriginalPage"
                        }
                    }
                }

                // Restore last read PDF page
                if (bookEntity != null && bookEntity.lastPdfPage > 0) {
                    _savedPdfPage.value = bookEntity.lastPdfPage
                } else if (bookEntity != null && bookEntity.lastReadPosition > 0) {
                    _savedPdfPage.value = 0
                }
                
                if (bookEntity != null) {
                    _savedGlobalIndex.value = bookEntity.lastReadPosition
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = context.documentErrorMessage(e) ?: run {
                    android.util.Log.e("NormalReaderViewModel", "Belge yüklenemedi: $bookUriString", e)
                    "Belge açılamadı. Dosya bozuk veya desteklenmeyen bir biçimde olabilir."
                }
            } finally {
                _isLoading.value = false
            }
        }
        
        // Continuously observe book from DB so we get updates from RsvpScreen
        bookDao.getBookFlowByUri(bookUriString).onEach { bookEntity ->
            if (bookEntity != null) {
                _savedPdfPage.value = if (bookEntity.lastPdfPage > 0) bookEntity.lastPdfPage else 0
                _savedGlobalIndex.value = bookEntity.lastReadPosition
            }
        }.launchIn(viewModelScope)
    }

    /**
     * Save reading progress.
     * For PDF: saves real PDF page number and calculates real percentage.
     * For EPUB: saves word-based progress.
     */
    fun saveProgress(globalIndex: Int, pdfPage: Int = -1, totalPdfPages: Int = -1) {
        if (bookUriString.isEmpty()) return
        // Write on the app-lifetime scope: viewModelScope is cancelled before onCleared() runs, so
        // the final position could otherwise be lost when the reader leaves immediately.
        applicationScope.launch {
            val doc = _document.value ?: return@launch

            if (doc.isPdf && pdfPage > 0 && totalPdfPages > 0) {
                // PDF mode: save real PDF page
                val progressPercent = ((pdfPage.toFloat() / totalPdfPages) * 100).toInt().coerceIn(1, 100)
                bookDao.updatePdfProgress(bookUriString, pdfPage, totalPdfPages, progressPercent)
            } else {
                // EPUB mode: save word-based progress
                val totalWords = doc.totalWords
                if (totalWords == 0) return@launch
                val progressPercent = ((globalIndex.toFloat() / totalWords) * 100).toInt().coerceAtLeast(1)
                bookDao.updateProgress(bookUriString, globalIndex, progressPercent)
            }
        }
    }

}
