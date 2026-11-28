package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class NoteEditingTest {

    @Test
    fun testToggleCheckboxAtLineFirstLine() {
        val initialText = "☐ Перв строка\nВторая строка"
        val initialSpans = listOf(
            AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), 0, 3)
        )
        val tfv = TextFieldValue(AnnotatedString(text = initialText, spanStyles = initialSpans))

        val toggled = toggleCheckboxAtLine(tfv, 0)
        assertEquals("☑ Перв строка\nВторая строка", toggled.text)
        assertEquals(1, toggled.annotatedString.spanStyles.size)
        assertEquals(0, toggled.annotatedString.spanStyles[0].start)
        assertEquals(3, toggled.annotatedString.spanStyles[0].end)
        assertEquals(FontWeight.Bold, toggled.annotatedString.spanStyles[0].item.fontWeight)

        val toggledBack = toggleCheckboxAtLine(toggled, 0)
        assertEquals("☐ Перв строка\nВторая строка", toggledBack.text)
    }

    @Test
    fun testToggleCheckboxLineWithoutBoxReturnsSame() {
        val tfv = TextFieldValue(AnnotatedString("Обычный текст\nВторая строка"))
        val result = toggleCheckboxAtLine(tfv, 0)
        assertSame(tfv, result)
    }

    @Test
    fun testToggleCheckboxLineIndexOutOfBoundsReturnsSame() {
        val tfv = TextFieldValue(AnnotatedString("Первая\nВторая"))
        val result = toggleCheckboxAtLine(tfv, 5)
        assertSame(tfv, result)
    }
}
