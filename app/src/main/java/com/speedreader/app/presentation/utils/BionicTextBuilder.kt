package com.speedreader.app.presentation.utils

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

enum class BionicLevel {
    NONE, LIGHT, MEDIUM, STRONG
}

object BionicTextBuilder {

    fun build(text: String, level: BionicLevel): AnnotatedString {
        if (level == BionicLevel.NONE) return AnnotatedString(text)

        val boldRatio = when (level) {
            BionicLevel.LIGHT -> 0.3f
            BionicLevel.MEDIUM -> 0.5f
            BionicLevel.STRONG -> 0.7f
            else -> 0f
        }

        return buildAnnotatedString {
            val wordsAndSeparators = text.split(Regex("(?<=\\s)|(?=\\s)|(?<=\\p{Punct})|(?=\\p{Punct})"))
            
            for (token in wordsAndSeparators) {
                if (token.isBlank() || token.matches(Regex("\\p{Punct}+"))) {
                    append(token)
                } else {
                    val length = token.length
                    if (length <= 2) {
                        // For very short words, bold the whole word or first letter depending on level
                        val boldCount = if (level == BionicLevel.STRONG) length else 1
                        withStyle(style = SpanStyle(fontWeight = FontWeight.ExtraBold)) {
                            append(token.substring(0, boldCount))
                        }
                        append(token.substring(boldCount))
                    } else {
                        val boldCount = Math.ceil(length * boldRatio.toDouble()).toInt().coerceIn(1, length)
                        withStyle(style = SpanStyle(fontWeight = FontWeight.ExtraBold)) {
                            append(token.substring(0, boldCount))
                        }
                        append(token.substring(boldCount))
                    }
                }
            }
        }
    }
}
