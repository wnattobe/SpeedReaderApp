package com.speedreader.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books")
    fun getAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT COUNT(*) FROM books")
    suspend fun getAllBooksCount(): Int

    @Query("SELECT * FROM books WHERE uriString = :uri LIMIT 1")
    suspend fun getBookByUri(uri: String): BookEntity?

    @Query("SELECT * FROM books WHERE uriString = :uri LIMIT 1")
    fun getBookFlowByUri(uri: String): Flow<BookEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity)

    @Query("""
        INSERT INTO books (uriString, title, format, lastReadPosition, totalWords, progressPercent, lastPdfPage, totalPdfPages)
        VALUES (:uriString, :title, :format, 0, :totalWords, 0, 0, 0)
        ON CONFLICT(uriString) DO UPDATE SET
            title = excluded.title,
            format = excluded.format,
            totalWords = CASE WHEN excluded.totalWords > 0 THEN excluded.totalWords ELSE books.totalWords END
    """)
    suspend fun upsertBookMetadata(uriString: String, title: String, format: String, totalWords: Int = 0)

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query("UPDATE books SET lastReadPosition = :position, progressPercent = :progress WHERE uriString = :uri")
    suspend fun updateProgress(uri: String, position: Int, progress: Int)

    @Query("UPDATE books SET lastPdfPage = :pdfPage, totalPdfPages = :totalPages, progressPercent = :progress WHERE uriString = :uri")
    suspend fun updatePdfProgress(uri: String, pdfPage: Int, totalPages: Int, progress: Int)

    @Query("DELETE FROM books WHERE uriString = :uri")
    suspend fun deleteBookByUri(uri: String)

    @Query("UPDATE books SET lastReadPosition = 0, lastPdfPage = 1, progressPercent = 0 WHERE uriString = :uri")
    suspend fun resetProgress(uri: String)

    // OCR Cache Operations
    @Query("SELECT * FROM ocr_cache WHERE bookUri = :uri AND pageNumber = :pageNumber AND sourceFingerprint = :fingerprint LIMIT 1")
    suspend fun getOcrCache(uri: String, pageNumber: Int, fingerprint: String): OcrCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOcrCache(cacheEntity: OcrCacheEntity)
}
