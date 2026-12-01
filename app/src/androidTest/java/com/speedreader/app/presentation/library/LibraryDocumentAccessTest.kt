package com.speedreader.app.presentation.library

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.speedreader.app.R
import com.speedreader.app.data.local.SpeedReaderDatabase
import com.speedreader.app.data.parser.DocumentAuthorExtractor
import com.speedreader.app.data.parser.EpubParser
import com.speedreader.app.data.parser.PdfOcrService
import com.speedreader.app.data.parser.PdfParser
import com.speedreader.app.data.repository.SettingsRepository
import com.speedreader.app.domain.statistics.ReadingSessionTracker
import com.speedreader.app.domain.usecase.CoverExtractor
import com.speedreader.app.presentation.navigation.Screen
import com.speedreader.app.presentation.reader.NormalReaderScreen
import com.speedreader.app.presentation.reader.NormalReaderViewModel
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import nl.siegmann.epublib.domain.Book
import nl.siegmann.epublib.domain.Resource
import nl.siegmann.epublib.epub.EpubWriter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
class LibraryDocumentAccessTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: SpeedReaderDatabase
    private lateinit var fixtures: File
    private val settings by lazy { SettingsRepository(context) }
    private val readerScope = CoroutineScope(Dispatchers.Main)
    private val offlineUri = Uri.parse("content://com.speedreader.test.documents/document/offline.pdf")
    private val revokedUri = Uri.parse("content://com.speedreader.test.documents/document/revoked.epub")

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, SpeedReaderDatabase::class.java).build()
        fixtures = Files.createTempDirectory(context.cacheDir.toPath(), "library-documents-").toFile()
    }

    @After
    fun tearDown() {
        readerScope.cancel()
        db.close()
        fixtures.deleteRecursively()
    }

    @Test
    fun libraryCardShowsMissingFileForDeletedPdf() {
        val pdf = makePdf()
        runBlocking { addToLibrary(pdf) }
        assertTrue(pdf.delete())

        openFromShelf(pdf.name, filterMode = "All")
        waitForText(context.getString(R.string.document_missing))
    }

    @Test
    fun recentResumeShowsMissingFileForDeletedEpub() {
        val epub = makeEpub()
        runBlocking {
            val uri = addToLibrary(epub)
            db.bookDao.updateProgress(uri.toString(), 4, 40)
        }
        assertTrue(epub.delete())

        openFromShelf("Okumaya devam et", filterMode = "Recent")
        waitForText(context.getString(R.string.document_missing))
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun unavailableAndRevokedDocumentsHaveDifferentRecoveryMessages() = runBlocking {
        val inaccessible = inaccessibleDocuments()
        db.bookDao.upsertBookMetadata(offlineUri.toString(), "Offline.pdf", "PDF")
        db.bookDao.upsertBookMetadata(revokedUri.toString(), "Revoked.epub", "EPUB")

        withReader(offlineUri, inaccessible) { reader ->
            assertEquals(context.getString(R.string.document_unavailable), reader.errorMessage.value)
            assertNull(reader.document.value)
        }
        withReader(revokedUri, inaccessible) { reader ->
            assertEquals(context.getString(R.string.document_permission_denied), reader.errorMessage.value)
            assertNull(reader.document.value)
        }
    }

    @Test
    fun validPdfAndEpubStillLoadTheirText() = runBlocking {
        for (file in listOf(makePdf(), makeEpub())) {
            withReader(addToLibrary(file)) { reader ->
                assertNull(file.name, reader.errorMessage.value)
                assertTrue(file.name, (reader.document.value?.totalWords ?: 0) > 0)
                assertEquals(file.extension == "pdf", reader.document.value?.isPdf)
            }
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun refreshRemovesOnlyConfirmedMissingEntriesAndPreservesProgress() {
        val dao = db.bookDao
        val valid = makePdf()
        val deleted = makeEpub()
        val retained = runBlocking {
            val uri = addToLibrary(valid)
            addToLibrary(deleted)
            dao.upsertBookMetadata(offlineUri.toString(), "Offline.pdf", "PDF")
            dao.upsertBookMetadata(revokedUri.toString(), "Revoked.epub", "EPUB")
            dao.updatePdfProgress(uri.toString(), 7, 10, 70)
            dao.updateProgress(revokedUri.toString(), 25, 32)
            listOf(uri, offlineUri, revokedUri).map { dao.getBookByUri(it.toString())!! }.toSet()
        }
        val library = LibraryViewModel(dao, CoverExtractor(), DocumentAuthorExtractor(), settings, inaccessibleDocuments())
        try {
            compose.setContent { LibraryScreen(rememberNavController(), viewModel = library) }
            waitForText(deleted.name)
            assertTrue(deleted.delete())

            compose.onNodeWithContentDescription(context.getString(R.string.library_refresh)).performClick()
            compose.waitUntil(5_000) { compose.onAllNodesWithText(deleted.name).fetchSemanticsNodes().isEmpty() }
            runBlocking { withTimeout(5_000) { library.isRefreshing.first { !it } } }

            runBlocking {
                assertEquals(retained, dao.getAllBooks().first().toSet())
            }
            assertTrue(valid.isFile)
        } finally {
            library.viewModelScope.cancel()
        }
    }

    private fun openFromShelf(actionLabel: String, filterMode: String) {
        compose.setContent {
            val navController = rememberNavController()
            NavHost(navController, startDestination = "shelf") {
                composable("shelf") {
                    val library: LibraryViewModel = viewModel {
                        LibraryViewModel(db.bookDao, CoverExtractor(), DocumentAuthorExtractor(), settings, context)
                    }
                    LibraryScreen(navController, filterMode, library)
                }
                composable(Screen.Reader.route, listOf(navArgument("bookUri") { type = NavType.StringType })) { entry ->
                    val reader: NormalReaderViewModel = viewModel {
                        createReader(checkNotNull(entry.arguments?.getString("bookUri")))
                    }
                    NormalReaderScreen(navController, reader)
                }
            }
        }
        waitForText(actionLabel)
        compose.onNodeWithText(actionLabel).performClick()
    }

    private fun waitForText(text: String) = compose.waitUntil(5_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private suspend fun addToLibrary(file: File): Uri = Uri.fromFile(file).also { uri ->
        db.bookDao.upsertBookMetadata(uri.toString(), file.name, file.extension.uppercase())
    }

    private fun createReader(uri: String) = NormalReaderViewModel(
        PdfParser(settings, PdfOcrService(context), db.bookDao),
        EpubParser(), db.bookDao, settings, ReadingSessionTracker(db.readingSessionDao, readerScope), readerScope,
        SavedStateHandle(mapOf("bookUri" to uri))
    )

    private suspend fun withReader(uri: Uri, sourceContext: Context = context, check: (NormalReaderViewModel) -> Unit) {
        val reader = createReader(uri.toString())
        try {
            withContext(Dispatchers.Main) { reader.loadDocument(sourceContext) }
            withTimeout(5_000) { reader.isLoading.first { !it } }
            check(reader)
        } finally {
            reader.viewModelScope.cancel()
        }
    }

    private fun makePdf(): File = File(fixtures, "Field Notes.pdf").also { file ->
        PDDocument().use { document ->
            val page = PDPage()
            document.addPage(page)
            PDPageContentStream(document, page).use { stream ->
                stream.beginText()
                stream.setFont(PDType1Font.HELVETICA, 12f)
                stream.newLineAtOffset(60f, 700f)
                stream.showText("Field notes describe the quiet harbour and the ships arriving each morning.")
                stream.endText()
            }
            document.save(file)
        }
    }

    private fun makeEpub(): File = File(fixtures, "Quiet Margins.epub").also { file ->
        val book = Book().apply {
            metadata.addTitle("Quiet Margins")
            addSection("Chapter", Resource("<html xmlns=\"http://www.w3.org/1999/xhtml\"><body><p>Along the quiet harbour, the reader turned a page.</p></body></html>".toByteArray(), "chapter.xhtml"))
        }
        file.outputStream().use { EpubWriter().write(book, it) }
    }

    private fun inaccessibleDocuments(): Context {
        val resolver = ContentResolver.wrap(object : ContentProvider() {
            override fun onCreate() = true
            override fun getType(uri: Uri) = "application/pdf"
            override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
                if (uri == revokedUri) throw SecurityException("Read grant revoked")
                throw FileNotFoundException("Storage is offline")
            }

            // An offline provider can return an empty cursor even while its read grant is valid.
            override fun query(
                uri: Uri, projection: Array<out String>?, selection: String?,
                selectionArgs: Array<out String>?, sortOrder: String?
            ) = MatrixCursor(projection ?: arrayOf(OpenableColumns.DISPLAY_NAME))

            override fun insert(uri: Uri, values: ContentValues?) = error("Read-only fixture")
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) =
                error("Read-only fixture")
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = error("Read-only fixture")
        })
        return object : ContextWrapper(context) {
            override fun getContentResolver() = resolver
            override fun checkUriPermission(uri: Uri, pid: Int, uid: Int, modeFlags: Int) =
                if (uri == offlineUri) PackageManager.PERMISSION_GRANTED else PackageManager.PERMISSION_DENIED
        }
    }
}
