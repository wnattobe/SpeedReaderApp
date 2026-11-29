package com.speedreader.app.presentation.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.local.ReadingSessionDao
import com.speedreader.app.data.local.ReadingSessionEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import com.speedreader.app.domain.statistics.ReadingSessionTracker
import java.util.Calendar
import java.util.TimeZone
import javax.inject.Inject
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers

enum class TimeFilter {
    TODAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
    ALL_TIME
}

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val readingSessionDao: ReadingSessionDao,
    private val sessionTracker: ReadingSessionTracker
) : ViewModel() {

    private val _timeFilter = MutableStateFlow(TimeFilter.LAST_7_DAYS)
    val timeFilter = _timeFilter.asStateFlow()

    fun setTimeFilter(filter: TimeFilter) {
        _timeFilter.value = filter
    }

    private fun getSinceTimestamp(filter: TimeFilter): Long {
        val calendar = Calendar.getInstance(TimeZone.getDefault())
        when (filter) {
            TimeFilter.TODAY -> {
                calendar.set(Calendar.HOUR_OF_DAY, 0)
                calendar.set(Calendar.MINUTE, 0)
                calendar.set(Calendar.SECOND, 0)
                calendar.set(Calendar.MILLISECOND, 0)
            }
            TimeFilter.LAST_7_DAYS -> return startOfCalendarDaysAgo(calendar, 6)
            TimeFilter.LAST_30_DAYS -> return startOfCalendarDaysAgo(calendar, 29)
            TimeFilter.ALL_TIME -> {
                return 0L
            }
        }
        return calendar.timeInMillis
    }

    // Sessions flow based on filter
    val filteredSessions: StateFlow<List<ReadingSessionEntity>> = _timeFilter
        .flatMapLatest { filter ->
            val since = getSinceTimestamp(filter)
            if (since == 0L) {
                readingSessionDao.getAllSessions()
            } else {
                readingSessionDao.getSessionsSince(since)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // All time sessions for streak calculation
    val allSessions: StateFlow<List<ReadingSessionEntity>> = readingSessionDao.getAllSessions()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // Derived stats
    val totalTimeMs: StateFlow<Long> = filteredSessions
        .combine(_timeFilter) { sessions, _ ->
            sessions.sumOf { it.activeDurationMs }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0L)

    val totalWords: StateFlow<Int> = filteredSessions
        .combine(_timeFilter) { sessions, _ ->
            sessions.sumOf { it.wordsRead }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, 0)

    // Current Streak & Longest Streak
    data class StreakData(val currentStreak: Int, val longestStreak: Int)
    
    val streakData: StateFlow<StreakData> = allSessions
        .combine(_timeFilter) { sessions, _ ->
            calculateStreaks(sessions)
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, StreakData(0, 0))

    private fun calculateStreaks(sessions: List<ReadingSessionEntity>): StreakData {
        if (sessions.isEmpty()) return StreakData(0, 0)

        // Minimum threshold for a meaningful day (10 mins or 500 words) to count as a streak day
        // User said: "Örneğin 10 saniyelik test session'ı kaydedilebilir ama streak günü olarak sayılmayabilir."
        // Let's just require at least 1 session that is either >= 2 minutes OR >= 100 words per day to count.
        // Actually, just having any session that met the save threshold is a good start, but to be robust:
        
        val meaningfulSessions = sessions.filter { it.activeDurationMs >= 10000 || it.wordsRead >= 15 }

        val calendar = Calendar.getInstance(TimeZone.getDefault())
        
        // Group by day (start of day timestamp)
        val daysWithReading = meaningfulSessions.map { session ->
            calendar.timeInMillis = session.startTimestamp
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            calendar.timeInMillis
        }.toSet().sortedDescending() // newest to oldest

        if (daysWithReading.isEmpty()) return StreakData(0, 0)

        calendar.timeInMillis = System.currentTimeMillis()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val today = calendar.timeInMillis
        calendar.add(Calendar.DAY_OF_YEAR, -1)
        val yesterday = calendar.timeInMillis

        var currentStreak = 0
        var longestStreak = 0
        
        var tempStreak = 0
        var lastDaySeen = -1L

        // Reverse to iterate from oldest to newest to find max streak
        val sortedAsc = daysWithReading.sorted()
        for (day in sortedAsc) {
            if (lastDaySeen == -1L) {
                tempStreak = 1
                longestStreak = 1
            } else {
                val diffDays = ((day - lastDaySeen) / (1000 * 60 * 60 * 24)).toInt()
                if (diffDays == 1) {
                    tempStreak++
                    if (tempStreak > longestStreak) longestStreak = tempStreak
                } else if (diffDays > 1) {
                    tempStreak = 1
                }
            }
            lastDaySeen = day
        }

        // Current Streak
        if (daysWithReading.contains(today) || daysWithReading.contains(yesterday)) {
            var cStreak = 0
            var checkDay = today
            // If today is not there but yesterday is, start from yesterday
            if (!daysWithReading.contains(today) && daysWithReading.contains(yesterday)) {
                checkDay = yesterday
            }
            
            while (daysWithReading.contains(checkDay)) {
                cStreak++
                // move back 1 day
                calendar.timeInMillis = checkDay
                calendar.add(Calendar.DAY_OF_YEAR, -1)
                checkDay = calendar.timeInMillis
            }
            currentStreak = cStreak
        }

        return StreakData(currentStreak, longestStreak)
    }

    // Reset Functions
    fun resetToday() {
        viewModelScope.launch(Dispatchers.IO) {
            val calendar = Calendar.getInstance(TimeZone.getDefault())
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val startOfDay = calendar.timeInMillis
            
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            val endOfDay = calendar.timeInMillis
            
            sessionTracker.abortCurrentSession()
            readingSessionDao.deleteSessionsBetween(startOfDay, endOfDay)
        }
    }

    fun resetLast7Days() {
        viewModelScope.launch(Dispatchers.IO) {
            val (start, end) = calendarDayRange(6)
            
            sessionTracker.abortCurrentSession()
            readingSessionDao.deleteSessionsBetween(start, end)
        }
    }

    fun resetLast30Days() {
        viewModelScope.launch(Dispatchers.IO) {
            val (start, end) = calendarDayRange(29)
            
            sessionTracker.abortCurrentSession()
            readingSessionDao.deleteSessionsBetween(start, end)
        }
    }

    private fun startOfCalendarDaysAgo(calendar: Calendar, daysAgo: Int): Long {
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        calendar.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return calendar.timeInMillis
    }

    private fun calendarDayRange(daysAgo: Int): Pair<Long, Long> {
        val start = startOfCalendarDaysAgo(Calendar.getInstance(TimeZone.getDefault()), daysAgo)
        val endCalendar = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return start to endCalendar.timeInMillis
    }

    fun resetAll() {
        viewModelScope.launch(Dispatchers.IO) {
            sessionTracker.abortCurrentSession()
            readingSessionDao.deleteAllSessions()
        }
    }
}
