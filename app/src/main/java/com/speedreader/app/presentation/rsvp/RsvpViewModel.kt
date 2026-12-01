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
import com.speedreader.app.domain.rsvp.RsvpChunk
import com.speedreader.app.domain.rsvp.RsvpExposureListener
import com.speedreader.app.domain.rsvp.SpeedReadingEngine
import com.speedreader.app.domain.statistics.ReadingSessionTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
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
import com.speedreader.app.presentation.reader.documentErrorMessage
import com.speedreader.app.presentation.reader.observeReadingTimeCosts
import com.speedreader.app.domain.model.ParsedDocument

@HiltViewModel
class RsvpViewModel @Inject constructor(
    val engine: SpeedReadingEngine,
    private val pdfParser: PdfParser,
    private val epubParser: EpubParser,
    private val bookDao: BookDao,
    val settingsRepository: SettingsRepository,
    private val sessionTracker: ReadingSessionTracker,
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
    internal val readingTimeCosts = observeReadingTimeCosts(_document.asStateFlow(), settingsRepository, viewModelScope)

    private val _dynamicPages = MutableStateFlow<List<ReaderPage>>(emptyList())
    val dynamicPages: StateFlow<List<ReaderPage>> = _dynamicPages.asStateFlow()

    private val sessionOwner = Any()

    init {
        engine.exposureListener = object : RsvpExposureListener {
            override fun onExposureStarted(document: ParsedDocument, index: Int) {
                sessionTracker.startOrUpdateSession(
                    bookUri = bookUriString,
                    bookTitle = document.title,
                    documentType = if (document.isPdf) "PDF" else "EPUB",
                    readingMode = "RSVP",
                    startWord = index,
                    owner = sessionOwner
                )
            }

            override fun onExposureStopped() = sessionTracker.pause(sessionOwner)

            override fun onChunkCompleted(chunk: RsvpChunk) {
                sessionTracker.recordExposure(chunk.size, chunk.endExclusiveIndex, sessionOwner)
            }
        }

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

    fun finishReadingSession() {
        engine.pause()
        sessionTracker.updateProgress(engine.currentWordIndex.value, sessionOwner)
        sessionTracker.finishSession(owner = sessionOwner)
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
            _errorMessage.value = null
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
                
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = context.documentErrorMessage(e) ?: run {
                    android.util.Log.e("RsvpViewModel", "Belge yüklenemedi: $bookUriString", e)
                    "Belge açılamadı. Dosya bozuk veya desteklenmeyen bir biçimde olabilir."
                }
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun saveProgress() {
        if (bookUriString.isEmpty()) return
        // A single published snapshot carries the saved index and its document, even during a plan wait.
        val display = engine.display.value
        val doc = display.revision.document ?: return
        if (doc.totalWords <= 0) return
        val currentIndex = display.index
        val pdfPage = doc.getSectionAt(display.chunk?.startIndex ?: currentIndex)?.sourcePage ?: -1

        // Write on the app-lifetime scope: viewModelScope is cancelled before
        // onCleared() runs, so launching there can silently drop the write.
        applicationScope.launch {
            if (doc.isPdf) {
                if (pdfPage > 0 && doc.totalSourcePages > 0) {
                    val pdfProgress = ((pdfPage.toFloat() / doc.totalSourcePages) * 100).toInt().coerceIn(1, 100)
                    bookDao.updatePdfProgress(bookUriString, pdfPage, doc.totalSourcePages, pdfProgress)
                }
            } else {
                val progressPercent = ((currentIndex.toFloat() / doc.totalWords) * 100).toInt().coerceIn(0, 100)
                bookDao.updateProgress(bookUriString, currentIndex, progressPercent)
            }
        }
    }

    override fun onCleared() {
        finishReadingSession()
        saveProgress()
        engine.clearDocument()
        super.onCleared()
    }
}
