package com.speedreader.app.data.parser

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.os.Process
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files

internal enum class DocumentAccessIssue { MISSING, PERMISSION_DENIED, UNAVAILABLE }

internal class DocumentAccessException(val issue: DocumentAccessIssue, cause: Exception? = null) : IOException(cause)

// The parsers call this on IO. Classify the source open separately from PDF/EPUB parsing.
internal fun Context.openDocumentInputStream(uri: Uri): InputStream {
    val input = try {
        contentResolver.openInputStream(uri)
    } catch (error: SecurityException) {
        throw DocumentAccessException(DocumentAccessIssue.PERMISSION_DENIED, error)
    } catch (error: FileNotFoundException) {
        throw unreadableDocument(uri, error)
    } catch (error: IllegalArgumentException) {
        // A missing descendant can make Android's storage provider reject its tree URI.
        throw unreadableDocument(uri, error)
    }
    return input ?: throw unreadableDocument(uri)
}

private fun Context.unreadableDocument(uri: Uri, error: Exception? = null): DocumentAccessException {
    val issue = if (isDocumentMissing(uri)) DocumentAccessIssue.MISSING else DocumentAccessIssue.UNAVAILABLE
    return DocumentAccessException(issue, error)
}

// A failed open, empty metadata cursor, or lost grant can't establish that a file was deleted.
internal fun Context.isDocumentMissing(uri: Uri): Boolean = try {
    when (uri.scheme) {
        "file" -> uri.path?.let { path ->
            val file = File(path).toPath().normalize()
            // Scoped storage can hide shared paths from the app even when the volume is mounted.
            file.startsWith(dataDir.toPath()) && Files.notExists(file)
        } ?: false
        "content" -> isMissingFromPrimaryTree(uri)
        else -> false
    }
} catch (error: CancellationException) {
    throw error
} catch (_: Exception) {
    false
}

private fun Context.isMissingFromPrimaryTree(uri: Uri): Boolean {
    if (uri.authority != "com.android.externalstorage.documents" || !DocumentsContract.isTreeUri(uri) ||
        !Environment.getExternalStorageState().isMounted() || !hasReadGrant(uri)
    ) return false

    val treeId = DocumentsContract.getTreeDocumentId(uri)
    val documentId = DocumentsContract.getDocumentId(uri)
    val treePrefix = if (treeId == "primary:") treeId else "$treeId/"
    if (!treeId.startsWith("primary:") || !documentId.startsWith(treePrefix)) return false
    if (contentResolver.getType(uri) != null) return false

    // A complete listing under the tree grant can confirm the file is gone. If its whole
    // subfolder disappeared, the nearest accessible ancestor can confirm that instead.
    var childId = documentId
    while (childId != treeId) {
        val parentId = childId.substringBeforeLast('/', missingDelimiterValue = "primary:")
        val parentUri = DocumentsContract.buildDocumentUriUsingTree(uri, parentId)
        if (contentResolver.getType(parentUri) == Document.MIME_TYPE_DIR) {
            return isChildMissing(uri, parentId, childId) && hasReadGrant(uri) &&
                Environment.getExternalStorageState().isMounted()
        }
        childId = parentId
    }
    return false
}

private fun Context.isChildMissing(uri: Uri, parentId: String, childId: String): Boolean {
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(uri, parentId)
    return contentResolver.query(childrenUri, arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { cursor ->
        val idColumn = cursor.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
        while (cursor.moveToNext()) {
            if (cursor.getString(idColumn) == childId) return@use false
        }
        cursor.isComplete()
    } ?: false
}

private fun Context.hasReadGrant(uri: Uri): Boolean =
    checkUriPermission(uri, Process.myPid(), Process.myUid(), Intent.FLAG_GRANT_READ_URI_PERMISSION) ==
        PackageManager.PERMISSION_GRANTED

private fun Cursor.isComplete(): Boolean =
    !extras.getBoolean(DocumentsContract.EXTRA_LOADING) && !extras.containsKey(DocumentsContract.EXTRA_ERROR)

private fun String?.isMounted(): Boolean =
    this == Environment.MEDIA_MOUNTED || this == Environment.MEDIA_MOUNTED_READ_ONLY
