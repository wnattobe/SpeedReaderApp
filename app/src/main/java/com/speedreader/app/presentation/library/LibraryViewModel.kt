package com.speedreader.app.presentation.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.domain.model.Book
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.speedreader.app.data.repository.SettingsRepository
import com.speedreader.app.domain.usecase.CoverExtractor
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val bookDao: BookDao,
    private val coverExtractor: CoverExtractor,
    val settingsRepository: SettingsRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _coverUpdateTrigger = MutableStateFlow(0)
    private val extractionAttempts = mutableSetOf<String>()

    val books: StateFlow<List<Book>> = combine(
        bookDao.getAllBooks(),
        _searchQuery,
        _coverUpdateTrigger
    ) { entities, query, _ ->
        entities.filter { 
            query.isEmpty() || it.title.contains(query, ignoreCase = true)
        }.map { entity ->
            Book(
                uriString = entity.uriString,
                title = entity.title,
                format = entity.format,
                progressPercent = entity.progressPercent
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
    
    fun getCoverPath(book: Book): String {
        val path = coverExtractor.getCoverPath(context, book.uriString)
        val file = java.io.File(path)
        if ((!file.exists() || file.length() == 0L) && !extractionAttempts.contains(book.uriString)) {
            extractionAttempts.add(book.uriString)
            viewModelScope.launch(Dispatchers.IO) {
                val extracted = coverExtractor.extractAndSaveCover(context, Uri.parse(book.uriString), book.format)
                if (extracted != null) {
                    _coverUpdateTrigger.value += 1
                }
            }
        }
        return path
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

                bookDao.upsertBookMetadata(documentUri.toString(), fileName, extension)
                
                // Extract cover in background
                launch(Dispatchers.IO) {
                    coverExtractor.extractAndSaveCover(context, documentUri, extension)
                }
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
                    bookDao.upsertBookMetadata(documentUri.toString(), name, format)
                    
                    // Extract cover in background
                    viewModelScope.launch(Dispatchers.IO) {
                        coverExtractor.extractAndSaveCover(context, documentUri, format)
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
        viewModelScope.launch(Dispatchers.IO) {
            try {
                bookDao.deleteBookByUri(uriString)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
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

