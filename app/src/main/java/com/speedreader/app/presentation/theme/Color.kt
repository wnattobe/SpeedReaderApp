package com.speedreader.app.presentation.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.ColorScheme
import com.speedreader.app.domain.rsvp.RsvpAccentColors

// --- RSVP Accent (Kept for compatibility if needed, though themes might override) ---
val RSVPAccent = Color(0xFFE53935)

// ==========================================
// 1. LIGHT THEME (Açık)
// ==========================================
val LightBackground = Color(0xFFFCFAF8) // Çok açık sıcak beyaz
val LightSurface = Color(0xFFF9F7F5) // Hafif beyaz
val LightSurfaceContainerLow = Color(0xFFF3EFEA)
val LightSurfaceContainer = Color(0xFFEFEBE6)
val LightSurfaceContainerHigh = Color(0xFFE8E3DD)
val LightPrimary = Color(0xFFA63551)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFFFD9E1)
val LightOnPrimaryContainer = Color(0xFF3F0018)
val LightSecondary = Color(0xFF74565F)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFFFD9E2)
val LightOnSecondaryContainer = Color(0xFF2B151C)
val LightTertiary = Color(0xFF7C5635)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFFFDCC1)
val LightOnTertiaryContainer = Color(0xFF2E1500)
val LightOnBackground = Color(0xFF1D1B1E) // Çok koyu nötr
val LightOnSurface = Color(0xFF1D1B1E)
val LightOnSurfaceVariant = Color(0xFF4F4549)
val LightOutline = Color(0xFFD3C2C6) // Açık gri divider
val LightOutlineVariant = Color(0xFFE5D6DA)
val LightError = Color(0xFFBA1A1A)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)
val LightInverseSurface = Color(0xFF322F30)
val LightInverseOnSurface = Color(0xFFF5EFF0)

// ==========================================
// 2. DARK THEME (Koyu)
// ==========================================
val DarkBackground = Color(0xFF121212)
val DarkSurface = Color(0xFF1A1A1A)
val DarkSurfaceContainerLow = Color(0xFF1E1E1E)
val DarkSurfaceContainer = Color(0xFF232323)
val DarkSurfaceContainerHigh = Color(0xFF2E2E2E) // Ayrışan elementler için
val DarkPrimary = Color(0xFFFFB3C6) // Açık rose
val DarkOnPrimary = Color(0xFF5E112A)
val DarkPrimaryContainer = Color(0xFF7D2941)
val DarkOnPrimaryContainer = Color(0xFFFFD9E1)
val DarkSecondary = Color(0xFFE3BDC7)
val DarkOnSecondary = Color(0xFF442932)
val DarkSecondaryContainer = Color(0xFF5C3F48)
val DarkOnSecondaryContainer = Color(0xFFFFD9E2)
val DarkTertiary = Color(0xFFEFBD94)
val DarkOnTertiary = Color(0xFF48290C)
val DarkTertiaryContainer = Color(0xFF623F20)
val DarkOnTertiaryContainer = Color(0xFFFFDCC1)
val DarkOnBackground = Color(0xFFE6E1E3) // Yüksek kontrast ana metin
val DarkOnSurface = Color(0xFFE6E1E3)
val DarkOnSurfaceVariant = Color(0xFFCFC4C7) // Daha yumuşak ikincil metin
val DarkOutline = Color(0xFF9A8D91)
val DarkOutlineVariant = Color(0xFF4F4549)
val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)
val DarkInverseSurface = Color(0xFFE6E1E3)
val DarkInverseOnSurface = Color(0xFF322F30)

// ==========================================
// 3. SEPIA THEME (Sepya)
// ==========================================
val SepiaBackground = Color(0xFFF4ECD8) // Açık sıcak krem / kitap kağıdı
val SepiaSurface = Color(0xFFF9F3E5) // Bir ton daha açık
val SepiaSurfaceContainerLow = Color(0xFFEFE5CE)
val SepiaSurfaceContainer = Color(0xFFE8DDBF)
val SepiaSurfaceContainerHigh = Color(0xFFDCCEA9)
val SepiaPrimary = Color(0xFF914638)
val SepiaOnPrimary = Color(0xFFFFFFFF)
val SepiaPrimaryContainer = Color(0xFFFFDAD5)
val SepiaOnPrimaryContainer = Color(0xFF410001)
val SepiaSecondary = Color(0xFF77574F)
val SepiaOnSecondary = Color(0xFFFFFFFF)
val SepiaSecondaryContainer = Color(0xFFFFDAD4)
val SepiaOnSecondaryContainer = Color(0xFF2C150E)
val SepiaTertiary = Color(0xFF715B2E)
val SepiaOnTertiary = Color(0xFFFFFFFF)
val SepiaTertiaryContainer = Color(0xFFFDE0A6)
val SepiaOnTertiaryContainer = Color(0xFF251A00)
val SepiaOnBackground = Color(0xFF4A3C31) // Koyu kahve / yüksek kontrast
val SepiaOnSurface = Color(0xFF4A3C31)
val SepiaOnSurfaceVariant = Color(0xFF5D514A)
val SepiaOutline = Color(0xFFC0AFA8) // Yumuşak sıcak gri
val SepiaOutlineVariant = Color(0xFFE0CFC8)
val SepiaError = Color(0xFFBA1A1A)
val SepiaOnError = Color(0xFFFFFFFF)
val SepiaErrorContainer = Color(0xFFFFDAD6)
val SepiaOnErrorContainer = Color(0xFF410002)
val SepiaInverseSurface = Color(0xFF362F2C)
val SepiaInverseOnSurface = Color(0xFFFAEEEA)

// ==========================================
// 4. BOOK THEME (Kitap)
// ==========================================
val BookBackground = Color(0xFFEFE8D6) // Ilık fildişi
val BookSurface = Color(0xFFF5EFE0) // Çok açık krem
val BookSurfaceContainerLow = Color(0xFFE6DECA)
val BookSurfaceContainer = Color(0xFFDCD2BB)
val BookSurfaceContainerHigh = Color(0xFFD0C4A9)
val BookPrimary = Color(0xFF5D4037) // Koyu kahverengi
val BookOnPrimary = Color(0xFFFFFFFF)
val BookPrimaryContainer = Color(0xFFD7CCC8)
val BookOnPrimaryContainer = Color(0xFF3E2723)
val BookSecondary = Color(0xFF98685C) // Soluk bordo / terracotta
val BookOnSecondary = Color(0xFFFFFFFF)
val BookSecondaryContainer = Color(0xFFFFDAD5)
val BookOnSecondaryContainer = Color(0xFF410001)
val BookTertiary = Color(0xFF5C6B50)
val BookOnTertiary = Color(0xFFFFFFFF)
val BookTertiaryContainer = Color(0xFFE0F3CD)
val BookOnTertiaryContainer = Color(0xFF192510)
val BookOnBackground = Color(0xFF3E2723) // Koyu kahverengi text
val BookOnSurface = Color(0xFF3E2723)
val BookOnSurfaceVariant = Color(0xFF5D4037)
val BookOutline = Color(0xFFBCAAA4)
val BookOutlineVariant = Color(0xFFD7CCC8)
val BookError = Color(0xFFBA1A1A)
val BookOnError = Color(0xFFFFFFFF)
val BookErrorContainer = Color(0xFFFFDAD6)
val BookOnErrorContainer = Color(0xFF410002)
val BookInverseSurface = Color(0xFF382F2D)
val BookInverseOnSurface = Color(0xFFFDEEEA)

// ==========================================
// 5. NIGHT BLUE THEME (Gece Mavisi)
// ==========================================
val NightBlueBackground = Color(0xFF070D19) // Çok koyu lacivert
val NightBlueSurface = Color(0xFF10192A) // Koyu mavi-gri
val NightBlueSurfaceContainerLow = Color(0xFF152236)
val NightBlueSurfaceContainer = Color(0xFF1C2C45)
val NightBlueSurfaceContainerHigh = Color(0xFF263955)
val NightBluePrimary = Color(0xFF70C5DE) // Açık mavi / cyan
val NightBlueOnPrimary = Color(0xFF003544)
val NightBluePrimaryContainer = Color(0xFF004D61)
val NightBlueOnPrimaryContainer = Color(0xFFB5EAFF)
val NightBlueSecondary = Color(0xFF90B5C6) // Soluk mavi
val NightBlueOnSecondary = Color(0xFF04202D)
val NightBlueSecondaryContainer = Color(0xFF213643)
val NightBlueOnSecondaryContainer = Color(0xFFCBE6F7)
val NightBlueTertiary = Color(0xFFB1C6FA)
val NightBlueOnTertiary = Color(0xFF19305D)
val NightBlueTertiaryContainer = Color(0xFF314775)
val NightBlueOnTertiaryContainer = Color(0xFFD8E2FF)
val NightBlueOnBackground = Color(0xFFDEE3EC) // Çok açık gri
val NightBlueOnSurface = Color(0xFFDEE3EC)
val NightBlueOnSurfaceVariant = Color(0xFFBAC7D5)
val NightBlueOutline = Color(0xFF728292)
val NightBlueOutlineVariant = Color(0xFF414E5D)
val NightBlueError = Color(0xFFFFB4AB)
val NightBlueOnError = Color(0xFF690005)
val NightBlueErrorContainer = Color(0xFF93000A)
val NightBlueOnErrorContainer = Color(0xFFFFDAD6)
val NightBlueInverseSurface = Color(0xFFDFE2E9)
val NightBlueInverseOnSurface = Color(0xFF2C3138)

// ==========================================
// 6. OLED THEME (OLED)
// ==========================================
val OledBackground = Color(0xFF000000) // Gerçek siyah
val OledSurface = Color(0xFF0A0A0A) // Çok koyu gri
val OledSurfaceContainerLow = Color(0xFF121212)
val OledSurfaceContainer = Color(0xFF1C1C1C) // Ayrışan koyu ton
val OledSurfaceContainerHigh = Color(0xFF242424)
val OledPrimary = Color(0xFFFFB3C6) // Rose / pembe
val OledOnPrimary = Color(0xFF5E112A)
val OledPrimaryContainer = Color(0xFF7D2941)
val OledOnPrimaryContainer = Color(0xFFFFD9E1)
val OledSecondary = Color(0xFFE3BDC7)
val OledOnSecondary = Color(0xFF442932)
val OledSecondaryContainer = Color(0xFF5C3F48)
val OledOnSecondaryContainer = Color(0xFFFFD9E2)
val OledTertiary = Color(0xFFEFBD94)
val OledOnTertiary = Color(0xFF48290C)
val OledTertiaryContainer = Color(0xFF623F20)
val OledOnTertiaryContainer = Color(0xFFFFDCC1)
val OledOnBackground = Color(0xFFEDEDED) // Yüksek kontrast
val OledOnSurface = Color(0xFFEDEDED)
val OledOnSurfaceVariant = Color(0xFFB3B3B3)
val OledOutline = Color(0xFF666666)
val OledOutlineVariant = Color(0xFF333333)
val OledError = Color(0xFFFFB4AB)
val OledOnError = Color(0xFF690005)
val OledErrorContainer = Color(0xFF93000A)
val OledOnErrorContainer = Color(0xFFFFDAD6)
val OledInverseSurface = Color(0xFFE6E1E3)
val OledInverseOnSurface = Color(0xFF322F30)

// ==========================================
// 7. FOREST THEME (Forest)
// ==========================================
val ForestBackground = Color(0xFF0B1410) // Çok koyu yeşil
val ForestSurface = Color(0xFF121D17) // Koyu orman yeşili
val ForestSurfaceContainerLow = Color(0xFF17261D)
val ForestSurfaceContainer = Color(0xFF1F3227)
val ForestSurfaceContainerHigh = Color(0xFF284032)
val ForestPrimary = Color(0xFF8FD8A8) // Yumuşak yeşil
val ForestOnPrimary = Color(0xFF003920)
val ForestPrimaryContainer = Color(0xFF075330)
val ForestOnPrimaryContainer = Color(0xFFAAF5C3)
val ForestSecondary = Color(0xFFD6C8AF) // Sıcak bej
val ForestOnSecondary = Color(0xFF38301C)
val ForestSecondaryContainer = Color(0xFF504631)
val ForestOnSecondaryContainer = Color(0xFFF3E4CA)
val ForestTertiary = Color(0xFFA5D0CF)
val ForestOnTertiary = Color(0xFF003737)
val ForestTertiaryContainer = Color(0xFF1E4E4D)
val ForestOnTertiaryContainer = Color(0xFFC1ECEB)
val ForestOnBackground = Color(0xFFE1E4DF) // Açık krem text
val ForestOnSurface = Color(0xFFE1E4DF)
val ForestOnSurfaceVariant = Color(0xFFBEC9C0)
val ForestOutline = Color(0xFF89938B)
val ForestOutlineVariant = Color(0xFF3F4942)
val ForestError = Color(0xFFFFB4AB)
val ForestOnError = Color(0xFF690005)
val ForestErrorContainer = Color(0xFF93000A)
val ForestOnErrorContainer = Color(0xFFFFDAD6)
val ForestInverseSurface = Color(0xFFE1E4DF)
val ForestInverseOnSurface = Color(0xFF2E312F)

// ==========================================
// 8. WARM CREAM THEME (Sıcak Krem)
// ==========================================
val WarmCreamBackground = Color(0xFFFAFAEF) // Cream / ivory
val WarmCreamSurface = Color(0xFFF2F0E1) // Açık beige
val WarmCreamSurfaceContainerLow = Color(0xFFEBE9D6)
val WarmCreamSurfaceContainer = Color(0xFFE3E0C9)
val WarmCreamSurfaceContainerHigh = Color(0xFFDAD6BA)
val WarmCreamPrimary = Color(0xFF973F33)
val WarmCreamOnPrimary = Color(0xFFFFFFFF)
val WarmCreamPrimaryContainer = Color(0xFFFFDAD4)
val WarmCreamOnPrimaryContainer = Color(0xFF3F0400)
val WarmCreamSecondary = Color(0xFF755A46)
val WarmCreamOnSecondary = Color(0xFFFFFFFF)
val WarmCreamSecondaryContainer = Color(0xFFFFDCC1)
val WarmCreamOnSecondaryContainer = Color(0xFF2B1709)
val WarmCreamTertiary = Color(0xFF646032)
val WarmCreamOnTertiary = Color(0xFFFFFFFF)
val WarmCreamTertiaryContainer = Color(0xFFEBE4A9)
val WarmCreamOnTertiaryContainer = Color(0xFF1F1C00)
val WarmCreamOnBackground = Color(0xFF1D1B13) // Koyu nötr
val WarmCreamOnSurface = Color(0xFF1D1B13)
val WarmCreamOnSurfaceVariant = Color(0xFF4C473A)
val WarmCreamOutline = Color(0xFF7E7767)
val WarmCreamOutlineVariant = Color(0xFFCFC6B4)
val WarmCreamError = Color(0xFFBA1A1A)
val WarmCreamOnError = Color(0xFFFFFFFF)
val WarmCreamErrorContainer = Color(0xFFFFDAD6)
val WarmCreamOnErrorContainer = Color(0xFF410002)
val WarmCreamInverseSurface = Color(0xFF333027)
val WarmCreamInverseOnSurface = Color(0xFFF6F0E4)

internal fun rsvpFocusColor(name: String, colors: ColorScheme): Color {
    val accent = RsvpAccentColors.resolve(name)
    val canvas = colors.background
    val stage = colors.surface
    val ink = if (stage.luminance() >= 0.18f) Color.Black else Color.White
    fun hasContrast(color: Color) = color.contrastAgainst(stage) >= 7f && color.contrastAgainst(canvas) >= 7f

    if (hasContrast(accent)) return accent
    // Find the closest readable tone of the chosen hue against both sides of the stage frame.
    var lower = 0f
    var upper = 1f
    repeat(12) {
        val fraction = (lower + upper) / 2f
        if (hasContrast(lerp(accent, ink, fraction))) upper = fraction else lower = fraction
    }
    return lerp(accent, ink, upper)
}

internal fun Color.contrastAgainst(background: Color): Float {
    val foregroundLuminance = luminance()
    val backgroundLuminance = background.luminance()
    return (maxOf(foregroundLuminance, backgroundLuminance) + 0.05f) /
        (minOf(foregroundLuminance, backgroundLuminance) + 0.05f)
}
