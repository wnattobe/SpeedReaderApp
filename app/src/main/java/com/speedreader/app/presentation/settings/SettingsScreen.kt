package com.speedreader.app.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.speedreader.app.domain.rsvp.RsvpAccentColors
import com.speedreader.app.presentation.navigation.Screen
import com.speedreader.app.presentation.theme.AppTheme
import com.speedreader.app.presentation.theme.AppElevation
import com.speedreader.app.presentation.theme.AppSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    navController: NavController,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val isOcrEnabled by viewModel.isOcrFallbackEnabled.collectAsState()
    val rsvpWpm by viewModel.rsvpWpm.collectAsState()
    val smartPause by viewModel.rsvpSmartPauseLevel.collectAsState()
    val longWordDelay by viewModel.rsvpLongWordDelay.collectAsState()
    val paragraphDelay by viewModel.rsvpParagraphDelay.collectAsState()
    val chunkMode by viewModel.rsvpChunkMode.collectAsState()
    val rsvpFontSizeMode by viewModel.rsvpFontSizeMode.collectAsState()
    val alignmentMode by viewModel.rsvpAlignmentMode.collectAsState()
    val rsvpLetterColor by viewModel.rsvpLetterColor.collectAsState()
    val fontSize by viewModel.fontSize.collectAsState()
    val theme by viewModel.theme.collectAsState()
    val fontFamily by viewModel.fontFamily.collectAsState()
    val lineSpacing by viewModel.lineSpacing.collectAsState()
    val bionicLevel by viewModel.bionicLevel.collectAsState()
    val pdfViewMode by viewModel.pdfViewMode.collectAsState()
    val epubViewMode by viewModel.epubViewMode.collectAsState()
    val readingHighlightColor by viewModel.readingHighlightColor.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Ayarlar",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
        ) {
            // 1. İSTATİSTİKLER KARTI
            item {
                Card(
                    onClick = { navController.navigate(Screen.Statistics.route) },
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(AppSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Insights,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(AppSpacing.md))
                        Column(modifier = Modifier.weight(1f).padding(end = AppSpacing.sm)) {
                            Text(
                                text = "Okuma istatistikleri",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Süre, okunan kelimeler ve hız",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // 2. RSVP HIZLI OKUMA GRUBU
            item {
                SettingsGroupCard(
                    title = "Hız ve duraklamalar",
                    icon = Icons.Filled.Bolt
                ) {
                    SettingsSliderRow(
                        title = "Varsayılan Hız (WPM)",
                        subtitle = "$rsvpWpm Kelime/Dakika",
                        value = rsvpWpm.toFloat(),
                        onValueChange = { viewModel.setRsvpWpm(it.toInt()) },
                        valueRange = 50f..1000f,
                        steps = 94
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsDropdownRow(
                        title = "Akıllı Duraklama",
                        subtitle = "Noktalama işaretlerinde kavrama için bekleme",
                        selectedValue = smartPause,
                        options = listOf("Kapalı", "Hafif", "Normal", "Belirgin"),
                        onValueChange = { viewModel.setRsvpSmartPauseLevel(it) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsSwitchRow(
                        title = "Uzun Kelime Gecikmesi",
                        subtitle = "Hece sayısı fazla kelimelerde motor otomatik yavaşlar",
                        checked = longWordDelay,
                        onCheckedChange = { viewModel.setRsvpLongWordDelay(it) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsDropdownRow(
                        title = "Paragraf Sonu Beklemesi",
                        subtitle = "Yeni paragrafa geçerken zihinsel sindirme süresi",
                        selectedValue = paragraphDelay,
                        options = listOf("Kapalı", "Kısa", "Normal", "Uzun"),
                        onValueChange = { viewModel.setRsvpParagraphDelay(it) }
                    )
                }
            }
            item {
                SettingsGroupCard(title = "RSVP görünümü", icon = Icons.Filled.CenterFocusStrong) {
                    SettingsDropdownRow(
                        title = "Kelime Grubu (Chunking)",
                        subtitle = "Ekranda aynı anda gösterilecek kelime sayısı",
                        selectedValue = chunkMode,
                        options = listOf("Tek Kelime", "İkili", "Üçlü", "Akıllı Grup"),
                        onValueChange = { viewModel.setRsvpChunkMode(it) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsDropdownRow(
                        title = "Kelime hizalama",
                        subtitle = "Öbek veya odak harfi işaretçiye hizalanır",
                        selectedValue = alignmentMode,
                        options = listOf("Öbek merkezi", "Odak harfi"),
                        onValueChange = { viewModel.setRsvpAlignmentMode(it) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsDropdownRow(
                        title = "Odak Harfi Rengi",
                        subtitle = "RSVP sırasında vurgulanan harfin rengi",
                        selectedValue = rsvpLetterColor,
                        options = RsvpAccentColors.names,
                        onValueChange = { viewModel.setRsvpLetterColor(it) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsDropdownRow(
                        title = "Yazı boyutu modu",
                        subtitle = "Otomatik sığdırma, yazı boyutunu sayfaya göre ayarlar",
                        selectedValue = rsvpFontSizeMode,
                        options = listOf("Manuel", "Otomatik Sığdır"),
                        onValueChange = viewModel::setRsvpFontSizeMode
                    )
                }
            }

            // 3. GÖRÜNÜM & TİPOGRAFİ
            item {
                SettingsGroupCard(
                    title = "Görünüm ve Tipografi",
                    icon = Icons.Filled.Palette
                ) {
                    ThemeDropdownRow(
                        title = "Uygulama Teması",
                        subtitle = "Tüm okuma ekranlarına uygulanır",
                        selectedValue = theme,
                        onValueChange = { viewModel.setTheme(it) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsDropdownRow(
                        title = "Okuma Vurgu Rengi",
                        subtitle = "Satır ve kelime okuma sırasındaki vurgu rengi",
                        selectedValue = readingHighlightColor,
                        options = listOf("Otomatik", "Sarı", "Mavi", "Mor", "Yeşil", "Turuncu", "Kırmızı", "Pembe"),
                        onValueChange = { viewModel.setReadingHighlightColor(it) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsDropdownRow(
                        title = "Yazı Tipi (Font)",
                        subtitle = "Metin okuyucuda kullanılacak font ailesi",
                        selectedValue = fontFamily,
                        options = listOf("System", "Serif", "Sans-Serif"),
                        onValueChange = { viewModel.setFontFamily(it) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsSliderRow(
                        title = "Varsayılan Yazı Boyutu",
                        subtitle = "${fontSize.toInt()} sp",
                        value = fontSize,
                        onValueChange = { viewModel.setFontSize(it) },
                        valueRange = 12f..40f,
                        steps = 27
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsSliderRow(
                        title = "Satır Aralığı",
                        subtitle = String.format("%.1f", lineSpacing) + "x",
                        value = lineSpacing,
                        onValueChange = { viewModel.setLineSpacing(it) },
                        valueRange = 1.0f..2.5f,
                        steps = 15
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsDropdownRow(
                        title = "Biyonik Okuma Vurgusu",
                        subtitle = "Kelimelerin ilk harflerini yapay olarak kalınlaştırır",
                        selectedValue = bionicLevel,
                        options = listOf("Hiçbiri", "%30 (Hafif)", "%50 (Orta)", "%70 (Güçlü)"),
                        onValueChange = { viewModel.setBionicLevel(it) }
                    )
                }
            }

            // 4. BELGE VE OCR
            item {
                SettingsGroupCard(
                    title = "Belge Formatları ve OCR",
                    icon = Icons.Filled.MenuBook
                ) {
                    SettingsDropdownRow(
                        title = "PDF Görüntüleme Modu",
                        subtitle = "PDF belgelerinin varsayılan açılış tercihi",
                        selectedValue = pdfViewMode.displayName,
                        options = com.speedreader.app.data.repository.PdfViewMode.entries.map { it.displayName },
                        onValueChange = { viewModel.setPdfViewMode(com.speedreader.app.data.repository.PdfViewMode.fromDisplayName(it)) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsDropdownRow(
                        title = "EPUB Görüntüleme Modu",
                        subtitle = "EPUB kitapların varsayılan açılış tercihi",
                        selectedValue = epubViewMode.displayName,
                        options = com.speedreader.app.data.repository.EpubViewMode.entries.map { it.displayName },
                        onValueChange = { viewModel.setEpubViewMode(com.speedreader.app.data.repository.EpubViewMode.fromDisplayName(it)) }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    SettingsSwitchRow(
                        title = "Taranmış PDF'lerde OCR Kullan",
                        subtitle = "Metin katmanı bulunmayan sayfalarda ML Kit ile metin tanıma yapar",
                        checked = isOcrEnabled,
                        onCheckedChange = { viewModel.setOcrFallbackEnabled(it) }
                    )
                }
            }

            // 5. UYGULAMA BİLGİSİ
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    elevation = CardDefaults.cardElevation(defaultElevation = AppElevation.card),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Speedy Reader", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Sürüm 1.0 (Build 1) • Jetpack Compose ve Clean Architecture ile geliştirildi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation.card),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = AppSpacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = AppSpacing.lg, vertical = AppSpacing.xs)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(modifier = Modifier.width(AppSpacing.md))
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            content()
        }
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentPadding: PaddingValues = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.xs)
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = AppSpacing.touchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = AppSpacing.lg)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null
        )
    }
}

@Composable
fun SettingsSliderRow(
    title: String,
    subtitle: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(AppSpacing.xs))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.fillMaxWidth().heightIn(min = AppSpacing.touchTarget)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDropdownRow(
    title: String,
    subtitle: String?,
    selectedValue: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.xs)
) {
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = AppSpacing.touchTarget)
            .clickable(role = Role.Button) { expanded = true }
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Box(Modifier.weight(0.85f, fill = false)) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Row(Modifier.padding(AppSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    Text(selectedValue, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.labelMedium)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        modifier = Modifier.semantics { selected = option == selectedValue },
                        text = {
                            Text(
                                text = option,
                                fontWeight = if (option == selectedValue) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        leadingIcon = if (option == selectedValue) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                        } else null,
                        onClick = {
                            onValueChange(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ThemeDropdownRow(
    title: String,
    subtitle: String,
    selectedValue: String,
    onValueChange: (String) -> Unit
) {
    SettingsDropdownRow(title, subtitle, selectedValue, AppTheme.entries.map { it.displayName }, onValueChange)
}
