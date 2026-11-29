package com.speedreader.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [BookEntity::class, OcrCacheEntity::class, ReadingSessionEntity::class], version = 8, exportSchema = false)
abstract class SpeedReaderDatabase : RoomDatabase() {
    abstract val bookDao: BookDao
    abstract val readingSessionDao: ReadingSessionDao
}
