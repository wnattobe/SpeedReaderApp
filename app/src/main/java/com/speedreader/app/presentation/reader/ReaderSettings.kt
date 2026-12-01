package com.speedreader.app.presentation.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.speedreader.app.presentation.settings.SettingsDropdownRow
import com.speedreader.app.presentation.theme.AppSpacing
import com.speedreader.app.presentation.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderSettingsSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    // Material 3's sheet window can extend past the insets consumed by the host decor.
    val hostInsets = ViewCompat.getRootWindowInsets(LocalView.current)
        ?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
    val sheetInsets = if (hostInsets == null) BottomSheetDefaults.windowInsets else {
        WindowInsets(hostInsets.left, hostInsets.top, hostInsets.right, hostInsets.bottom)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        windowInsets = sheetInsets
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = AppSpacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            ReaderIconButton(Icons.Filled.Close, "Kapat", onDismiss)
        }
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = AppSpacing.lg, end = AppSpacing.lg, top = AppSpacing.sm, bottom = AppSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xl),
            content = content
        )
    }
}

private val readerModes = listOf(
    Triple("RSVP", "Kelime Grubu (RSVP)", "Kelimeleri tek bir noktada art arda gösterir."),
    Triple("Line", "Satır Bazlı Okuma", "Sayfa üzerinde satır satır ilerleyerek okumayı yönlendirir."),
    Triple("EyeGuide", "Göz Rehberi (Odak Noktası)", "Gözünüzün takip etmesi için hareketli bir rehber sunar."),
    Triple("Guide", "Hareketli Okuma Rehberi", "Okunan satırın altında soldan sağa ilerleyen, hafif parlayan bir çizgi.")
)

@Composable
internal fun ReaderModeSheet(onDismiss: () -> Unit, onModeSelected: (String) -> Unit) {
    ReaderSettingsSheet("Okuma modu seçimi", onDismiss) {
        Column {
            readerModes.forEach { (mode, title, description) ->
                ListItem(
                    headlineContent = { Text(title) },
                    supportingContent = { Text(description) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.clickable(role = Role.Button) { onModeSelected(mode) }
                )
            }
        }
    }
}

@Composable
internal fun ReaderSettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderChoices(
    label: String,
    selection: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    swatch: ((String) -> Color)? = null,
    optionLabel: (String) -> String = { it }
) {
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            options.forEach { option ->
                val selected = option == selection
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(option) },
                    label = { Text(optionLabel(option)) },
                    leadingIcon = swatch?.let { color ->
                        {
                            Canvas(Modifier.size(AppSpacing.md)) {
                                drawCircle(color(option))
                            }
                        }
                    },
                    modifier = Modifier.sizeIn(minWidth = AppSpacing.touchTarget, minHeight = AppSpacing.touchTarget),
                    shape = MaterialTheme.shapes.medium,
                    colors = FilterChipDefaults.filterChipColors(
                        labelColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline,
                        selectedBorderColor = Color.Transparent
                    )
                )
            }
        }
    }
}

@Composable
internal fun ReaderAppearanceOptions(
    fontFamily: String,
    theme: String,
    onFontChange: (String) -> Unit,
    onThemeChange: (String) -> Unit
) {
    ReaderChoices("Yazı tipi", fontFamily, listOf("System", "Serif", "Sans-Serif"), onFontChange) {
        if (it == "System") "Sistem" else it
    }
    SettingsDropdownRow(
        title = "Tema",
        subtitle = null,
        selectedValue = theme,
        options = AppTheme.entries.map { it.displayName },
        onValueChange = onThemeChange,
        contentPadding = PaddingValues(0.dp)
    )
}

@Composable
internal fun ReaderSettingSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    formatValue: (Float) -> String,
    onCommit: (Float) -> Unit,
    steps: Int = 0
) {
    var draft by remember(value) { mutableFloatStateOf(value) }
    Column {
        Text("$label · ${formatValue(draft)}", style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = draft,
            valueRange = valueRange,
            steps = steps,
            onValueChange = { draft = it },
            onValueChangeFinished = { onCommit(draft) },
            modifier = Modifier.fillMaxWidth().heightIn(min = AppSpacing.touchTarget)
                .semantics { contentDescription = label }
        )
    }
}

@Composable
internal fun ReaderSpeedSheet(wpm: Int, onSpeedChange: (Int) -> Unit, onDismiss: () -> Unit) {
    ReaderSettingsSheet("Okuma hızı", onDismiss) {
        ReaderSettingSlider("Hız", wpm.toFloat(), 50f..1000f, { "${it.toInt()} WPM" }, { onSpeedChange(it.toInt()) })
        ReaderChoices(
            label = "Hazır hızlar · WPM",
            selection = wpm.toString(),
            options = listOf("200", "250", "300", "350", "400", "450", "500", "600", "700", "800"),
            onSelect = { onSpeedChange(it.toInt()) }
        )
    }
}
