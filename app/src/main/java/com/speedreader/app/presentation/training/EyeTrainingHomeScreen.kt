package com.speedreader.app.presentation.training

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.speedreader.app.presentation.components.SectionHeader
import com.speedreader.app.presentation.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EyeTrainingHomeScreen(navController: NavController) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Göz Egzersizleri",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Intro Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Okuma Becerisi Alıştırmaları",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Kısa görsel alıştırmalarla odaklanma, metin gruplama ve hızlı kelime tanıma pratiği yapın. Sonuçlar kişiye göre değişir.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.FitnessCenter,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }

            // Kategori 1: Görsel Alan
            SectionHeader(
                title = "Görsel Alan & Periferik Görüş",
                subtitle = "Ekrandaki merkezi ve yan kelimelere dikkat verme pratiği",
                icon = Icons.Filled.Visibility
            )

            ModernExerciseCard(
                title = "Çevresel Görüş",
                description = "Ortadaki kelimeye bakarken iki yandaki kelimeleri fark etmeye çalışın. Yan kelime sayısı kademeli artar.",
                tag = "Çevresel Görüş",
                icon = Icons.Filled.RemoveRedEye,
                onStart = { navController.navigate(Screen.ExerciseSetup.createRoute("PERIPHERAL_VISION")) }
            )

            ModernExerciseCard(
                title = "Görsel Alanı Genişletme",
                description = "Ekranda gösterilen kelime grupları büyür. Her gruptaki kelimeleri tek sunumda algılamaya çalışın.",
                tag = "Genişlik",
                icon = Icons.Filled.CompareArrows,
                onStart = { navController.navigate(Screen.ExerciseSetup.createRoute("WIDTH_EXPANSION")) }
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Kategori 2: Hızlı Görsel Sunum
            SectionHeader(
                title = "Kısa Görsel Sunumlar",
                subtitle = "Kelimeleri ve kısa metin parçalarını farklı sürelerde görme pratiği",
                icon = Icons.Filled.FlashOn
            )

            ModernExerciseCard(
                title = "Kısa Süreli Kelime Gösterimi",
                description = "Kelimeler kısa aralıklarla gösterilip gizlenir; gösterim süresi ilerledikçe kısalır. Rahat algılayabildiğiniz hızda çalışın.",
                tag = "Flaşlama",
                icon = Icons.Filled.Bolt,
                onStart = { navController.navigate(Screen.ExerciseSetup.createRoute("TACHISTOSCOPE")) }
            )

            ModernExerciseCard(
                title = "Kelime Flaşlama",
                description = "Tek kelimeleri seçtiğiniz tempoda sırayla görüp hızlı tanıma pratiği yapın.",
                tag = "Kelime Hızı",
                icon = Icons.Filled.Speed,
                onStart = { navController.navigate(Screen.ExerciseSetup.createRoute("WORD_FLASH")) }
            )

            ModernExerciseCard(
                title = "Öbek Flaşlama",
                description = "Kısa metin parçalarını gösterip kısa bir aradan sonra gizler; her parçayı bütün halinde fark etmeye çalışın.",
                tag = "Öbek Algısı",
                icon = Icons.Filled.ShortText,
                onStart = { navController.navigate(Screen.ExerciseSetup.createRoute("PHRASE_FLASH")) }
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Kategori 3: Odaklanma & Görsel Dikkat
            SectionHeader(
                title = "Odaklanma & Görsel Dikkat",
                subtitle = "Hedefleri farklı konumlarda takip etme ve seçenekler arasında arama",
                icon = Icons.Filled.CenterFocusStrong
            )

            ModernExerciseCard(
                title = "Kelime Gruplama",
                description = "Gösterilen kelime grupları zamanla büyür. Anlamlı grupları bir arada okumaya çalışın.",
                tag = "Gruplama",
                icon = Icons.Filled.ViewAgenda,
                onStart = { navController.navigate(Screen.ExerciseSetup.createRoute("CHUNKING")) }
            )

            ModernExerciseCard(
                title = "Odak Noktası Takibi",
                description = "Farklı ekran konumlarında beliren kelimelere sırayla bakın; hedefi rahatça seçebildiğiniz tempoyu kullanın.",
                tag = "Sabitleme",
                icon = Icons.Filled.MyLocation,
                onStart = { navController.navigate(Screen.ExerciseSetup.createRoute("FIXATION_TRAINING")) }
            )

            ModernExerciseCard(
                title = "Göz Sıçraması Pratiği",
                description = "Ekranın farklı noktalarına geçen hedefi gözünüzle takip edin. Başınızı sabit tutup gözlerinizi zorlamayın.",
                tag = "Sıçrama",
                icon = Icons.Filled.SyncAlt,
                onStart = { navController.navigate(Screen.ExerciseSetup.createRoute("SACCADE_TRAINING")) }
            )

            ModernExerciseCard(
                title = "Görsel Arama",
                description = "Hedef kelimeyi seçenekler arasından bulun. Yanıt doğruluğu ve yanıtsız kalan turlar kaydedilir.",
                tag = "Görsel Arama",
                icon = Icons.Filled.Search,
                onStart = { navController.navigate(Screen.ExerciseSetup.createRoute("VISUAL_SEARCH")) }
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun ModernExerciseCard(
    title: String,
    description: String,
    tag: String,
    icon: ImageVector,
    onStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onStart),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onStart,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Egzersize Başla", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
