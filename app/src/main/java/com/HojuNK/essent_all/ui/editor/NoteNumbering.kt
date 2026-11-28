package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

private data class ModifiedLineInfo(
    val lineStart: Int,
    val oldPrefixLen: Int,
    val newPrefixLen: Int
) {
    val delta: Int get() = newPrefixLen - oldPrefixLen
}

fun renumberKeepingStyles(tfv: TextFieldValue): TextFieldValue {
    val oldText = tfv.text
    val lines = oldText.split("\n")
    val numberRegex = Regex("""^[0-9]+\.\s+""")

    val newLines = mutableListOf<String>()
    val modifiedLines = mutableListOf<ModifiedLineInfo>()

    var numberCounter = 1
    var currOldOffset = 0
    var modifiedCount = 0

    for (line in lines) {
        val lineStart = currOldOffset
        val lineLen = line.length
        currOldOffset += lineLen + 1

        val match = numberRegex.find(line)
        if (match != null) {
            val oldPrefix = match.value
            val contentWithoutNumber = line.substring(oldPrefix.length)
            val newPrefix = "${numberCounter++}. "
            val newLine = newPrefix + contentWithoutNumber

            if (oldPrefix != newPrefix) {
                modifiedCount++
                modifiedLines.add(
                    ModifiedLineInfo(
                        lineStart = lineStart,
                        oldPrefixLen = oldPrefix.length,
                        newPrefixLen = newPrefix.length
                    )
                )
            }
            newLines.add(newLine)
        } else {
            numberCounter = 1
            newLines.add(line)
        }
    }

    if (modifiedCount == 0) {
        return tfv
    }

    val newText = newLines.joinToString("\n")

    fun mapOffset(old: Int): Int {
        val clampedOld = old.coerceIn(0, oldText.length)

        for (mod in modifiedLines) {
            if (clampedOld in mod.lineStart until (mod.lineStart + mod.oldPrefixLen)) {
                var deltaBefore = 0
                for (m in modifiedLines) {
                    if (m.lineStart < mod.lineStart) {
                        deltaBefore += m.delta
                    }
                }
                return mod.lineStart + deltaBefore
            }
        }

        var totalDelta = 0
        for (mod in modifiedLines) {
            if (mod.lineStart <= clampedOld) {
                totalDelta += mod.delta
            }
        }
        return (clampedOld + totalDelta).coerceIn(0, newText.length)
    }

    val oldSpans = tfv.annotatedString.spanStyles
    val newSpans = mutableListOf<AnnotatedString.Range<androidx.compose.ui.text.SpanStyle>>()
    for (range in oldSpans) {
        val startPrime = mapOffset(range.start)
        val endPrime = mapOffset(range.end)
        if (startPrime < endPrime) {
            newSpans.add(AnnotatedString.Range(range.item, startPrime, endPrime))
        }
    }

    val sel = tfv.selection
    val newSelection = TextRange(mapOffset(sel.start), mapOffset(sel.end))

    return TextFieldValue(
        annotatedString = AnnotatedString(text = newText, spanStyles = mergeAdjacentSpans(newSpans)),
        selection = newSelection
    )
}
