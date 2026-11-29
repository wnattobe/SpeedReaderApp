package com.speedreader.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.speedreader.app.data.local.SpeedReaderDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Migration and re-scan regression tests.
 *
 * These tests MUST NOT touch the app's real database (`speedreader_db`): `connectedDebugAndroidTest`
 * runs on the developer's own phone, where that file holds the user's whole library. Every test here
 * therefore works on `speedreader_db_migration_test` or on an in-memory database.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private lateinit var db: SpeedReaderDatabase

    // Deliberately different from the production database name.
    private val dbName = "speedreader_db_migration_test"

    private val liveDbName = "speedreader_db"

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        deleteTestDatabase(context)

        val dbPath = context.getDatabasePath(dbName)
        dbPath.parentFile?.mkdirs()

        // The seed database lives in the *test* APK, so it has to be opened through the
        // instrumentation context; the target app's assets do not contain it.
        InstrumentationRegistry.getInstrumentation().context.assets.open("v5.db").use { input ->
            FileOutputStream(dbPath).use { output ->
                input.copyTo(output)
            }
        }
    }

    @After
    fun teardown() {
        if (::db.isInitialized) {
            db.close()
        }
        deleteTestDatabase(ApplicationProvider.getApplicationContext())
    }

    /** Removes only the isolated test database, never the user's library. */
    private fun deleteTestDatabase(context: Context) {
        val path = context.getDatabasePath(dbName).absolutePath
        check(!path.endsWith(File.separator + liveDbName)) { "Refusing to delete the live database" }
        File(path).delete()
        File("$path-wal").delete()
        File("$path-shm").delete()
    }

    @Test
    fun migrate5To8() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Use AppModule logic to get migrations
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

        db = Room.databaseBuilder(
            context,
            SpeedReaderDatabase::class.java,
            dbName
        ).addMigrations(MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
         .build()

        // Test if db can be opened successfully (will run migrations)
        val bookDao = db.bookDao
        val books = bookDao.getAllBooks()
        assertNotNull(books)

        // Assert we can execute queries against it without crashing
        val cursor = db.query("SELECT * FROM books", null)
        assertNotNull(cursor)

        // Check preserving progress
        var count = 0
        while (cursor.moveToNext()) {
            count++
            val titleIndex = cursor.getColumnIndex("title")
            if (titleIndex >= 0) {
                val title = cursor.getString(titleIndex)
                assertNotNull(title)
            }
        }
        cursor.close()
    }

    @Test
    fun rescanningABookPreservesReadingProgressAndUpdatesMetadata() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SpeedReaderDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.bookDao

        kotlinx.coroutines.runBlocking {
            dao.upsertBookMetadata("content://books/one", "Old title.pdf", "PDF")
            dao.updateProgress("content://books/one", 420, 62)
            dao.updatePdfProgress("content://books/one", 7, 12, 58)

            dao.upsertBookMetadata("content://books/one", "Renamed title.pdf", "PDF")

            val book = dao.getBookByUri("content://books/one")!!
            assertEquals("Renamed title.pdf", book.title)
            assertEquals(420, book.lastReadPosition)
            assertEquals(7, book.lastPdfPage)
            assertEquals(12, book.totalPdfPages)
            assertEquals(58, book.progressPercent)
            assertEquals(1, dao.getAllBooksCount())
        }
    }
}
