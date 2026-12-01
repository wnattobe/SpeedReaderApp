package com.speedreader.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.repository.SettingsRepository
import com.speedreader.app.domain.rsvp.RsvpAccentColors
import com.speedreader.app.data.repository.PdfViewMode
import com.speedreader.app.data.repository.EpubViewMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    // PDF ve OCR
    val isOcrFallbackEnabled: StateFlow<Boolean> = settingsRepository.enablePdfOcrFallbackFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
        
    val pdfViewMode: StateFlow<PdfViewMode> = settingsRepository.pdfViewModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PdfViewMode.AUTO)

    val epubViewMode: StateFlow<EpubViewMode> = settingsRepository.epubViewModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EpubViewMode.AUTO)

    // OKUMA Ayarları
    val rsvpWpm: StateFlow<Int> = settingsRepository.rsvpWpmFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 300)
        
    val rsvpSmartPauseLevel: StateFlow<String> = settingsRepository.rsvpSmartPauseLevelFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Normal")
        
    val rsvpLongWordDelay: StateFlow<Boolean> = settingsRepository.rsvpLongWordDelayFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
        
    val rsvpParagraphDelay: StateFlow<String> = settingsRepository.rsvpParagraphDelayFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Normal")
        
    val rsvpChunkMode: StateFlow<String> = settingsRepository.rsvpChunkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Tek Kelime")

    val rsvpFontSizeMode: StateFlow<String> = settingsRepository.rsvpFontSizeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Manuel")

    val rsvpAlignmentMode: StateFlow<String> = settingsRepository.rsvpAlignmentModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Öbek merkezi")

    val rsvpLetterColor: StateFlow<String> = settingsRepository.rsvpLetterColorFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RsvpAccentColors.DEFAULT)

        
    val fontSize: StateFlow<Float> = settingsRepository.fontSizeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 18f)

    // GÖRÜNÜM Ayarları
    val theme: StateFlow<String> = settingsRepository.themeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Açık")
        
    val fontFamily: StateFlow<String> = settingsRepository.fontFamilyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "System")
        
    val lineSpacing: StateFlow<Float> = settingsRepository.lineSpacingFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.5f)
        
    val bionicLevel: StateFlow<String> = settingsRepository.bionicLevelFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Hiçbiri")
        
    val readingHighlightColor: StateFlow<String> = settingsRepository.readingHighlightColorFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Otomatik")

    // SETTERS
    fun setOcrFallbackEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setEnablePdfOcrFallback(enabled) }
    }
    
    fun setPdfViewMode(mode: PdfViewMode) {
        viewModelScope.launch { settingsRepository.setPdfViewMode(mode) }
    }
    
    fun setEpubViewMode(mode: EpubViewMode) {
        viewModelScope.launch { settingsRepository.setEpubViewMode(mode) }
    }
    
    fun setRsvpWpm(wpm: Int) {
        viewModelScope.launch { settingsRepository.setRsvpWpm(wpm) }
    }
    
    fun setRsvpSmartPauseLevel(level: String) {
        viewModelScope.launch { settingsRepository.setRsvpSmartPauseLevel(level) }
    }
    
    fun setRsvpLongWordDelay(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setRsvpLongWordDelay(enabled) }
    }
    
    fun setRsvpParagraphDelay(level: String) {
        viewModelScope.launch { settingsRepository.setRsvpParagraphDelay(level) }
    }
    
    fun setRsvpChunkMode(mode: String) {
        viewModelScope.launch { settingsRepository.setRsvpChunkMode(mode) }
    }

    fun setRsvpFontSizeMode(mode: String) {
        viewModelScope.launch { settingsRepository.setRsvpFontSizeMode(mode) }
    }

    fun setRsvpAlignmentMode(mode: String) {
        viewModelScope.launch { settingsRepository.setRsvpAlignmentMode(mode) }
    }

    fun setRsvpLetterColor(color: String) {
        viewModelScope.launch { settingsRepository.setRsvpLetterColor(color) }
    }

    
    fun setFontSize(size: Float) {
        viewModelScope.launch { settingsRepository.setFontSize(size) }
    }
    
    fun setTheme(theme: String) {
        viewModelScope.launch { settingsRepository.setTheme(theme) }
    }
    
    fun setFontFamily(font: String) {
        viewModelScope.launch { settingsRepository.setFontFamily(font) }
    }
    
    fun setLineSpacing(spacing: Float) {
        viewModelScope.launch { settingsRepository.setLineSpacing(spacing) }
    }
    
    fun setBionicLevel(level: String) {
        viewModelScope.launch { settingsRepository.setBionicLevel(level) }
    }
    
    fun setReadingHighlightColor(color: String) {
        viewModelScope.launch { settingsRepository.setReadingHighlightColor(color) }
    }
}
