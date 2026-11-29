package com.speedreader.app.domain.statistics

import com.speedreader.app.data.local.ReadingSessionDao
import com.speedreader.app.data.local.ReadingSessionEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingSessionTrackerTest {
    @Test
    fun forwardAndBackwardScrubsAloneDoNotCreateAReadingSession() = runTest {
        val dao = RecordingSessionDao()
        val tracker = ReadingSessionTracker(dao, backgroundScope) { testScheduler.currentTime }
        tracker.startOrUpdateSession("book", "Test", "EPUB", "RSVP", startWord = 10)
        tracker.updateProgress(200)
        tracker.updateProgress(50)
        tracker.finishSession()

        runCurrent()
        assertTrue(dao.sessions.isEmpty())
    }

    @Test
    fun completedExposuresAndActiveDurationAreIndependentOfPositionAndPauses() = runTest {
        val dao = RecordingSessionDao()
        var now = 0L
        val tracker = ReadingSessionTracker(dao, backgroundScope) { now }
        tracker.startOrUpdateSession("book", "Test", "EPUB", "RSVP", startWord = 10)
        now += 1_000
        tracker.recordExposure(7, 17)
        tracker.pause()

        now += 60_000 // A plan wait or user pause is not active time.
        tracker.updateProgress(300)
        tracker.recordExposure(100, 400) // No exposure can complete while paused.
        tracker.resume()
        now += 2_000
        tracker.recordExposure(8, 308)
        tracker.updateProgress(2) // Seek backward before exiting.
        tracker.finishSession()
        runCurrent()

        val session = dao.sessions.single()
        assertEquals(15, session.wordsRead)
        assertEquals(3_000L, session.activeDurationMs)
        assertEquals(10, session.startWordIndex)
        assertEquals(2, session.endWordIndex)
    }

    @Test
    fun realPlaybackAndCompletedPageWordsCountWithoutCreditingNavigation() = runTest {
        val dao = RecordingSessionDao()
        val tracker = ReadingSessionTracker(dao, backgroundScope) { testScheduler.currentTime }
        tracker.startOrUpdateSession("book", "Test", "EPUB", "Line", startWord = 10)
        tracker.recordReadingProgress(10, 19)
        tracker.updateProgress(80) // Next-line/page controls can jump to any position.
        tracker.recordReadingProgress(80, 86)
        tracker.updateProgress(5)
        tracker.finishSession()

        tracker.startOrUpdateSession("book", "Test", "EPUB", "Normal", startWord = 300)
        tracker.recordExposure(24, 324)
        tracker.updateProgress(1_400) // A page scrub only updates position metadata.
        tracker.finishSession()
        runCurrent()

        assertEquals(listOf(15, 24), dao.sessions.map { it.wordsRead })
        assertEquals(listOf(5, 1_400), dao.sessions.map { it.endWordIndex })
    }

    @Test
    fun closingAnOldReaderCannotPauseOrFinishTheNewReadersSession() = runTest {
        val dao = RecordingSessionDao()
        val tracker = ReadingSessionTracker(dao, backgroundScope) { testScheduler.currentTime }
        val normal = Any()
        val rsvp = Any()
        tracker.startOrUpdateSession("book", "Test", "EPUB", "Normal", 0, owner = normal)
        tracker.recordExposure(25, 25, owner = normal)

        tracker.startOrUpdateSession("book", "Test", "EPUB", "RSVP", 25, owner = rsvp)
        tracker.pause(owner = normal)
        tracker.finishSession(owner = normal)
        tracker.recordExposure(15, 40, owner = rsvp)
        tracker.finishSession(owner = rsvp)
        runCurrent()

        assertEquals(listOf("Normal", "RSVP"), dao.sessions.map { it.readingMode })
        assertEquals(listOf(25, 15), dao.sessions.map { it.wordsRead })
    }

    private class RecordingSessionDao : ReadingSessionDao {
        val sessions = mutableListOf<ReadingSessionEntity>()

        override suspend fun insertSession(session: ReadingSessionEntity): Long {
            sessions.add(session)
            return 1L
        }

        override fun getAllSessions(): Flow<List<ReadingSessionEntity>> = emptyFlow()
        override fun getSessionsSince(sinceTimestamp: Long): Flow<List<ReadingSessionEntity>> = emptyFlow()
        override fun getSessionsBetween(sinceTimestamp: Long, untilTimestamp: Long): Flow<List<ReadingSessionEntity>> = emptyFlow()
        override fun getTotalActiveDurationMs(): Flow<Long?> = emptyFlow()
        override fun getTotalWordsRead(): Flow<Int?> = emptyFlow()
        override fun getTotalActiveDurationMsSince(since: Long): Flow<Long?> = emptyFlow()
        override fun getTotalWordsReadSince(since: Long): Flow<Int?> = emptyFlow()
        override fun getTotalActiveDurationMsByMode(mode: String): Flow<Long?> = emptyFlow()
        override fun getTotalWordsReadByMode(mode: String): Flow<Int?> = emptyFlow()
        override fun getSessionCountByMode(mode: String): Flow<Int> = emptyFlow()
        override suspend fun deleteSessionsBetween(sinceTimestamp: Long, untilTimestamp: Long) = Unit
        override suspend fun deleteAllSessions() = Unit
    }
}
