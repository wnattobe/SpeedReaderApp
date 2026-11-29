package com.speedreader.app.presentation.rsvp

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.data.parser.EpubParser
import com.speedreader.app.data.parser.PdfParser
import com.speedreader.app.data.repository.SettingsRepository
import com.speedreader.app.domain.rsvp.SpeedReadingEngine
import com.speedreader.app.domain.statistics.ReadingSessionTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.speedreader.app.presentation.reader.PaginationEngine
import com.speedreader.app.presentation.reader.ReaderPage
import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedWord

@HiltViewModel
class RsvpViewModel @Inject constructor(
    val engine: SpeedReadingEngine,
    private val pdfParser: PdfParser,
    private val epubParser: EpubParser,
    private val bookDao: BookDao,
    val settingsRepository: SettingsRepository,
    val sessionTracker: ReadingSessionTracker,
    private val applicationScope: CoroutineScope,
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    val bookUriString: String = savedStateHandle.get<String>("bookUri") ?: ""
    private val startIndexParam: Int = savedStateHandle.get<String>("startIndex")?.toIntOrNull() ?: -1

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _totalWords = MutableStateFlow(0)
    val totalWords: StateFlow<Int> = _totalWords.asStateFlow()
    
    private val _totalSourcePages = MutableStateFlow(0)
    val totalSourcePages: StateFlow<Int> = _totalSourcePages.asStateFlow()
    
    private val _isPdf = MutableStateFlow(false)
    val isPdf: StateFlow<Boolean> = _isPdf.asStateFlow()
    
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _document = MutableStateFlow<ParsedDocument?>(null)
    val document: StateFlow<ParsedDocument?> = _document.asStateFlow()

    private val _dynamicPages = MutableStateFlow<List<ReaderPage>>(emptyList())
    val dynamicPages: StateFlow<List<ReaderPage>> = _dynamicPages.asStateFlow()

    init {
        // Observe settings and apply to engine
        combine(
            settingsRepository.rsvpWpmFlow,
            settingsRepository.rsvpSmartPauseLevelFlow,
            settingsRepository.rsvpLongWordDelayFlow,
            settingsRepository.rsvpParagraphDelayFlow,
            settingsRepository.rsvpChunkModeFlow
        ) { wpm, pauseLevel, longWord, paraDelay, chunking ->
            engine.applySettings(wpm, pauseLevel, longWord, paraDelay, chunking)
        }.launchIn(viewModelScope)

        settingsRepository.fontSizeFlow.onEach { fontSizeSp ->
            val doc = _document.value
            if (doc != null && !doc.isPdf) {
                _dynamicPages.value = PaginationEngine.paginate(doc, fontSizeSp)
            }
        }.launchIn(viewModelScope)
    }

    fun loadDocument(context: Context) {
        // Guard against double load: LaunchedEffect(Unit) re-runs after configuration
        // changes (rotation). The ViewModel survives those, and re-parsing would both
        // waste work (PDF OCR is expensive) and reset the position via setDocument.
        if (_document.value != null) return

        if (bookUriString.isEmpty()) {
            _isLoading.value = false
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val bookEntity = bookDao.getBookByUri(bookUriString)
                val uri = Uri.parse(bookUriString)
                
                val isEpub = bookEntity?.format == "EPUB" || bookUriString.contains(".epub", ignoreCase = true)
                
                val parsedDoc = if (isEpub) {
                    epubParser.parse(context, uri) { page, total, status ->
                        _errorMessage.value = "$status ($page / $total)"
                    }
                } else {
                    pdfParser.parse(context, uri) { page, total, status ->
                        _errorMessage.value = "$status ($page / $total)"
                    }
                }
                
                _errorMessage.value = null // Clear progress message
                _totalWords.value = parsedDoc.totalWords
                _totalSourcePages.value = parsedDoc.totalSourcePages
                _isPdf.value = parsedDoc.isPdf
                
                val startingIndex = if (startIndexParam >= 0) {
                    startIndexParam
                } else {
                    bookEntity?.lastReadPosition ?: 0
                }
                
                _document.value = parsedDoc

                // Initial pagination for EPUB: without this, dynamicPages stays empty until
                // the user changes the font size and page numbers fall back to a rough
                // words-per-page estimate.
                if (!parsedDoc.isPdf) {
                    val fontSize = settingsRepository.fontSizeFlow.first()
                    _dynamicPages.value = PaginationEngine.paginate(parsedDoc, fontSize)
                }

                engine.setDocument(parsedDoc, startingIndex)
                
            } catch (e: Exception) {
                e.printStackTrace()
                // A readable message for the reader; the stack trace only goes to logcat.
                android.util.Log.e("RsvpViewModel", "Belge yüklenemedi: $bookUriString", e)
                _errorMessage.value = "Belge açılamadı. Dosya bozuk veya desteklenmeyen bir biçimde olabilir."
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun saveProgress() {
        if (bookUriString.isEmpty() || _totalWords.value == 0) return

        // Snapshot engine/VM state synchronously: after onCleared() (or mid-teardown)
        // the engine may be cleared asynchronously and reset its index to 0.
        val currentIndex = engine.currentWordIndex.value
        val totalWords = _totalWords.value
        val isPdf = _isPdf.value
        val pdfPage = engine.currentPdfPage.value
        val totalPdfPages = _totalSourcePages.value

        // Write on the app-lifetime scope: viewModelScope is cancelled before
        // onCleared() runs, so launching there can silently drop the write.
        applicationScope.launch {
            if (isPdf) {
                if (pdfPage > 0 && totalPdfPages > 0) {
                    val pdfProgress = ((pdfPage.toFloat() / totalPdfPages) * 100).toInt().coerceIn(1, 100)
                    bookDao.updatePdfProgress(bookUriString, pdfPage, totalPdfPages, pdfProgress)
                }
            } else {
                val progressPercent = ((currentIndex.toFloat() / totalWords) * 100).toInt().coerceIn(0, 100)
                bookDao.updateProgress(bookUriString, currentIndex, progressPercent)
            }
        }
    }

    override fun onCleared() {
        engine.pause()
        saveProgress()
        engine.clearDocument()
        super.onCleared()
    }
}
