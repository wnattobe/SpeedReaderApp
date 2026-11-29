package com.speedreader.app.domain.statistics

import com.speedreader.app.data.local.ReadingSessionDao
import com.speedreader.app.data.local.ReadingSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class ReadingSessionTracker @Inject constructor(
    private val readingSessionDao: ReadingSessionDao
) {
    private var isSessionActive = false
    private var sessionStartTime = 0L
    private var lastResumeTime = 0L
    private var totalActiveDurationMs = 0L
    
    private var currentBookUri = ""
    private var currentBookTitle = ""
    private var currentDocumentType = ""
    private var currentReadingMode = ""
    
    private var startWordIndex = 0
    private var currentWordIndex = 0

    fun startOrUpdateSession(
        bookUri: String,
        bookTitle: String,
        documentType: String,
        readingMode: String,
        startWord: Int
    ) {
        // If mode or book changes, finish previous
        if (isSessionActive && (currentBookUri != bookUri || currentReadingMode != readingMode)) {
            finishSession(false)
        }
        
        if (!isSessionActive) {
            isSessionActive = true
            sessionStartTime = System.currentTimeMillis()
            lastResumeTime = sessionStartTime
            totalActiveDurationMs = 0L
            
            currentBookUri = bookUri
            currentBookTitle = bookTitle
            currentDocumentType = documentType
            currentReadingMode = readingMode
            startWordIndex = startWord
            currentWordIndex = startWord
        } else if (lastResumeTime == 0L) {
            // It was active but paused, so we resume
            resume()
        }
        if (isSessionActive) {
            currentBookTitle = bookTitle
            currentDocumentType = documentType
        }
    }

    fun updateProgress(currentWord: Int) {
        if (isSessionActive) {
            currentWordIndex = currentWord
        }
    }

    fun pause() {
        if (isSessionActive && lastResumeTime > 0) {
            totalActiveDurationMs += (System.currentTimeMillis() - lastResumeTime)
            lastResumeTime = 0L
        }
    }

    fun resume() {
        if (!isSessionActive && currentBookUri.isNotEmpty()) {
            // Start a new session from this point because the old one was aborted
            isSessionActive = true
            sessionStartTime = System.currentTimeMillis()
            lastResumeTime = sessionStartTime
            totalActiveDurationMs = 0L
            startWordIndex = currentWordIndex
        } else if (isSessionActive && lastResumeTime == 0L) {
            lastResumeTime = System.currentTimeMillis()
        }
    }
    
    fun abortCurrentSession() {
        if (isSessionActive) {
            isSessionActive = false
            totalActiveDurationMs = 0L
            lastResumeTime = 0L
            // We keep currentBookUri, etc. so resume() can start a new session seamlessly if the user continues reading
        }
    }

    fun finishSession(completed: Boolean = false) {
        if (!isSessionActive) return
        
        pause() // Ensure last active duration is added
        
        val wordsRead = abs(currentWordIndex - startWordIndex)
        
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
            
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { readingSessionDao.insertSession(session) }
                    .onFailure { android.util.Log.e("ReadingSessionTracker", "Reading session could not be saved", it) }
            }
        }
        
        isSessionActive = false
        totalActiveDurationMs = 0L
        lastResumeTime = 0L
    }
}
