package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class NoteNumberingTest {

    @Test
    fun testDeleteSecondItemFromFive() {
        val textAfterDelete = "1. a\n3. c\n4. d\n5. e"
        val cOffsetInOld = textAfterDelete.indexOf('c')
        val spans = listOf(
            AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), cOffsetInOld, cOffsetInOld + 1)
        )
        val tfv = TextFieldValue(AnnotatedString(text = textAfterDelete, spanStyles = spans))

        val result = renumberKeepingStyles(tfv)

        val expectedText = "1. a\n2. c\n3. d\n4. e"
        assertEquals(expectedText, result.text)

        val cOffsetInNew = result.text.indexOf('c')
        assertEquals(1, result.annotatedString.spanStyles.size)
        assertEquals(cOffsetInNew, result.annotatedString.spanStyles[0].start)
        assertEquals(cOffsetInNew + 1, result.annotatedString.spanStyles[0].end)
    }

    @Test
    fun testDeleteSecondItemFromTenPreservesStyleOnTen() {
        val lines = listOf("1. a", "3. c", "4. d", "5. e", "6. f", "7. g", "8. h", "9. i", "10. j")
        val oldText = lines.joinToString("\n")
        val jOffsetInOld = oldText.indexOf('j')

        val spans = listOf(
            AnnotatedString.Range(SpanStyle(fontWeight = FontWeight.Bold), jOffsetInOld, jOffsetInOld + 1)
        )
        val tfv = TextFieldValue(
            annotatedString = AnnotatedString(text = oldText, spanStyles = spans),
            selection = TextRange(oldText.length)
        )

        val result = renumberKeepingStyles(tfv)

        val expectedLines = listOf("1. a", "2. c", "3. d", "4. e", "5. f", "6. g", "7. h", "8. i", "9. j")
        val expectedText = expectedLines.joinToString("\n")
        assertEquals(expectedText, result.text)

        val jOffsetInNew = result.text.indexOf('j')
        assertEquals(1, result.annotatedString.spanStyles.size)
        assertEquals(jOffsetInNew, result.annotatedString.spanStyles[0].start)
        assertEquals(jOffsetInNew + 1, result.annotatedString.spanStyles[0].end)
        assertEquals(expectedText.length, result.selection.start)
        assertEquals(expectedText.length, result.selection.end)
    }

    @Test
    fun testPlainTextBetweenListsBreaksNumbering() {
        val oldText = "1. a\nhello\n2. b"
        val tfv = TextFieldValue(AnnotatedString(oldText))

        val result = renumberKeepingStyles(tfv)

        val expectedText = "1. a\nhello\n1. b"
        assertEquals(expectedText, result.text)
    }

    @Test
    fun testTextWithoutNumbersReturnsSameObject() {
        val tfv = TextFieldValue(AnnotatedString("Привет мир\nВторая строка"))
        val result = renumberKeepingStyles(tfv)
        assertSame(tfv, result)
    }
}
