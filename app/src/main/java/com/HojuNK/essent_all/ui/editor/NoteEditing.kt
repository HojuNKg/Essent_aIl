package com.HojuNK.essent_all.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import com.HojuNK.essent_all.ui.components.formatCheckboxesInAnnotatedString
import com.HojuNK.essent_all.ui.components.handleEnterAndAutoStructure

fun processTextChange(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    val updatedTfv = preserveSpansOnTextChangeSafe(old.annotatedString, new)
    val structuredValue = handleEnterAndAutoStructure(old, updatedTfv)
    val renumbered = renumberKeepingStyles(structuredValue)
    return renumbered.copy(
        annotatedString = formatCheckboxesInAnnotatedString(renumbered.annotatedString)
    )
}

fun toggleCheckboxAtLine(tfv: TextFieldValue, lineIdx: Int): TextFieldValue {
    val text = tfv.text
    val lines = text.split("\n")
    if (lineIdx !in lines.indices) {
        return tfv
    }

    val line = lines[lineIdx]
    val newLine = when {
        line.startsWith("☐") -> line.replaceFirst("☐", "☑")
        line.startsWith("☑") -> line.replaceFirst("☑", "☐")
        else -> return tfv
    }

    val mutableLines = lines.toMutableList()
    mutableLines[lineIdx] = newLine
    val newText = mutableLines.joinToString("\n")

    return tfv.copy(
        annotatedString = AnnotatedString(
            text = newText,
            spanStyles = tfv.annotatedString.spanStyles,
            paragraphStyles = tfv.annotatedString.paragraphStyles
        )
    )
}
