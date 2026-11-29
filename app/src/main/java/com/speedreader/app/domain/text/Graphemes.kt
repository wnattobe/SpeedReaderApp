package com.speedreader.app.domain.text

import java.util.regex.Pattern

private val extendedGrapheme = Pattern.compile("\\X")

/** Extended grapheme clusters, indexed in UTF-16 for use with Compose text ranges. */
internal fun String.graphemeRanges(): List<IntRange> {
    val matcher = extendedGrapheme.matcher(this)
    return buildList {
        while (matcher.find()) add(matcher.start() until matcher.end())
    }
}

internal fun String.isWhitespaceAt(index: Int): Boolean {
    val codePoint = codePointAt(index)
    return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)
}
