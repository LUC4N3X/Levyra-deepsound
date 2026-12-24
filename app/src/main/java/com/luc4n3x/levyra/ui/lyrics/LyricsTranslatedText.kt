package com.luc4n3x.levyra.ui.lyrics

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import com.luc4n3x.levyra.domain.LyricLine

private val TranslationSpan = SpanStyle(fontSize = 0.7.em, fontWeight = FontWeight.Medium)

internal fun lyricTextWithTranslation(line: LyricLine, showTranslation: Boolean, blankText: String = ""): AnnotatedString =
    buildAnnotatedString {
        append(line.text.ifBlank { blankText })
        if (showTranslation && line.translated.isNotBlank()) {
            append("\n")
            withStyle(TranslationSpan) { append(line.translated) }
        }
    }
