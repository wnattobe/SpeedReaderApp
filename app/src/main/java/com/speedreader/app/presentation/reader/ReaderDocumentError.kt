package com.speedreader.app.presentation.reader

import android.content.Context
import com.speedreader.app.R
import com.speedreader.app.data.parser.DocumentAccessException
import com.speedreader.app.data.parser.DocumentAccessIssue

internal fun Context.documentErrorMessage(error: Exception): String? {
    val issue = (error as? DocumentAccessException)?.issue ?: return null
    return getString(when (issue) {
        DocumentAccessIssue.MISSING -> R.string.document_missing
        DocumentAccessIssue.PERMISSION_DENIED -> R.string.document_permission_denied
        DocumentAccessIssue.UNAVAILABLE -> R.string.document_unavailable
    })
}
