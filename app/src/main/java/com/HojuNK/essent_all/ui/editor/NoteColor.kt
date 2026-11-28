package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import java.util.Locale

// Записывает цвет как #RRGGBB. Вызывать только для заданного цвета (не Color.Unspecified).
fun formatNoteColor(color: Color): String {
    return String.format(Locale.US, "#%06X", 0xFFFFFF and color.toArgb())
}

// Читает цвет из любого формата, который есть в сохранённых заметках.
// Возвращает null, если цвет не задан или прочитать нельзя.
fun parseNoteColor(raw: Any?): Color? {
    try {
        when (raw) {
            null -> return null
            is Number -> return colorFromLong(raw.toLong())
            is String -> {
                val s = raw.trim()
                if (s.isEmpty()) return null
                if (s.startsWith("#")) {
                    val hex = s.substring(1)
                    val value = hex.toLong(16)
                    return when (hex.length) {
                        6 -> Color((0xFF000000L or value).toInt())
                        8 -> Color(value.toInt())
                        else -> null
                    }
                }
                val asNumber = s.toLongOrNull() ?: return null
                return colorFromLong(asNumber)
            }
            else -> return null
        }
    } catch (e: Exception) {
        return null
    }
}

private fun colorFromLong(value: Long): Color? {
    val color = Color(value.toULong())
    return if (color == Color.Unspecified) null else color
}
