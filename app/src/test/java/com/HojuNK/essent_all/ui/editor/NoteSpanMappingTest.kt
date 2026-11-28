package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteSpanMappingTest {

    private val bold = SpanStyle(fontWeight = FontWeight.Bold)

    private fun mapped(oldText: String, newText: String, start: Int, end: Int): List<Triple<Int, Int, String>> {
        val old = AnnotatedString(oldText, listOf(AnnotatedString.Range(bold, start, end)))
        return mapSpansThroughEdit(old, newText).map { Triple(it.start, it.end, newText.substring(it.start, it.end)) }
    }

    @Test
    fun insertionBeforeSpanShiftsSpan() {
        assertEquals(listOf(Triple(3, 5, "cd")), mapped("abcdef", "abXcdef", 2, 4))
    }

    @Test
    fun insertionAfterSpanDoesNotExtendIt() {
        assertEquals(listOf(Triple(2, 4, "cd")), mapped("abcdef", "abcdeXf", 2, 4))
    }

    @Test
    fun replacementInsideSpanKeepsSpanAroundNewWord() {
        assertEquals(listOf(Triple(1, 5, "bZde")), mapped("abcdef", "abZdef", 1, 5))
    }

    @Test
    fun deletionInsideSpanShrinksSpan() {
        assertEquals(listOf(Triple(1, 4, "bde")), mapped("abcdef", "abdef", 1, 5))
    }

    @Test
    fun deletionOfWholeSpanRemovesIt() {
        assertEquals(emptyList<Triple<Int, Int, String>>(), mapped("abcdef", "adef", 2, 3))
    }

    @Test
    fun numberingChangeKeepsStyleOnSameCharacter() {
        assertEquals(listOf(Triple(9, 10, "b")), mapped("1. a\n9. b", "1. a\n10. b", 8, 9))
    }
}
