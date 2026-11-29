package com.speedreader.app.presentation.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.data.parser.EpubParser
import com.speedreader.app.domain.training.ExerciseSourceLocation
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.Context
import android.net.Uri
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.random.Random

internal fun readableEpubSectionAt(sectionIndices: List<Int>, ordinal: Int): Int? =
    sectionIndices.getOrNull(ordinal)

data class ExerciseSetupState(
    val isBookLoaded: Boolean = false,
    val bookFormat: String = "",
    val totalPdfPages: Int = 0,
    val selectedLocationType: String = "NONE",
    val selectedLocationIndex: Int = -1,
    val locationDisplayText: String? = null,
    val epubSectionIndices: List<Int> = emptyList(),
    val sourceError: String? = null
)

@HiltViewModel
class ExerciseSetupViewModel @Inject constructor(
    private val bookDao: BookDao,
    private val epubParser: EpubParser,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _state = MutableStateFlow(ExerciseSetupState())
    val state: StateFlow<ExerciseSetupState> = _state

    // Random generator can be overridden for tests
    var randomGenerator: Random = Random.Default

    fun loadBookInfo(uriString: String) {
        viewModelScope.launch {
            val bookEntity = bookDao.getBookByUri(uriString)
            if (bookEntity != null) {
                _state.value = _state.value.copy(
                    isBookLoaded = true,
                    bookFormat = bookEntity.format,
                    totalPdfPages = bookEntity.totalPdfPages,
                    selectedLocationType = "NONE",
                    selectedLocationIndex = -1,
                    locationDisplayText = null,
                    epubSectionIndices = emptyList(),
                    sourceError = null
                )
                if (bookEntity.format.equals("EPUB", ignoreCase = true)) {
                    var parseError: String? = null
                    val sectionIndices = try {
                        withContext(Dispatchers.IO) {
                            epubParser.parse(context, Uri.parse(uriString)).sections.map { it.sectionIndex }
                        }
                    } catch (error: Exception) {
                        parseError = error.message?.takeIf(String::isNotBlank)
                        emptyList()
                    }
                    _state.value = _state.value.copy(
                        totalPdfPages = sectionIndices.size,
                        epubSectionIndices = sectionIndices,
                        sourceError = when {
                            sectionIndices.isNotEmpty() -> null
                            parseError != null -> "EPUB içeriği okunamadı: $parseError"
                            else -> "Bu EPUB'da egzersiz için okunabilir bölüm bulunamadı. Başka bir kitap seçin."
                        }
                    )
                }
            }
        }
    }

    fun generateRandomLocation() {
        val currentState = _state.value
        if (!currentState.isBookLoaded) return

        val format = currentState.bookFormat
        if (format.equals("EPUB", ignoreCase = true)) {
            val sectionIndices = currentState.epubSectionIndices
            if (sectionIndices.isEmpty()) return
            val selectedOrdinal = randomGenerator.nextInt(sectionIndices.size)
            val randomSection = readableEpubSectionAt(sectionIndices, selectedOrdinal) ?: return

            _state.value = currentState.copy(
                selectedLocationType = "EPUB",
                selectedLocationIndex = randomSection,
                locationDisplayText = "Bölüm ${selectedOrdinal + 1} / ${sectionIndices.size}"
            )
        } else {
            // For PDF
            val totalPages = currentState.totalPdfPages
            if (totalPages > 0) {
                // Ensure we don't pick the exact same page twice in a row if possible
                var randomPage = randomGenerator.nextInt(1, totalPages + 1)
                if (randomPage == currentState.selectedLocationIndex && totalPages > 1) {
                    randomPage = (randomPage % totalPages) + 1
                }
                
                _state.value = currentState.copy(
                    selectedLocationType = "PDF",
                    selectedLocationIndex = randomPage,
                    locationDisplayText = "Sayfa $randomPage / $totalPages"
                )
            } else {
                _state.value = currentState.copy(
                    selectedLocationType = "NONE",
                    selectedLocationIndex = -1,
                    locationDisplayText = null
                )
            }
        }
    }
}
