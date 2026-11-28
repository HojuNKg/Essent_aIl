package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.TextFieldValue

// Переносит стили со старого текста на новый по содержимому, а не по позиции курсора.
// Изменённый участок находится через общий префикс и общий суффикс двух текстов.
// Символ, к которому привязан стиль, остаётся с ним независимо от курсора,
// вставки Gboard, автозамены и пересчёта нумерации.
fun mapSpansThroughEdit(
    oldAnnotated: AnnotatedString,
    newText: String
): List<AnnotatedString.Range<SpanStyle>> {
    val oldText = oldAnnotated.text
    if (oldText == newText) return oldAnnotated.spanStyles

    val oldLen = oldText.length
    val newLen = newText.length

    var prefix = 0
    val maxPrefix = minOf(oldLen, newLen)
    while (prefix < maxPrefix && oldText[prefix] == newText[prefix]) prefix++

    var suffix = 0
    val maxSuffix = maxPrefix - prefix
    while (suffix < maxSuffix && oldText[oldLen - 1 - suffix] == newText[newLen - 1 - suffix]) suffix++

    val oldChangeEnd = oldLen - suffix
    val newChangeEnd = newLen - suffix
    val delta = newLen - oldLen
    val isPureInsertion = oldChangeEnd == prefix

    fun mapStart(o: Int): Int = when {
        o < prefix -> o
        o == prefix -> if (isPureInsertion) o + delta else o
        o >= oldChangeEnd -> o + delta
        else -> prefix
    }

    fun mapEnd(o: Int): Int = when {
        o < prefix -> o
        o == prefix -> if (isPureInsertion) o + delta else o
        o >= oldChangeEnd -> o + delta
        else -> newChangeEnd
    }

    val result = mutableListOf<AnnotatedString.Range<SpanStyle>>()
    for (range in oldAnnotated.spanStyles) {
        val s = mapStart(range.start)
        val e = mapEnd(range.end)
        if (s < e) {
            result.add(AnnotatedString.Range(range.item, s, e))
        }
    }
    return result
}

// Замена для preserveSpansOnTextChange из ui.components: тот же вызов, но без угадывания по курсору.
fun preserveSpansOnTextChangeSafe(
    oldAnnotated: AnnotatedString,
    newTextValue: TextFieldValue
): TextFieldValue {
    val mapped = mapSpansThroughEdit(oldAnnotated, newTextValue.text)
    return newTextValue.copy(
        annotatedString = AnnotatedString(
            text = newTextValue.text,
            spanStyles = mergeAdjacentSpans(mapped)
        )
    )
}
