package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoteColorTest {

    @Test
    fun testFormatNoteColor() {
        assertEquals("#123456", formatNoteColor(Color(0xFF123456)))
    }

    @Test
    fun testParseNoteColorHex6() {
        assertEquals(Color(0xFFFF3B30) as Any, parseNoteColor("#FF3B30") as Any)
    }

    @Test
    fun testParseNoteColorHex8() {
        assertEquals(Color(0x80FF3B30) as Any, parseNoteColor("#80FF3B30") as Any)
    }

    @Test
    fun testFormatAndParseRoundTrip() {
        assertEquals(Color(0xFF123456) as Any, parseNoteColor(formatNoteColor(Color(0xFF123456))) as Any)
    }

    @Test
    fun testParseOldFormatNumber() {
        val c = Color(0xFFFF3B30)
        assertEquals(c as Any, parseNoteColor(c.value.toLong()) as Any)
    }

    @Test
    fun testParseOldFormatStringNumber() {
        val c = Color(0xFFFF3B30)
        assertEquals(c as Any, parseNoteColor(c.value.toLong().toString()) as Any)
    }

    @Test
    fun testParseUnspecifiedColorNumber() {
        assertNull(parseNoteColor(Color.Unspecified.value.toLong()))
    }

    @Test
    fun testParseInvalidNoteColors() {
        assertNull(parseNoteColor(null))
        assertNull(parseNoteColor(""))
        assertNull(parseNoteColor("red"))
        assertNull(parseNoteColor("#12"))
        assertNull(parseNoteColor("#GGGGGG"))
    }
}
