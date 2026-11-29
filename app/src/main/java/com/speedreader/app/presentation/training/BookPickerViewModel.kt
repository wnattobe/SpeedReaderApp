package com.speedreader.app.presentation.training

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.domain.model.Book
import com.speedreader.app.domain.usecase.CoverExtractor
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BookPickerViewModel @Inject constructor(
    private val bookDao: BookDao,
    private val coverExtractor: CoverExtractor,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val extractionAttempts = mutableSetOf<String>()

    val books: StateFlow<List<Book>> = bookDao.getAllBooks()
        .map { entities ->
            entities.map { entity ->
                Book(
                    uriString = entity.uriString,
                    title = entity.title,
                    format = entity.format,
                    progressPercent = entity.progressPercent
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun getCoverPath(book: Book): String {
        val path = coverExtractor.getCoverPath(context, book.uriString)
        val file = java.io.File(path)
        if ((!file.exists() || file.length() == 0L) && !extractionAttempts.contains(book.uriString)) {
            extractionAttempts.add(book.uriString)
            viewModelScope.launch(Dispatchers.IO) {
                coverExtractor.extractAndSaveCover(context, Uri.parse(book.uriString), book.format)
            }
        }
        return path
    }
}
