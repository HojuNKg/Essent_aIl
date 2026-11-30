package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

// Страница = отдельный TextBlock. Разрыв делит текст по выделению (или по курсору),
// выделенный фрагмент при этом удаляется, а лишний перенос строки на границе убирается.
// Стили переносятся на ту часть текста, к которой они относятся.
data class PageSplit(val before: TextFieldValue, val after: TextFieldValue)

fun splitTextForPageBreak(tfv: TextFieldValue): PageSplit {
    val text = tfv.annotatedString.text
    val spans = tfv.annotatedString.spanStyles
    val start = minOf(tfv.selection.start, tfv.selection.end).coerceIn(0, text.length)
    val end = maxOf(tfv.selection.start, tfv.selection.end).coerceIn(0, text.length)

    // Перенос строки перед разрывом не оставляем на старой странице
    val beforeEnd = if (start > 0 && text[start - 1] == '\n') start - 1 else start
    // Перенос строки сразу после разрыва не переносим на новую страницу
    val afterStart = if (end < text.length && text[end] == '\n') end + 1 else end

    val beforeText = text.substring(0, beforeEnd)
    val afterText = text.substring(afterStart)

    val beforeSpans = clipSpans(spans, 0, beforeEnd, shift = 0)
    val afterSpans = clipSpans(spans, afterStart, text.length, shift = afterStart)

    return PageSplit(
        before = TextFieldValue(
            annotatedString = AnnotatedString(beforeText, beforeSpans),
            selection = TextRange(beforeText.length)
        ),
        after = TextFieldValue(
            annotatedString = AnnotatedString(afterText, afterSpans),
            selection = TextRange(0)
        )
    )
}

private fun clipSpans(
    spans: List<AnnotatedString.Range<SpanStyle>>,
    from: Int,
    to: Int,
    shift: Int
): List<AnnotatedString.Range<SpanStyle>> {
    val result = mutableListOf<AnnotatedString.Range<SpanStyle>>()
    for (range in spans) {
        val s = maxOf(range.start, from)
        val e = minOf(range.end, to)
        if (s < e) {
            result.add(AnnotatedString.Range(range.item, s - shift, e - shift))
        }
    }
    return result
}

enum class PageActionResult { DONE, NOTHING_TO_MERGE, NOTHING_TO_MOVE }

// Склейка двух страниц: сначала первая, потом вторая. Между ними перенос строки,
// если обе страницы не пустые. Стили второй страницы сдвигаются.
// После склейки пересчитывается нумерация, чтобы список продолжался.
fun mergePages(first: TextFieldValue, second: TextFieldValue): TextFieldValue {
    val a = first.annotatedString.text
    val b = second.annotatedString.text
    val sep = if (a.isNotEmpty() && b.isNotEmpty()) "\n" else ""
    val shift = a.length + sep.length
    val spans = first.annotatedString.spanStyles +
        second.annotatedString.spanStyles.map {
            AnnotatedString.Range(it.item, it.start + shift, it.end + shift)
        }
    val merged = TextFieldValue(
        annotatedString = AnnotatedString(a + sep + b, mergeAdjacentSpans(spans)),
        selection = TextRange(shift)
    )
    return renumberKeepingStyles(merged)
}
