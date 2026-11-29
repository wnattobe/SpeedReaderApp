package com.speedreader.app.di

import android.app.Application
import androidx.room.Room
import com.speedreader.app.data.local.SpeedReaderDatabase
import com.speedreader.app.domain.rsvp.SmartPauseCalculator
import com.speedreader.app.domain.rsvp.SpeedReadingEngine
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(app: Application): SpeedReaderDatabase {
        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `page_cache`")
            }
        }

        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `ocr_cache`")
                db.execSQL("""
                    CREATE TABLE `ocr_cache` (
                        `bookUri` TEXT NOT NULL, 
                        `pageNumber` INTEGER NOT NULL, 
                        `sourceFingerprint` TEXT NOT NULL, 
                        `extractedText` TEXT NOT NULL, 
                        PRIMARY KEY(`bookUri`, `pageNumber`, `sourceFingerprint`)
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `reading_sessions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `bookUri` TEXT NOT NULL, 
                        `bookTitle` TEXT NOT NULL, 
                        `documentType` TEXT NOT NULL, 
                        `readingMode` TEXT NOT NULL, 
                        `startTimestamp` INTEGER NOT NULL, 
                        `endTimestamp` INTEGER NOT NULL, 
                        `activeDurationMs` INTEGER NOT NULL, 
                        `wordsRead` INTEGER NOT NULL, 
                        `startWordIndex` INTEGER NOT NULL, 
                        `endWordIndex` INTEGER NOT NULL, 
                        `effectiveWpm` INTEGER NOT NULL, 
                        `completed` INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        return Room.databaseBuilder(
            app,
            SpeedReaderDatabase::class.java,
            "speedreader_db"
        ).addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8).build()
    }

    @Provides
    @Singleton
    fun provideBookDao(db: SpeedReaderDatabase) = db.bookDao
    
    @Provides
    @Singleton
    fun provideReadingSessionDao(db: SpeedReaderDatabase) = db.readingSessionDao

    @Provides
    @Singleton
    fun provideSmartPauseCalculator() = SmartPauseCalculator()

    @Provides
    fun provideSpeedReadingEngine(smartPauseCalculator: SmartPauseCalculator): SpeedReadingEngine {
        return SpeedReadingEngine(smartPauseCalculator)
    }

    /**
     * App-lifetime scope for fire-and-forget persistence (e.g. saving reading progress).
     * ViewModel scopes are cancelled BEFORE onCleared() runs, so writes launched there
     * can be silently dropped; this scope survives ViewModel teardown.
     */
    @Provides
    @Singleton
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
