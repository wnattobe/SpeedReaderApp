package com.speedreader.app.domain.statistics

import com.speedreader.app.data.local.ReadingSessionDao
import com.speedreader.app.data.local.ReadingSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReadingSessionTracker @Inject constructor(
    private val readingSessionDao: ReadingSessionDao,
    private val applicationScope: CoroutineScope
) {
    private var elapsedTimeMs: () -> Long = { System.nanoTime() / 1_000_000L }

    internal constructor(
        readingSessionDao: ReadingSessionDao,
        applicationScope: CoroutineScope,
        elapsedTimeMs: () -> Long
    ) : this(readingSessionDao, applicationScope) {
        this.elapsedTimeMs = elapsedTimeMs
    }

    private var isSessionActive = false
    private var sessionStartTime = 0L
    private var lastResumeTime: Long? = null
    private var totalActiveDurationMs = 0L
    
    private var currentBookUri = ""
    private var currentBookTitle = ""
    private var currentDocumentType = ""
    private var currentReadingMode = ""
    // Navigation can dispose the outgoing composition after another reader has started.
    private var currentOwner: Any? = null
    
    private var startWordIndex = 0
    private var currentWordIndex = 0
    private var completedWords = 0

    @Synchronized
    fun startOrUpdateSession(
        bookUri: String,
        bookTitle: String,
        documentType: String,
        readingMode: String,
        startWord: Int,
        owner: Any? = null
    ) {
        if (isSessionActive && (currentOwner !== owner || currentBookUri != bookUri || currentReadingMode != readingMode)) {
            finishSession(owner = currentOwner)
        }
        
        if (!isSessionActive) {
            isSessionActive = true
            sessionStartTime = System.currentTimeMillis()
            lastResumeTime = elapsedTimeMs()
            totalActiveDurationMs = 0L
            completedWords = 0
            
            currentBookUri = bookUri
            currentBookTitle = bookTitle
            currentDocumentType = documentType
            currentReadingMode = readingMode
            currentOwner = owner
            startWordIndex = startWord
            currentWordIndex = startWord
        } else if (lastResumeTime == null) {
            // It was active but paused, so we resume
            resume(owner)
        }
        if (isSessionActive) {
            currentBookTitle = bookTitle
            currentDocumentType = documentType
        }
    }

    /** Updates position metadata without recording an exposure. */
    @Synchronized
    fun updateProgress(currentWord: Int, owner: Any? = null) {
        if (isSessionActive && currentOwner === owner) {
            currentWordIndex = currentWord
        }
    }

    @Synchronized
    fun recordExposure(wordCount: Int, endWordIndex: Int, owner: Any? = null) {
        if (!isSessionActive || currentOwner !== owner || lastResumeTime == null || wordCount <= 0) return
        completedWords += wordCount
        currentWordIndex = endWordIndex
    }

    /** Both indices belong to the same uninterrupted span of paced reading. */
    fun recordReadingProgress(fromWordIndex: Int, toWordIndex: Int, owner: Any? = null) {
        recordExposure(toWordIndex - fromWordIndex, toWordIndex, owner)
    }

    @Synchronized
    fun pause(owner: Any? = null) {
        if (currentOwner !== owner) return
        val resumedAt = lastResumeTime ?: return
        totalActiveDurationMs += elapsedTimeMs() - resumedAt
        lastResumeTime = null
    }

    @Synchronized
    fun resume(owner: Any? = null) {
        if (currentOwner !== owner) return
        if (!isSessionActive && currentBookUri.isNotEmpty()) {
            // Start a new session from this point because the old one was aborted
            isSessionActive = true
            sessionStartTime = System.currentTimeMillis()
            lastResumeTime = elapsedTimeMs()
            totalActiveDurationMs = 0L
            completedWords = 0
            startWordIndex = currentWordIndex
        } else if (isSessionActive && lastResumeTime == null) {
            lastResumeTime = elapsedTimeMs()
        }
    }
    
    @Synchronized
    fun abortCurrentSession() {
        if (isSessionActive) {
            isSessionActive = false
            totalActiveDurationMs = 0L
            lastResumeTime = null
            completedWords = 0
            // We keep currentBookUri, etc. so resume() can start a new session seamlessly if the user continues reading
        }
    }

    @Synchronized
    fun finishSession(completed: Boolean = false, owner: Any? = null) {
        if (!isSessionActive || currentOwner !== owner) return
        
        pause(owner)
        
        val wordsRead = completedWords
        
        // Filter out short/meaningless sessions
        // Rule: save if activeDurationMs >= 10 seconds OR wordsRead >= 15
        if (totalActiveDurationMs >= 10000 || wordsRead >= 15) {
            val endTimestamp = System.currentTimeMillis()
            
            val minutes = totalActiveDurationMs / 60000f
            val effectiveWpm = if (minutes > 0) (wordsRead / minutes).toInt() else 0
            
            val session = ReadingSessionEntity(
                bookUri = currentBookUri,
                bookTitle = currentBookTitle,
                documentType = currentDocumentType,
                readingMode = currentReadingMode,
                startTimestamp = sessionStartTime,
                endTimestamp = endTimestamp,
                activeDurationMs = totalActiveDurationMs,
                wordsRead = wordsRead,
                startWordIndex = startWordIndex,
                endWordIndex = currentWordIndex,
                effectiveWpm = effectiveWpm,
                completed = completed
            )
            
            applicationScope.launch {
                runCatching { readingSessionDao.insertSession(session) }
                    .onFailure { android.util.Log.e("ReadingSessionTracker", "Reading session could not be saved", it) }
            }
        }
        
        isSessionActive = false
        totalActiveDurationMs = 0L
        lastResumeTime = null
        completedWords = 0
    }
}
