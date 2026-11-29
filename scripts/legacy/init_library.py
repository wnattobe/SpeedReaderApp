import os

base_dir = r"C:\Users\Administrator\Documents\Projeler\kolay_izleme\SpeedReaderApp"

def create_file(path, content):
    full_path = os.path.join(base_dir, path)
    os.makedirs(os.path.dirname(full_path), exist_ok=True)
    with open(full_path, "w", encoding="utf-8") as f:
        f.write(content.strip() + "\n")

# Screen.kt
create_file("app/src/main/java/com/speedreader/app/presentation/navigation/Screen.kt", """
package com.speedreader.app.presentation.navigation

sealed class Screen(val route: String) {
    object Library : Screen("library_screen")
    object Reader : Screen("reader_screen/{bookUri}") {
        fun createRoute(bookUri: String) = "reader_screen/$bookUri"
    }
    object Rsvp : Screen("rsvp_screen/{bookUri}") {
        fun createRoute(bookUri: String) = "rsvp_screen/$bookUri"
    }
    object Settings : Screen("settings_screen")
}
""")

# Navigation.kt
create_file("app/src/main/java/com/speedreader/app/presentation/navigation/Navigation.kt", """
package com.speedreader.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.speedreader.app.presentation.library.LibraryScreen

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    
    NavHost(navController = navController, startDestination = Screen.Library.route) {
        composable(Screen.Library.route) {
            LibraryScreen(navController = navController)
        }
        
        composable(
            route = Screen.Reader.route,
            arguments = listOf(navArgument("bookUri") { type = NavType.StringType })
        ) { backStackEntry ->
            val bookUri = backStackEntry.arguments?.getString("bookUri") ?: ""
            // ReaderScreen(bookUri)
        }
        
        composable(
            route = Screen.Rsvp.route,
            arguments = listOf(navArgument("bookUri") { type = NavType.StringType })
        ) { backStackEntry ->
            val bookUri = backStackEntry.arguments?.getString("bookUri") ?: ""
            // RsvpScreen(bookUri)
        }
        
        composable(Screen.Settings.route) {
            // SettingsScreen()
        }
    }
}
""")

# Book Model
create_file("app/src/main/java/com/speedreader/app/domain/model/Book.kt", """
package com.speedreader.app.domain.model

data class Book(
    val uriString: String,
    val title: String,
    val format: String,
    val lastReadPosition: Int = 0,
    val totalWords: Int = 0,
    val progressPercent: Int = 0
)
""")

# LibraryViewModel
create_file("app/src/main/java/com/speedreader/app/presentation/library/LibraryViewModel.kt", """
package com.speedreader.app.presentation.library

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.domain.model.Book
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor() : ViewModel() {

    private val _books = MutableStateFlow<List<Book>>(emptyList())
    val books: StateFlow<List<Book>> = _books.asStateFlow()

    fun addDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                // Take persistable permission
                val takeFlags: Int = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, takeFlags)

                val fileName = getFileName(context, uri) ?: "Unknown Document"
                val extension = if (fileName.endsWith(".epub", ignoreCase = true)) "EPUB" else "PDF"

                val newBook = Book(
                    uriString = uri.toString(),
                    title = fileName,
                    format = extension
                )

                _books.value = _books.value + newBook
                
                // TODO: Save to Room Database
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) {
                        result = cursor.getString(index)
                    }
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result
    }
}
""")

# LibraryScreen
create_file("app/src/main/java/com/speedreader/app/presentation/library/LibraryScreen.kt", """
package com.speedreader.app.presentation.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import com.speedreader.app.presentation.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    navController: NavController,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val books by viewModel.books.collectAsState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.addDocument(context, it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kütüphane", fontWeight = FontWeight.Bold) }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { filePickerLauncher.launch(arrayOf("application/pdf", "application/epub+zip")) },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Dosya Ekle")
            }
        }
    ) { padding ->
        if (books.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Henüz kitap eklenmedi. '+' butonuna basarak PDF veya EPUB ekleyin.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(books) { book ->
                    BookItem(book = book, onClick = {
                        val encodedUri = Uri.encode(book.uriString)
                        navController.navigate(Screen.Rsvp.createRoute(encodedUri))
                    })
                }
            }
        }
    }
}

@Composable
fun BookItem(book: Book, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "Format: ${book.format} | ${book.progressPercent}% tamamlandı", style = MaterialTheme.typography.bodyMedium)
            }
            Button(onClick = onClick) {
                Text("Okumaya Başla")
            }
        }
    }
}
""")

# MainActivity Modification
create_file("app/src/main/java/com/speedreader/app/presentation/MainActivity.kt", """
package com.speedreader.app.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.speedreader.app.presentation.navigation.AppNavigation
import com.speedreader.app.presentation.theme.SpeedReaderTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SpeedReaderTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation()
                }
            }
        }
    }
}
""")
