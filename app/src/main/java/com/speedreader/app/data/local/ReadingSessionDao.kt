package com.speedreader.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ReadingSessionEntity): Long

    @Query("SELECT * FROM reading_sessions ORDER BY startTimestamp DESC")
    fun getAllSessions(): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions WHERE startTimestamp >= :sinceTimestamp ORDER BY startTimestamp DESC")
    fun getSessionsSince(sinceTimestamp: Long): Flow<List<ReadingSessionEntity>>
    
    @Query("SELECT * FROM reading_sessions WHERE startTimestamp >= :sinceTimestamp AND startTimestamp <= :untilTimestamp ORDER BY startTimestamp DESC")
    fun getSessionsBetween(sinceTimestamp: Long, untilTimestamp: Long): Flow<List<ReadingSessionEntity>>

    @Query("SELECT SUM(activeDurationMs) FROM reading_sessions")
    fun getTotalActiveDurationMs(): Flow<Long?>

    @Query("SELECT SUM(wordsRead) FROM reading_sessions")
    fun getTotalWordsRead(): Flow<Int?>
    
    @Query("SELECT SUM(activeDurationMs) FROM reading_sessions WHERE startTimestamp >= :since")
    fun getTotalActiveDurationMsSince(since: Long): Flow<Long?>

    @Query("SELECT SUM(wordsRead) FROM reading_sessions WHERE startTimestamp >= :since")
    fun getTotalWordsReadSince(since: Long): Flow<Int?>

    // For mode-based averages
    @Query("SELECT SUM(wordsRead) FROM reading_sessions WHERE readingMode = :mode")
    fun getTotalWordsReadByMode(mode: String): Flow<Int?>

    @Query("SELECT SUM(activeDurationMs) FROM reading_sessions WHERE readingMode = :mode")
    fun getTotalActiveDurationMsByMode(mode: String): Flow<Long?>
    
    @Query("SELECT COUNT(*) FROM reading_sessions WHERE readingMode = :mode")
    fun getSessionCountByMode(mode: String): Flow<Int>

    @Query("DELETE FROM reading_sessions WHERE startTimestamp >= :sinceTimestamp AND startTimestamp < :untilTimestamp")
    suspend fun deleteSessionsBetween(sinceTimestamp: Long, untilTimestamp: Long)

    @Query("DELETE FROM reading_sessions")
    suspend fun deleteAllSessions()
}
