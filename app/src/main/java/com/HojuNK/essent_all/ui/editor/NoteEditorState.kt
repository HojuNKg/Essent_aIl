package com.HojuNK.essent_all.ui.editor

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import com.HojuNK.essent_all.ui.components.StructureType
import com.HojuNK.essent_all.ui.components.applyStructureToTextBlock

@Stable
class NoteEditorState {
    var blocks by mutableStateOf<List<NoteBlockItem>>(listOf(NoteBlockItem.TextBlock()))
        private set

    var focusedBlockIndex by mutableIntStateOf(0)

    var undoStack by mutableStateOf<List<List<NoteBlockItem>>>(emptyList())
        private set

    var redoStack by mutableStateOf<List<List<NoteBlockItem>>>(emptyList())
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    var activeColor by mutableStateOf(Color(0xFFFF3B30))
    var activeFontName by mutableStateOf("system")
    var currentSizeOffset by mutableIntStateOf(0)
    var activeStructureType by mutableStateOf(StructureType.BULLET)

    fun loadContent(content: String) {
        val parsed = parseNoteContentToBlocks(content)
        blocks = if (parsed.isNotEmpty()) parsed else listOf(NoteBlockItem.TextBlock())
        focusedBlockIndex = 0
        undoStack = emptyList()
        redoStack = emptyList()
    }

    fun buildContent(): String {
        return buildContentFromBlocks(blocks)
    }

    fun pushUndoState() {
        if (undoStack.lastOrNull() != blocks) {
            undoStack = (undoStack + listOf(blocks)).takeLast(50)
            redoStack = emptyList()
        }
    }

    fun undo() {
        if (canUndo) {
            val previous = undoStack.last()
            redoStack = (redoStack + listOf(blocks)).takeLast(50)
            undoStack = undoStack.dropLast(1)
            blocks = previous
        }
    }

    fun redo() {
        if (canRedo) {
            val next = redoStack.last()
            undoStack = (undoStack + listOf(blocks)).takeLast(50)
            redoStack = redoStack.dropLast(1)
            blocks = next
        }
    }

    fun updateTextBlock(index: Int, newTfv: TextFieldValue) {
        if (index !in blocks.indices) return
        val currentBlock = blocks[index] as? NoteBlockItem.TextBlock ?: return

        if (currentBlock.textFieldValue.text != newTfv.text) {
            pushUndoState()
        }

        val finalTfv = processTextChange(currentBlock.textFieldValue, newTfv)
        val mutable = blocks.toMutableList()
        mutable[index] = currentBlock.copy(textFieldValue = finalTfv)
        blocks = mutable
    }

    fun handleFormatAction(
        formatType: FormatType,
        colorValue: Color = Color.Unspecified,
        sizeOffset: Int = 0,
        fontFamilyValue: FontFamily? = null
    ) {
        pushUndoState()
        if (blocks.isEmpty()) {
            blocks = listOf(NoteBlockItem.TextBlock())
        }
        val mutable = blocks.toMutableList()
        val targetIdx = getSafeTargetBlockIndex(focusedBlockIndex, mutable)
        val textBlockIdx = targetIdx.takeIf { it in mutable.indices && mutable[it] is NoteBlockItem.TextBlock }
            ?: mutable.indexOfFirst { it is NoteBlockItem.TextBlock }

        if (textBlockIdx != -1) {
            val tb = mutable[textBlockIdx] as NoteBlockItem.TextBlock
            val tfv = tb.textFieldValue
            val newAnnotated = applyStyleToNotesString(
                current = tfv.annotatedString,
                selectionStart = tfv.selection.start,
                selectionEnd = tfv.selection.end,
                formatType = formatType,
                colorValue = colorValue,
                sizeOffset = sizeOffset,
                fontFamilyValue = fontFamilyValue
            )
            mutable[textBlockIdx] = tb.copy(textFieldValue = tfv.copy(annotatedString = newAnnotated))
            blocks = mutable
        }
    }

    fun handleStructureAction(type: StructureType) {
        pushUndoState()
        if (blocks.isEmpty()) {
            blocks = listOf(NoteBlockItem.TextBlock())
        }
        val mutable = blocks.toMutableList()
        val targetIdx = getSafeTargetBlockIndex(focusedBlockIndex, mutable)
        val textBlockIdx = targetIdx.takeIf { it in mutable.indices && mutable[it] is NoteBlockItem.TextBlock }
            ?: mutable.indexOfFirst { it is NoteBlockItem.TextBlock }

        if (textBlockIdx != -1) {
            val tb = mutable[textBlockIdx] as NoteBlockItem.TextBlock
            val newTfv = applyStructureToTextBlock(tb.textFieldValue, type)
            mutable[textBlockIdx] = tb.copy(textFieldValue = newTfv)
            blocks = mutable
        }
    }

    private fun focusedTextBlockIndex(): Int? {
        val target = getSafeTargetBlockIndex(focusedBlockIndex, blocks)
        if (target in blocks.indices && blocks[target] is NoteBlockItem.TextBlock) return target
        return blocks.indexOfFirst { it is NoteBlockItem.TextBlock }.takeIf { it >= 0 }
    }

    // Разрыв страницы: текущий текстовый блок делится по курсору (или выделению)
    fun breakPageAtFocus() {
        val idx = focusedTextBlockIndex() ?: return
        val tb = blocks[idx] as NoteBlockItem.TextBlock
        pushUndoState()
        val split = splitTextForPageBreak(tb.textFieldValue)
        val mutable = blocks.toMutableList()
        mutable[idx] = tb.copy(textFieldValue = split.before)
        mutable.add(idx + 1, NoteBlockItem.TextBlock(textFieldValue = split.after))
        blocks = mutable
        focusedBlockIndex = idx + 1
    }

    // Удаление страницы: удаляется текстовый блок вместе с текстом, картинки остаются
    fun deletePageAtFocus() {
        val idx = focusedTextBlockIndex() ?: return
        pushUndoState()
        val mutable = blocks.toMutableList()
        mutable.removeAt(idx)
        if (mutable.none { it is NoteBlockItem.TextBlock }) {
            mutable.add(0, NoteBlockItem.TextBlock())
        }
        blocks = mutable
        val prev = (idx - 1 downTo 0).firstOrNull { mutable[it] is NoteBlockItem.TextBlock }
        focusedBlockIndex = prev ?: mutable.indexOfFirst { it is NoteBlockItem.TextBlock }.coerceAtLeast(0)
    }

    fun mergeWithPageAbove(): PageActionResult = mergeWithNeighbor(up = true)

    fun mergeWithPageBelow(): PageActionResult = mergeWithNeighbor(up = false)

    private fun mergeWithNeighbor(up: Boolean): PageActionResult {
        val idx = focusedTextBlockIndex() ?: return PageActionResult.NOTHING_TO_MERGE
        val neighborIdx = if (up) idx - 1 else idx + 1
        if (neighborIdx !in blocks.indices || blocks[neighborIdx] !is NoteBlockItem.TextBlock) {
            return PageActionResult.NOTHING_TO_MERGE
        }
        val firstIdx = minOf(idx, neighborIdx)
        val first = blocks[firstIdx] as NoteBlockItem.TextBlock
        val second = blocks[firstIdx + 1] as NoteBlockItem.TextBlock
        pushUndoState()
        val mutable = blocks.toMutableList()
        mutable[firstIdx] = first.copy(
            textFieldValue = mergePages(first.textFieldValue, second.textFieldValue)
        )
        mutable.removeAt(firstIdx + 1)
        blocks = mutable
        focusedBlockIndex = firstIdx
        return PageActionResult.DONE
    }

    fun movePageUp(): PageActionResult = movePage(-1)

    fun movePageDown(): PageActionResult = movePage(1)

    private fun movePage(delta: Int): PageActionResult {
        val idx = focusedTextBlockIndex() ?: return PageActionResult.NOTHING_TO_MOVE
        val target = idx + delta
        if (target !in blocks.indices) return PageActionResult.NOTHING_TO_MOVE
        pushUndoState()
        val mutable = blocks.toMutableList()
        val tmp = mutable[idx]
        mutable[idx] = mutable[target]
        mutable[target] = tmp
        blocks = mutable
        focusedBlockIndex = target
        return PageActionResult.DONE
    }

    fun addPageAtEnd() {
        pushUndoState()
        val mutable = blocks.toMutableList()
        mutable.add(NoteBlockItem.TextBlock())
        blocks = mutable
        focusedBlockIndex = mutable.lastIndex
    }

    fun toggleCheckboxAtLine(blockIndex: Int, lineIndex: Int) {
        if (blockIndex !in blocks.indices) return
        val tb = blocks[blockIndex] as? NoteBlockItem.TextBlock ?: return

        val newTfv = com.HojuNK.essent_all.ui.editor.toggleCheckboxAtLine(tb.textFieldValue, lineIndex)
        if (newTfv !== tb.textFieldValue) {
            pushUndoState()
            val mutable = blocks.toMutableList()
            mutable[blockIndex] = tb.copy(textFieldValue = newTfv)
            blocks = mutable
        }
    }

    fun insertImageFromUri(context: Context, uri: Uri, targetIndex: Int = focusedBlockIndex, isClipboard: Boolean = false): String? {
        val path = copyUriToInternalStorage(context, uri, isClipboard = isClipboard) ?: return null
        insertImageFromPath(path, isThumbnail = false, targetIndex = targetIndex)
        return path
    }

    fun insertImageFromPath(path: String, isThumbnail: Boolean = false, targetIndex: Int = focusedBlockIndex) {
        if (path.isBlank()) return
        pushUndoState()
        val mutable = blocks.toMutableList()
        val targetBlock = mutable.getOrNull(targetIndex) as? NoteBlockItem.TextBlock

        if (targetBlock != null) {
            val text = targetBlock.textFieldValue.text
            val cursor = targetBlock.textFieldValue.selection.start.coerceIn(0, text.length)
            val beforeAnnotated = targetBlock.textFieldValue.annotatedString.subSequence(0, cursor)
            val afterAnnotated = targetBlock.textFieldValue.annotatedString.subSequence(cursor, targetBlock.textFieldValue.annotatedString.length)

            mutable[targetIndex] = targetBlock.copy(textFieldValue = TextFieldValue(annotatedString = beforeAnnotated))
            var insertAt = targetIndex + 1
            mutable.add(insertAt, NoteBlockItem.ImageBlock(path = path, isThumbnail = isThumbnail))
            if (afterAnnotated.isNotEmpty()) {
                insertAt++
                mutable.add(insertAt, NoteBlockItem.TextBlock(textFieldValue = TextFieldValue(annotatedString = afterAnnotated)))
            }
            blocks = mutable
            focusedBlockIndex = insertAt
        } else {
            val insertAt = (targetIndex + 1).coerceIn(0, mutable.size)
            mutable.add(insertAt, NoteBlockItem.ImageBlock(path = path, isThumbnail = isThumbnail))
            blocks = mutable
            focusedBlockIndex = insertAt
        }
    }

    fun removeBlock(index: Int) {
        if (index !in blocks.indices) return
        if (blocks.size <= 1) {
            pushUndoState()
            blocks = listOf(NoteBlockItem.TextBlock())
            focusedBlockIndex = 0
            return
        }

        pushUndoState()
        val mutable = blocks.toMutableList()
        mutable.removeAt(index)
        blocks = mutable
        focusedBlockIndex = (index - 1).coerceIn(0, (mutable.size - 1).coerceAtLeast(0))
    }

    fun toggleThumbnail(index: Int) {
        if (index !in blocks.indices) return
        val imgBlock = blocks[index] as? NoteBlockItem.ImageBlock ?: return

        pushUndoState()
        val mutable = blocks.toMutableList()
        mutable[index] = imgBlock.copy(isThumbnail = !imgBlock.isThumbnail)
        blocks = mutable
    }

    fun updateTextBlockSelection(index: Int, selection: TextRange) {
        if (index !in blocks.indices) return
        val currentBlock = blocks[index] as? NoteBlockItem.TextBlock ?: return
        // Keep selection local in text field value without forcing full list recomposition if text length is unchanged
        val mutable = blocks.toMutableList()
        mutable[index] = currentBlock.copy(textFieldValue = currentBlock.textFieldValue.copy(selection = selection))
        // We update the selection without modifying the text spans to avoid cursor jumps
        blocks = mutable
    }
}

@Composable
fun rememberNoteEditorState(key: Any? = null): NoteEditorState {
    return remember(key) { NoteEditorState() }
}
