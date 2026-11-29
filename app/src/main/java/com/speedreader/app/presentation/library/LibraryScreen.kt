package com.speedreader.app.presentation.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.speedreader.app.domain.model.Book
import com.speedreader.app.presentation.components.*
import com.speedreader.app.presentation.navigation.Screen
import kotlinx.coroutines.launch

enum class BookSortOrder(val title: String) {
    RECENT("Son Okunan"),
    TITLE_ASC("Başlık (A-Z)"),
    PROGRESS("İlerleme (%)")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    navController: NavController,
    filterMode: String = "All",
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val allBooks by viewModel.books.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val layoutMode by viewModel.settingsRepository.libraryLayoutFlow.collectAsState(initial = "Grid")

    var selectedFormatFilter by remember { mutableStateOf("Tümü") }
    var selectedSortOrder by remember { mutableStateOf(BookSortOrder.RECENT) }
    var showSortMenu by remember { mutableStateOf(false) }

    var isSearchActive by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf<Book?>(null) }
    var showAddMenuSheet by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.addDocument(context, it) }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        uri?.let { viewModel.addDirectory(context, it) }
    }

    // Reset Progress / Remove from Recent Dialog
    if (showResetDialog != null) {
        val targetBook = showResetDialog!!
        AlertDialog(
            onDismissRequest = { showResetDialog = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = if (filterMode == "Recent") "Okuma Geçmişini Sıfırla" else "Kitap İşlemi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "'${targetBook.title}' adlı kitabın okuma ilerlemesi sıfırlanacaktır. Kitap kütüphanenizde kalmaya devam eder.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetProgress(targetBook)
                        showResetDialog = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("Sıfırla")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showResetDialog = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }

    // Add Book Bottom Sheet Menu
    if (showAddMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddMenuSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp, top = 8.dp)
            ) {
                Text(
                    text = "Kütüphaneye Belge Ekle",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Cihazınızdaki PDF veya EPUB kitaplarını ekleyin",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))

                Card(
                    onClick = {
                        showAddMenuSheet = false
                        filePickerLauncher.launch(arrayOf("application/pdf", "application/epub+zip"))
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "Dosya Seç",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Tek bir PDF veya EPUB dosyası seçin",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    onClick = {
                        showAddMenuSheet = false
                        folderPickerLauncher.launch(null)
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "Klasör Tara",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Bir klasördeki tüm kitapları otomatik aktarın",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSearchActive) {
                        ModernSearchBar(
                            query = searchQuery,
                            onQueryChange = { viewModel.updateSearchQuery(it) },
                            placeholder = if (filterMode == "Recent") "Okunanlarda ara..." else "Kütüphanede ara..."
                        )
                    } else {
                        Text(
                            text = if (filterMode == "Recent") "Okunan Kitaplar" else "Kütüphane",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    if (isSearchActive) {
                        IconButton(onClick = {
                            isSearchActive = false
                            viewModel.updateSearchQuery("")
                        }) {
                            Icon(Icons.Filled.Close, contentDescription = "Aramayı Kapat")
                        }
                    } else {
                        IconButton(onClick = { isSearchActive = true }) {
                            Icon(Icons.Filled.Search, contentDescription = "Ara")
                        }
                    }

                    // Sort menu
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.Filled.Sort, contentDescription = "Sırala")
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            BookSortOrder.entries.forEach { sort ->
                                DropdownMenuItem(
                                    text = { Text(sort.title) },
                                    leadingIcon = if (selectedSortOrder == sort) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                    } else null,
                                    onClick = {
                                        selectedSortOrder = sort
                                        showSortMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Layout Mode Toggle
                    IconButton(onClick = {
                        val nextMode = when (layoutMode) {
                            "Grid" -> "List"
                            "List" -> "Large"
                            else -> "Grid"
                        }
                        coroutineScope.launch { viewModel.settingsRepository.setLibraryLayout(nextMode) }
                    }) {
                        val icon = when (layoutMode) {
                            "Grid" -> Icons.Filled.GridView
                            "List" -> Icons.Filled.ViewList
                            else -> Icons.Filled.ViewModule
                        }
                        Icon(icon, contentDescription = "Görünümü Değiştir")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            if (filterMode != "Recent") {
                ExtendedFloatingActionButton(
                    onClick = { showAddMenuSheet = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Kitap Ekle", fontWeight = FontWeight.Bold) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Apply filtering and sorting
            val filteredByMode = if (filterMode == "Recent") {
                allBooks.filter { it.progressPercent > 0 }
            } else {
                allBooks
            }

            val filteredByFormat = filteredByMode.filter { book ->
                when (selectedFormatFilter) {
                    "PDF" -> book.format.equals("PDF", ignoreCase = true)
                    "EPUB" -> book.format.equals("EPUB", ignoreCase = true)
                    "Okunanlar" -> book.progressPercent > 0
                    else -> true
                }
            }

            val sortedBooks = when (selectedSortOrder) {
                BookSortOrder.RECENT -> filteredByFormat.sortedByDescending { it.progressPercent }
                BookSortOrder.TITLE_ASC -> filteredByFormat.sortedBy { it.title.lowercase() }
                BookSortOrder.PROGRESS -> filteredByFormat.sortedByDescending { it.progressPercent }
            }

            if (allBooks.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.MenuBook,
                    title = "Kütüphaneniz Henüz Boş",
                    message = "Hızlı okuma deneyimine başlamak için cihazınızdaki PDF veya EPUB kitaplarını ekleyin.",
                    actionLabel = "Kitap Ekle",
                    onActionClick = { showAddMenuSheet = true }
                )
            } else if (sortedBooks.isEmpty()) {
                if (filterMode == "Recent") {
                    EmptyStateView(
                        icon = Icons.Filled.History,
                        title = "Okunan Kitap Bulunmuyor",
                        message = "Henüz bir kitaba başlamadınız. Kütüphanenizden bir kitap seçerek okumaya başlayabilirsiniz."
                    )
                } else {
                    EmptyStateView(
                        icon = Icons.Filled.SearchOff,
                        title = "Kitap Bulunamadı",
                        message = if (searchQuery.isNotEmpty()) "'$searchQuery' ile eşleşen kitap bulunamadı." else "Seçili filtreye uygun kitap yok."
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Filter Chips (Only in All mode)
                    if (filterMode != "Recent" && !isSearchActive) {
                        FilterChipRow(
                            categories = listOf("Tümü", "EPUB", "PDF", "Okunanlar"),
                            selectedCategory = selectedFormatFilter,
                            onCategorySelected = { selectedFormatFilter = it }
                        )
                    }

                    // In Recent Mode: Highlight the top active book with HeroCard
                    val mostRecentBook = if (filterMode == "Recent" && sortedBooks.isNotEmpty()) sortedBooks.first() else null
                    val remainingBooks = if (filterMode == "Recent" && mostRecentBook != null) sortedBooks.drop(1) else sortedBooks

                    when (layoutMode) {
                        "Grid" -> {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 135.dp),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (mostRecentBook != null && filterMode == "Recent") {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        RecentHeroCard(
                                            book = mostRecentBook,
                                            coverPath = viewModel.getCoverPath(mostRecentBook),
                                            onContinueReading = { openBook(navController, mostRecentBook) },
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                    }
                                }

                                items(remainingBooks, key = { it.uriString }) { book ->
                                    BookGridCard(
                                        book = book,
                                        coverPath = viewModel.getCoverPath(book),
                                        onClick = { openBook(navController, book) },
                                        onLongClick = { showResetDialog = book }
                                    )
                                }
                            }
                        }
                        "List" -> {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (mostRecentBook != null && filterMode == "Recent") {
                                    item {
                                        RecentHeroCard(
                                            book = mostRecentBook,
                                            coverPath = viewModel.getCoverPath(mostRecentBook),
                                            onContinueReading = { openBook(navController, mostRecentBook) },
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                    }
                                }

                                items(remainingBooks, key = { it.uriString }) { book ->
                                    BookListCard(
                                        book = book,
                                        coverPath = viewModel.getCoverPath(book),
                                        onClick = { openBook(navController, book) },
                                        onLongClick = { showResetDialog = book }
                                    )
                                }
                            }
                        }
                        "Large" -> {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 160.dp),
                                contentPadding = PaddingValues(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (mostRecentBook != null && filterMode == "Recent") {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        RecentHeroCard(
                                            book = mostRecentBook,
                                            coverPath = viewModel.getCoverPath(mostRecentBook),
                                            onContinueReading = { openBook(navController, mostRecentBook) },
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                    }
                                }

                                items(remainingBooks, key = { it.uriString }) { book ->
                                    BookLargeCard(
                                        book = book,
                                        coverPath = viewModel.getCoverPath(book),
                                        onClick = { openBook(navController, book) },
                                        onLongClick = { showResetDialog = book }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openBook(navController: NavController, book: Book) {
    val encodedUri = Uri.encode(book.uriString)
    navController.navigate(Screen.Reader.createRoute(encodedUri))
}
