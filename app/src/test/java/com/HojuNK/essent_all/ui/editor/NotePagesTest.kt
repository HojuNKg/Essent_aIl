package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class NotePagesTest {

    private val bold = SpanStyle(fontWeight = FontWeight.Bold)

    @Test
    fun breakInsideTextKeepsStylesOnTheirSide() {
        val tfv = TextFieldValue(
            AnnotatedString("abcdef", listOf(AnnotatedString.Range(bold, 2, 4))),
            selection = TextRange(3)
        )
        val split = splitTextForPageBreak(tfv)
        assertEquals("abc", split.before.text)
        assertEquals("def", split.after.text)
        assertEquals(listOf(2 to 3), split.before.annotatedString.spanStyles.map { it.start to it.end })
        assertEquals(listOf(0 to 1), split.after.annotatedString.spanStyles.map { it.start to it.end })
        assertEquals(TextRange(0), split.after.selection)
    }

    @Test
    fun breakAtLineEndDropsNewlineOnBothSides() {
        val split = splitTextForPageBreak(TextFieldValue("one\ntwo", selection = TextRange(3)))
        assertEquals("one", split.before.text)
        assertEquals("two", split.after.text)
    }

    @Test
    fun selectedFragmentIsRemovedByBreak() {
        val split = splitTextForPageBreak(TextFieldValue("abcdef", selection = TextRange(2, 4)))
        assertEquals("ab", split.before.text)
        assertEquals("ef", split.after.text)
    }

    @Test
    fun breakAtEndCreatesEmptyNextPage() {
        val split = splitTextForPageBreak(TextFieldValue("abc", selection = TextRange(3)))
        assertEquals("abc", split.before.text)
        assertEquals("", split.after.text)
    }

    @Test
    fun mergeKeepsStylesOfBothPages() {
        val a = TextFieldValue(AnnotatedString("ab", listOf(AnnotatedString.Range(bold, 0, 1))))
        val b = TextFieldValue(AnnotatedString("cd", listOf(AnnotatedString.Range(bold, 1, 2))))
        val m = mergePages(a, b)
        assertEquals("ab\ncd", m.text)
        assertEquals(
            listOf(0 to 1, 4 to 5),
            m.annotatedString.spanStyles.map { it.start to it.end }
        )
        assertEquals(TextRange(3), m.selection)
    }
}
