package com.speedreader.app.presentation.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.data.parser.DocumentAuthorExtractor
import com.speedreader.app.data.parser.isDocumentMissing
import com.speedreader.app.data.repository.SettingsRepository
import com.speedreader.app.domain.model.Book
import com.speedreader.app.domain.usecase.CoverExtractor
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal data class LibraryBookPreview(val coverPath: String?, val author: String?)

@HiltViewModel
class LibraryViewModel @Inject internal constructor(
    private val bookDao: BookDao,
    private val coverExtractor: CoverExtractor,
    private val authorExtractor: DocumentAuthorExtractor,
    val settingsRepository: SettingsRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private companion object {
        // Library and Recent Books have separate ViewModels but write to the same shelf.
        val libraryChanges = Mutex()
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _bookPreviews = MutableStateFlow<Map<String, LibraryBookPreview>>(emptyMap())
    internal val bookPreviews = _bookPreviews.asStateFlow()
    private val requestedPreviews = mutableMapOf<String, Any>()
    private val previewPermit = Semaphore(1)
    private val _isRefreshing = MutableStateFlow(false)
    internal val isRefreshing = _isRefreshing.asStateFlow()

    val books: StateFlow<List<Book>> = bookDao.getAllBooks().map { entities ->
        entities.map { entity ->
            Book(
                uriString = entity.uriString,
                title = entity.title,
                format = entity.format,
                lastReadPosition = entity.lastReadPosition,
                totalWords = entity.totalWords,
                progressPercent = entity.progressPercent,
                lastPdfPage = entity.lastPdfPage
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun resetProgress(book: Book) {
        viewModelScope.launch(Dispatchers.IO) {
            bookDao.resetProgress(book.uriString)
        }
    }
    
    internal fun loadPreview(book: Book) {
        val request = Any()
        if (requestedPreviews.putIfAbsent(book.uriString, request) != null) return
        viewModelScope.launch {
            val preview = previewPermit.withPermit {
                withContext(Dispatchers.IO) {
                    val uri = Uri.parse(book.uriString)
                    LibraryBookPreview(
                        coverPath = coverExtractor.extractAndSaveCover(context, uri, book.format),
                        author = authorExtractor.read(context, uri, book.format)
                    )
                }
            }
            if (requestedPreviews[book.uriString] === request) {
                _bookPreviews.update { it + (book.uriString to preview) }
            }
        }
    }

    internal fun refreshLibrary() {
        if (!_isRefreshing.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                for (entry in bookDao.getAllBooks().first()) {
                    val removed = withContext(Dispatchers.IO) {
                        libraryChanges.withLock {
                            if (!context.isDocumentMissing(Uri.parse(entry.uriString))) return@withLock false
                            bookDao.deleteBookByUri(entry.uriString)
                            true
                        }
                    }
                    if (removed) forgetPreview(entry.uriString)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("LibraryViewModel", "Kitaplık yenilenemedi", e)
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun addDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                // Persist the provider's grants (including write when available) for later reader sessions.
                val persistedFlags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                runCatching { context.contentResolver.takePersistableUriPermission(uri, persistedFlags) }
                    .recoverCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    .getOrThrow()

                val document = DocumentFile.fromSingleUri(context, uri)
                    ?: throw java.io.IOException("Seçilen belge çözümlenemedi")
                if (!document.isFile) throw java.io.IOException("Kitaplık için dosya seçilmelidir")
                val documentUri = document.uri

                val fileName = getFileName(context, documentUri) ?: "Unknown Document"
                val extension = if (fileName.endsWith(".epub", ignoreCase = true)) "EPUB" else "PDF"

                libraryChanges.withLock {
                    bookDao.upsertBookMetadata(documentUri.toString(), fileName, extension)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun addDirectory(context: Context, treeUri: Uri) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    val persistedFlags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    runCatching { context.contentResolver.takePersistableUriPermission(treeUri, persistedFlags) }
                        .recoverCatching { context.contentResolver.takePersistableUriPermission(treeUri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                        .getOrThrow()

                    val documentFile = DocumentFile.fromTreeUri(context, treeUri)
                    if (documentFile != null && documentFile.isDirectory) {
                        scanDirectoryForBooks(documentFile)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private suspend fun scanDirectoryForBooks(dir: DocumentFile) {
        dir.listFiles().forEach { file ->
            if (file.isDirectory) {
                scanDirectoryForBooks(file)
            } else if (file.isFile) {
                val name = file.name ?: ""
                val isPdf = name.endsWith(".pdf", ignoreCase = true)
                val isEpub = name.endsWith(".epub", ignoreCase = true)
                if (isPdf || isEpub) {
                    val format = if (isEpub) "EPUB" else "PDF"
                    val documentUri = file.uri
                    libraryChanges.withLock {
                        bookDao.upsertBookMetadata(documentUri.toString(), name, format)
                    }
                }
            }
        }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) {
                        result = cursor.getString(index)
                    }
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result
    }

    fun deleteBook(uriString: String) {
        viewModelScope.launch {
            try {
                libraryChanges.withLock { bookDao.deleteBookByUri(uriString) }
                forgetPreview(uriString)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun forgetPreview(uriString: String) {
        requestedPreviews.remove(uriString)
        _bookPreviews.update { it - uriString }
    }

    fun resetProgress(uriString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                bookDao.resetProgress(uriString)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

