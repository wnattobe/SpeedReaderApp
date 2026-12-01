package com.speedreader.app.presentation.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.speedreader.app.R
import com.speedreader.app.domain.model.Book
import com.speedreader.app.presentation.components.*
import com.speedreader.app.presentation.navigation.Screen
import com.speedreader.app.presentation.theme.AppSpacing
import kotlinx.coroutines.launch

enum class BookSortOrder(val title: String) {
    RECENT("Okunanlar önce"),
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
    val previews by viewModel.bookPreviews.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val layoutMode by viewModel.settingsRepository.libraryLayoutFlow.collectAsState(initial = "Grid")
    val recentOnly = filterMode == "Recent"

    var selectedFormatFilter by remember { mutableStateOf("Tümü") }
    var selectedSortOrder by remember { mutableStateOf(BookSortOrder.RECENT) }
    var showSortMenu by remember { mutableStateOf(false) }

    var isSearchActive by remember { mutableStateOf(false) }
    var bookActions by remember { mutableStateOf<Book?>(null) }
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

    bookActions?.let { targetBook ->
        AlertDialog(
            onDismissRequest = { bookActions = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Kitap işlemleri",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "'${targetBook.title}' için okuma ilerlemesini sıfırlayabilir veya kaydı kitaplıktan kaldırabilirsiniz. Kaynak dosya silinmez.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = {
                        viewModel.deleteBook(targetBook.uriString)
                        bookActions = null
                    }) {
                        Text(stringResource(R.string.library_remove_book))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetProgress(targetBook)
                        bookActions = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("Sıfırla")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { bookActions = null }) {
                    Text("Vazgeç")
                }
            }
        )
    }

    // Add Book Bottom Sheet Menu
    if (showAddMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddMenuSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.xl)
                    .padding(bottom = AppSpacing.xxl, top = AppSpacing.sm)
            ) {
                Text(
                    text = "Kütüphaneye Belge Ekle",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(AppSpacing.xs))
                Text(
                    text = "Cihazınızdaki PDF veya EPUB kitaplarını ekleyin",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(AppSpacing.lg))

                Card(
                    onClick = {
                        showAddMenuSheet = false
                        filePickerLauncher.launch(arrayOf("application/pdf", "application/epub+zip"))
                    },
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(AppSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(AppSpacing.touchTarget)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(AppSpacing.lg))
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

                Spacer(modifier = Modifier.height(AppSpacing.md))

                Card(
                    onClick = {
                        showAddMenuSheet = false
                        folderPickerLauncher.launch(null)
                    },
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(AppSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(AppSpacing.touchTarget)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(AppSpacing.lg))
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    if (isSearchActive) {
                        ModernSearchBar(
                            query = searchQuery,
                            onQueryChange = { viewModel.updateSearchQuery(it) },
                            placeholder = if (recentOnly) "Okunanlarda ara..." else "Kütüphanede ara..."
                        )
                    } else {
                        Text(
                            text = if (recentOnly) "Okunan kitaplar" else "Kütüphane",
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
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
                    if (!isSearchActive && !recentOnly) {
                        IconButton(onClick = viewModel::refreshLibrary, enabled = !isRefreshing) {
                            if (isRefreshing) {
                                val label = stringResource(R.string.library_refreshing)
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp).semantics { contentDescription = label },
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.library_refresh))
                            }
                        }
                    }

                    // Sort menu
                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sırala")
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
                            "List" -> Icons.AutoMirrored.Filled.ViewList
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
            if (!recentOnly && allBooks.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { showAddMenuSheet = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Kitap Ekle", fontWeight = FontWeight.Bold) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large
                )
            }
        }
    ) { padding ->
        val shelfBooks = if (recentOnly) allBooks.filter { it.hasSavedPosition } else allBooks
        val filteredBooks = shelfBooks.filter { book ->
            book.title.contains(searchQuery, ignoreCase = true) &&
                (recentOnly || isSearchActive || when (selectedFormatFilter) {
                    "PDF", "EPUB" -> book.format.equals(selectedFormatFilter, ignoreCase = true)
                    "Okunanlar" -> book.hasSavedPosition
                    else -> true
                })
        }
        val sortedBooks = when (selectedSortOrder) {
            BookSortOrder.RECENT -> filteredBooks.sortedWith(
                compareByDescending<Book> { it.hasSavedPosition }.thenByDescending { it.progressPercent }
            )
            BookSortOrder.TITLE_ASC -> filteredBooks.sortedBy { it.title.lowercase() }
            BookSortOrder.PROGRESS -> filteredBooks.sortedByDescending { it.progressPercent }
        }

        Column(Modifier.fillMaxSize().padding(padding)) {
            if (!recentOnly && !isSearchActive && allBooks.isNotEmpty()) {
                FilterChipRow(
                    categories = listOf("Tümü", "EPUB", "PDF", "Okunanlar"),
                    selectedCategory = selectedFormatFilter,
                    onCategorySelected = { selectedFormatFilter = it }
                )
            }

            when {
                recentOnly && shelfBooks.isEmpty() -> EmptyStateView(
                    icon = Icons.Filled.History,
                    title = "Okunan kitap bulunmuyor",
                    message = "Kütüphaneden bir kitap seçerek okumaya başlayabilirsiniz."
                )
                allBooks.isEmpty() -> EmptyStateView(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    title = "Kütüphaneniz boş",
                    message = "Okumaya başlamak için cihazınızdan bir PDF veya EPUB ekleyin.",
                    actionLabel = "Kitap Ekle",
                    onActionClick = { showAddMenuSheet = true }
                )
                sortedBooks.isEmpty() -> EmptyStateView(
                    icon = Icons.Filled.SearchOff,
                    title = "Kitap bulunamadı",
                    message = if (searchQuery.isNotEmpty()) "Aramanızla eşleşen kitap yok." else "Seçili filtreye uygun kitap yok."
                )
                else -> {
                    val resumeBook = if (recentOnly && !isSearchActive) {
                        shelfBooks.filter { it.progressPercent < 100 }.maxByOrNull { it.progressPercent }
                    } else null
                    val columns = when (layoutMode) {
                        "List" -> GridCells.Fixed(1)
                        "Large" -> GridCells.Adaptive(minSize = 160.dp)
                        else -> GridCells.Adaptive(minSize = 135.dp)
                    }
                    LazyVerticalGrid(
                        columns = columns,
                        contentPadding = PaddingValues(
                            start = AppSpacing.lg,
                            end = AppSpacing.lg,
                            top = AppSpacing.sm,
                            bottom = if (recentOnly) AppSpacing.lg else 88.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (resumeBook != null) {
                            item(key = "resume", span = { GridItemSpan(maxLineSpan) }) {
                                LaunchedEffect(resumeBook.uriString) { viewModel.loadPreview(resumeBook) }
                                val preview = previews[resumeBook.uriString]
                                RecentHeroCard(resumeBook, preview?.coverPath, preview?.author) {
                                    openBook(navController, resumeBook)
                                }
                            }
                        }
                        items(sortedBooks.filterNot { it.uriString == resumeBook?.uriString }, key = { it.uriString }) { book ->
                            LaunchedEffect(book.uriString) { viewModel.loadPreview(book) }
                            val preview = previews[book.uriString]
                            BookShelfCard(
                                book = book,
                                coverPath = preview?.coverPath,
                                author = preview?.author,
                                list = layoutMode == "List",
                                large = layoutMode == "Large",
                                onClick = { openBook(navController, book) },
                                onLongClick = { bookActions = book }
                            )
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
