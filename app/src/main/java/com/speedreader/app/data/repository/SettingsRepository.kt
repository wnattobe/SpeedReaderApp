package com.speedreader.app.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.speedreader.app.domain.rsvp.RsvpAccentColors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class PdfViewMode(val displayName: String) {
    AUTO("Otomatik"),
    TEXT("Metin"),
    ORIGINAL_PAGE("Orijinal Sayfa");

    companion object {
        fun fromDisplayName(name: String): PdfViewMode {
            return entries.find { it.displayName == name } ?: AUTO
        }
    }
}

enum class EpubViewMode(val displayName: String) {
    AUTO("Otomatik"),
    TEXT("Metin"),
    ORIGINAL_PAGE("Orijinal Görünüm");

    companion object {
        fun fromDisplayName(name: String): EpubViewMode {
            return entries.find { it.displayName == name } ?: AUTO
        }
    }
}

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "reader_settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.dataStore

    companion object {
        val FONT_SIZE = floatPreferencesKey("font_size")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val PARAGRAPH_SPACING = stringPreferencesKey("paragraph_spacing")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val THEME = stringPreferencesKey("theme")
        val TEXT_ALIGN = stringPreferencesKey("text_align")
        val MARGIN_SIZE = stringPreferencesKey("margin_size")
        val LIBRARY_LAYOUT = stringPreferencesKey("library_layout")

        // RSVP Settings
        val RSVP_WPM = intPreferencesKey("rsvp_wpm")
        val RSVP_SMART_PAUSE_LEVEL = stringPreferencesKey("rsvp_smart_pause_level")
        val RSVP_LONG_WORD_DELAY = booleanPreferencesKey("rsvp_long_word_delay")
        val RSVP_PARAGRAPH_DELAY = stringPreferencesKey("rsvp_paragraph_delay")
        val RSVP_CHUNK_MODE = stringPreferencesKey("rsvp_chunk_mode")
        val RSVP_SKIP_AMOUNT = intPreferencesKey("rsvp_skip_amount")
        val RSVP_FONT_SIZE = floatPreferencesKey("rsvp_font_size")
        val RSVP_FONT_SIZE_MODE = stringPreferencesKey("rsvp_font_size_mode")
        val RSVP_ALIGNMENT_MODE = stringPreferencesKey("rsvp_alignment_mode")
        val RSVP_LETTER_COLOR = stringPreferencesKey("rsvp_letter_color")

        // Bionic Reading Settings
        val BIONIC_LEVEL = stringPreferencesKey("bionic_level")
        // OCR & PDF & EPUB Settings
        val ENABLE_PDF_OCR_FALLBACK = booleanPreferencesKey("enable_pdf_ocr_fallback")
        val PDF_VIEW_MODE = stringPreferencesKey("pdf_view_mode")
        val EPUB_VIEW_MODE = stringPreferencesKey("epub_view_mode")
        
        // Highlight Color Settings
        val READING_HIGHLIGHT_COLOR = stringPreferencesKey("reading_highlight_color")
        val EYE_GUIDE_MOTION_MODE = stringPreferencesKey("eye_guide_motion_mode")

        // Animated Reading Guide Settings
        val READING_GUIDE_COLOR = stringPreferencesKey("reading_guide_color")
        val READING_GUIDE_THICKNESS = floatPreferencesKey("reading_guide_thickness")
        val READING_GUIDE_GLOW = floatPreferencesKey("reading_guide_glow")
    }

    val enablePdfOcrFallbackFlow: Flow<Boolean> = dataStore.data.map { it[ENABLE_PDF_OCR_FALLBACK] ?: false }
    val pdfViewModeFlow: Flow<PdfViewMode> = dataStore.data.map { 
        val modeStr = it[PDF_VIEW_MODE] ?: "Otomatik"
        PdfViewMode.fromDisplayName(modeStr)
    }
    val epubViewModeFlow: Flow<EpubViewMode> = dataStore.data.map { 
        val modeStr = it[EPUB_VIEW_MODE] ?: "Otomatik"
        EpubViewMode.fromDisplayName(modeStr)
    }
    val readingHighlightColorFlow: Flow<String> = dataStore.data.map { it[READING_HIGHLIGHT_COLOR] ?: "Otomatik" }
    val eyeGuideMotionModeFlow: Flow<String> = dataStore.data.map { it[EYE_GUIDE_MOTION_MODE] ?: "Akıcı" }
    val readingGuideColorFlow: Flow<String> = dataStore.data.map { it[READING_GUIDE_COLOR] ?: "Amber" }
    val readingGuideThicknessFlow: Flow<Float> = dataStore.data.map { it[READING_GUIDE_THICKNESS] ?: 3f }
    val readingGuideGlowFlow: Flow<Float> = dataStore.data.map { it[READING_GUIDE_GLOW] ?: 0.6f }
    
    val fontSizeFlow: Flow<Float> = dataStore.data.map { it[FONT_SIZE] ?: 18f }
    val lineSpacingFlow: Flow<Float> = dataStore.data.map { it[LINE_SPACING] ?: 1.5f }
    val paragraphSpacingFlow: Flow<String> = dataStore.data.map { it[PARAGRAPH_SPACING] ?: "Normal" }
    val fontFamilyFlow: Flow<String> = dataStore.data.map { it[FONT_FAMILY] ?: "System" }
    val themeFlow: Flow<String> = dataStore.data.map { it[THEME] ?: "Açık" }
    val textAlignFlow: Flow<String> = dataStore.data.map { it[TEXT_ALIGN] ?: "Sola Yaslı" }
    val marginSizeFlow: Flow<String> = dataStore.data.map { it[MARGIN_SIZE] ?: "Normal" }
    val libraryLayoutFlow: Flow<String> = dataStore.data.map { it[LIBRARY_LAYOUT] ?: "Grid" }

    // RSVP flows
    val rsvpWpmFlow: Flow<Int> = dataStore.data.map { it[RSVP_WPM] ?: 300 }
    val rsvpSmartPauseLevelFlow: Flow<String> = dataStore.data.map { it[RSVP_SMART_PAUSE_LEVEL] ?: "Normal" }
    val rsvpLongWordDelayFlow: Flow<Boolean> = dataStore.data.map { it[RSVP_LONG_WORD_DELAY] ?: true }
    val rsvpParagraphDelayFlow: Flow<String> = dataStore.data.map { it[RSVP_PARAGRAPH_DELAY] ?: "Normal" }
    val rsvpChunkModeFlow: Flow<String> = dataStore.data.map { it[RSVP_CHUNK_MODE] ?: "Tek Kelime" }
    val rsvpSkipAmountFlow: Flow<Int> = dataStore.data.map { it[RSVP_SKIP_AMOUNT] ?: 10 }
    val rsvpFontSizeFlow: Flow<Float> = dataStore.data.map { it[RSVP_FONT_SIZE] ?: 44f }
    val rsvpFontSizeModeFlow: Flow<String> = dataStore.data.map { it[RSVP_FONT_SIZE_MODE] ?: "Manuel" }
    val rsvpAlignmentModeFlow: Flow<String> = dataStore.data.map { it[RSVP_ALIGNMENT_MODE] ?: "Öbek merkezi" }
    val rsvpLetterColorFlow: Flow<String> = dataStore.data.map {
        RsvpAccentColors.normalize(it[RSVP_LETTER_COLOR] ?: RsvpAccentColors.DEFAULT)
    }

    // Bionic Reading
    val bionicLevelFlow: Flow<String> = dataStore.data.map { it[BIONIC_LEVEL] ?: "Hiçbiri" }

    suspend fun setFontSize(size: Float) = dataStore.edit { it[FONT_SIZE] = size }
    suspend fun setLineSpacing(spacing: Float) = dataStore.edit { it[LINE_SPACING] = spacing }
    suspend fun setParagraphSpacing(spacing: String) = dataStore.edit { it[PARAGRAPH_SPACING] = spacing }
    suspend fun setFontFamily(font: String) = dataStore.edit { it[FONT_FAMILY] = font }
    suspend fun setTheme(theme: String) = dataStore.edit { it[THEME] = theme }
    suspend fun setTextAlign(align: String) = dataStore.edit { it[TEXT_ALIGN] = align }
    suspend fun setMarginSize(margin: String) = dataStore.edit { it[MARGIN_SIZE] = margin }
    suspend fun setLibraryLayout(layout: String) = dataStore.edit { it[LIBRARY_LAYOUT] = layout }

    // RSVP setters
    suspend fun setRsvpWpm(wpm: Int) = dataStore.edit { it[RSVP_WPM] = wpm }
    suspend fun adjustRsvpWpm(delta: Int) = dataStore.edit {
        it[RSVP_WPM] = ((it[RSVP_WPM] ?: 300) + delta).coerceIn(50, 1000)
    }
    suspend fun setRsvpSmartPauseLevel(level: String) = dataStore.edit { it[RSVP_SMART_PAUSE_LEVEL] = level }
    suspend fun setRsvpLongWordDelay(enabled: Boolean) = dataStore.edit { it[RSVP_LONG_WORD_DELAY] = enabled }
    suspend fun setRsvpParagraphDelay(level: String) = dataStore.edit { it[RSVP_PARAGRAPH_DELAY] = level }
    suspend fun setRsvpChunkMode(mode: String) = dataStore.edit { it[RSVP_CHUNK_MODE] = mode }
    suspend fun setRsvpSkipAmount(amount: Int) = dataStore.edit { it[RSVP_SKIP_AMOUNT] = amount }
    suspend fun setRsvpFontSize(size: Float) = dataStore.edit { it[RSVP_FONT_SIZE] = size }
    suspend fun setRsvpFontSizeMode(mode: String) = dataStore.edit {
        it[RSVP_FONT_SIZE_MODE] = if (mode == "Otomatik Sığdır") "Otomatik Sığdır" else "Manuel"
    }
    suspend fun setRsvpAlignmentMode(mode: String) = dataStore.edit {
        it[RSVP_ALIGNMENT_MODE] = mode.takeIf { value -> value in setOf("Öbek merkezi", "Odak harfi") } ?: "Öbek merkezi"
    }
    suspend fun setRsvpLetterColor(color: String) = dataStore.edit {
        it[RSVP_LETTER_COLOR] = RsvpAccentColors.normalize(color)
    }

    // Bionic setter
    suspend fun setBionicLevel(level: String) = dataStore.edit { it[BIONIC_LEVEL] = level }

    // OCR & PDF & EPUB setter
    suspend fun setEnablePdfOcrFallback(enabled: Boolean) = dataStore.edit { it[ENABLE_PDF_OCR_FALLBACK] = enabled }
    suspend fun setPdfViewMode(mode: PdfViewMode) = dataStore.edit { it[PDF_VIEW_MODE] = mode.displayName }
    suspend fun setEpubViewMode(mode: EpubViewMode) = dataStore.edit { it[EPUB_VIEW_MODE] = mode.displayName }
    
    // Highlight setter
    suspend fun setReadingHighlightColor(color: String) = dataStore.edit { it[READING_HIGHLIGHT_COLOR] = color }
    suspend fun setEyeGuideMotionMode(mode: String) = dataStore.edit {
        it[EYE_GUIDE_MOTION_MODE] = mode.takeIf { value -> value in setOf("Akıcı", "Zıplamalı", "Kelime Adımlı") } ?: "Akıcı"
    }

    suspend fun setReadingGuideColor(color: String) = dataStore.edit {
        it[READING_GUIDE_COLOR] = color
    }
    suspend fun setReadingGuideThickness(thicknessDp: Float) = dataStore.edit {
        it[READING_GUIDE_THICKNESS] = thicknessDp.coerceIn(1f, 8f)
    }
    suspend fun setReadingGuideGlow(glow: Float) = dataStore.edit {
        it[READING_GUIDE_GLOW] = glow.coerceIn(0f, 1f)
    }
}
