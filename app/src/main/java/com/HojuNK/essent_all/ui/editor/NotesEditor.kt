package com.HojuNK.essent_all.ui.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import com.HojuNK.essent_all.ClipboardConvertPreferences
import com.HojuNK.essent_all.ui.components.FontManager
import com.HojuNK.essent_all.ui.components.FontItem
import com.HojuNK.essent_all.ui.components.StructureType
import com.HojuNK.essent_all.ui.components.StructureSelectionBar
import com.HojuNK.essent_all.ui.components.handleEnterAndAutoStructure
import com.HojuNK.essent_all.ui.components.formatCheckboxesInAnnotatedString
import com.HojuNK.essent_all.ui.components.applyStructureToTextBlock
import com.HojuNK.essent_all.ui.components.isFormatFullyApplied
import com.HojuNK.essent_all.ui.components.isStructureActive
import androidx.core.content.res.ResourcesCompat
import androidx.compose.ui.text.font.Typeface
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.GetContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.HojuNK.essent_all.ClipboardHistoryManager
import com.HojuNK.essent_all.ClipboardItem
import com.HojuNK.essent_all.R
import com.HojuNK.essent_all.model.LocalOrientationLock
import com.HojuNK.essent_all.ui.components.ColorPaletteBar
import com.HojuNK.essent_all.ui.components.TypewriterTitle
import com.HojuNK.essent_all.ui.components.defaultColorPalette
import com.HojuNK.essent_all.ui.components.htmlToAnnotatedString
import com.HojuNK.essent_all.ui.components.preserveSpansOnTextChange
import com.HojuNK.essent_all.ui.components.RichAndroidTextField
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class FormatType {
    BOLD, ITALIC, UNDERLINE, COLOR, SIZE, FONT, CLEAR
}

fun getSafeTargetBlockIndex(focusedIndex: Int, blocks: List<NoteBlockItem>): Int {
    if (blocks.isEmpty()) return -1
    return focusedIndex.coerceIn(0, blocks.size - 1)
}

val NdotFontFamily = FontManager.getFontFamilyById("ndot55") ?: FontFamily.Monospace

@Composable
fun AdvancedColorPickerDialog(
    onDismiss: () -> Unit,
    onSelectColor: (Color) -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF1E1E1E),
            border = BorderStroke(1.dp, Color(0xFF444444)),
            modifier = Modifier.fillMaxWidth(0.95f).padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Палитра цветов",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF555555)),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.background(Color.Black).padding(2.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        // Grayscale row (16 steps from White to Black)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            val graySteps = 16
                            for (i in 0 until graySteps) {
                                val fraction = i / (graySteps - 1f)
                                val v = (255 * (1f - fraction)).toInt()
                                val color = Color(v, v, v)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(28.dp)
                                        .background(color)
                                        .clickable {
                                            onSelectColor(color)
                                            onDismiss()
                                        }
                                )
                            }
                        }

                        // Color grid: 8 rows x 16 columns
                        val rows = 8
                        val cols = 16
                        for (r in 0 until rows) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                for (c in 0 until cols) {
                                    val hue = (c.toFloat() / (cols - 1)) * 360f
                                    val sat = 0.85f - (r * 0.05f)
                                    val valo = 0.3f + (r * 0.09f)
                                    val color = Color.hsv(hue, sat.coerceIn(0.1f, 1f), valo.coerceIn(0.2f, 1f))
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(28.dp)
                                            .background(color)
                                            .clickable {
                                                onSelectColor(color)
                                                onDismiss()
                                            }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = onDismiss) {
                    Text("Закрыть", color = Color(0xFFD700), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SizeSliderBar(
    currentSizeOffset: Int,
    onSizeChanged: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF2C2C2C),
        border = BorderStroke(1.dp, Color(0xFF444444)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Размер: ${16 + currentSizeOffset}sp", color = Color.White, fontSize = 13.sp)
            IconButton(onClick = { onSizeChanged((currentSizeOffset - 5).coerceAtLeast(-6)) }) {
                Icon(Icons.Default.Remove, "Decrease", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Slider(
                value = currentSizeOffset.toFloat(),
                onValueChange = { onSizeChanged(it.toInt()) },
                valueRange = -6f..24f,
                steps = 5,
                colors = SliderDefaults.colors(thumbColor = Color(0xFFD700), activeTrackColor = Color(0xFFD700)),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onSizeChanged((currentSizeOffset + 5).coerceAtMost(24)) }) {
                Icon(Icons.Default.Add, "Increase", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun FontSelectionBar(
    activeFont: String,
    onSelectFont: (FontItem) -> Unit
) {
    val fonts = remember { FontManager.getAvailableFonts() }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF2C2C2C),
        border = BorderStroke(1.dp, Color(0xFF444444)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            fonts.forEach { fontItem ->
                FontOptionItem(
                    title = fontItem.displayName,
                    fontFamily = fontItem.fontFamily,
                    isSelected = (activeFont == fontItem.id) || (activeFont.isEmpty() && fontItem.id == "system"),
                    onClick = { onSelectFont(fontItem) }
                )
            }
        }
    }
}

fun applyFontToAnnotatedString(
    annotatedString: AnnotatedString,
    selectionStart: Int,
    selectionEnd: Int,
    fontFamily: FontFamily?
): AnnotatedString {
    val text = annotatedString.text
    if (text.isEmpty()) return annotatedString

    val startRaw = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val endRaw = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)

    val start = if (startRaw == endRaw) 0 else startRaw
    val end = if (startRaw == endRaw) text.length else endRaw

    if (start >= end) return annotatedString

    val existingSpans = annotatedString.spanStyles.toMutableList()
    val newSpans = mutableListOf<AnnotatedString.Range<SpanStyle>>()

    for (range in existingSpans) {
        val rStart = range.start
        val rEnd = range.end
        val style = range.item

        val noOverlap = rEnd <= start || rStart >= end
        if (noOverlap) {
            newSpans.add(range)
        } else {
            if (rStart < start) {
                newSpans.add(AnnotatedString.Range(style, rStart, start))
            }
            if (rEnd > end) {
                newSpans.add(AnnotatedString.Range(style, end, rEnd))
            }

            val overlapStart = maxOf(rStart, start)
            val overlapEnd = minOf(rEnd, end)
            val updatedStyle = style.copy(fontFamily = fontFamily)
            newSpans.add(AnnotatedString.Range(updatedStyle, overlapStart, overlapEnd))
        }
    }

    if (fontFamily != null) {
        val covered = mutableListOf<Pair<Int, Int>>()
        for (range in existingSpans) {
            val oStart = maxOf(range.start, start)
            val oEnd = minOf(range.end, end)
            if (oStart < oEnd) {
                covered.add(oStart to oEnd)
            }
        }
        covered.sortBy { it.first }

        var currentGapStart = start
        for ((cStart, cEnd) in covered) {
            if (cStart > currentGapStart) {
                newSpans.add(AnnotatedString.Range(SpanStyle(fontFamily = fontFamily), currentGapStart, cStart))
            }
            currentGapStart = maxOf(currentGapStart, cEnd)
        }
        if (currentGapStart < end) {
            newSpans.add(AnnotatedString.Range(SpanStyle(fontFamily = fontFamily), currentGapStart, end))
        }
    }

    return AnnotatedString(text = text, spanStyles = mergeAdjacentSpans(newSpans))
}

@Composable
fun FontOptionItem(
    title: String,
    fontFamily: FontFamily? = null,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) Color.White else Color(0xFF3B3B3B),
        modifier = Modifier.height(36.dp)
    ) {
        Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(
                text = title,
                fontFamily = fontFamily,
                color = if (isSelected) Color.Black else Color.White,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

fun isFormatActive(tfv: TextFieldValue, formatType: FormatType): Boolean {
    val annotated = tfv.annotatedString
    if (annotated.isEmpty()) return false
    val textLength = annotated.length
    val startRaw = minOf(tfv.selection.start, tfv.selection.end).coerceIn(0, textLength)
    val endRaw = maxOf(tfv.selection.start, tfv.selection.end).coerceIn(0, textLength)

    val start = if (startRaw == endRaw) 0 else startRaw
    val end = if (startRaw == endRaw) textLength else endRaw

    if (start >= end) return false

    val predicate: (SpanStyle) -> Boolean = when (formatType) {
        FormatType.BOLD -> { style -> style.fontWeight == FontWeight.Bold || (style.fontWeight?.weight ?: 400) >= 700 }
        FormatType.ITALIC -> { style -> style.fontStyle == FontStyle.Italic }
        FormatType.UNDERLINE -> { style -> style.textDecoration?.contains(TextDecoration.Underline) == true }
        FormatType.COLOR -> { style -> style.color != Color.Unspecified && style.color != Color.White }
        FormatType.SIZE -> { style -> style.fontSize != TextUnit.Unspecified }
        FormatType.FONT -> { style -> style.fontFamily != null }
        FormatType.CLEAR -> { _ -> false }
    }

    return isFormatFullyApplied(annotated.spanStyles, start, end, predicate)
}

fun isStructureActive(tfv: TextFieldValue): Boolean {
    val text = tfv.text
    val cursorPos = tfv.selection.start.coerceIn(0, text.length)
    val lines = text.split("\n")
    var charCount = 0
    val prefixRegex = Regex("""^([•\-\*]|\d+\.|\d+\)|☐|☑|\[\s*\]|\[x\])\s+""")
    for (line in lines) {
        val start = charCount
        val end = charCount + line.length
        charCount = end + 1
        if (cursorPos in start..end + 1) {
            return prefixRegex.containsMatchIn(line)
        }
    }
    return false
}

sealed interface NoteBlockItem {
    val id: String

    data class TextBlock(
        override val id: String = UUID.randomUUID().toString(),
        var textFieldValue: TextFieldValue = TextFieldValue("")
    ) : NoteBlockItem

    data class ImageBlock(
        override val id: String = UUID.randomUUID().toString(),
        val path: String,
        val isThumbnail: Boolean = false
    ) : NoteBlockItem
}

sealed interface NoteBlockRenderGroup {
    data class Single(val index: Int, val block: NoteBlockItem) : NoteBlockRenderGroup
    data class ThumbnailRow(val items: List<Pair<Int, NoteBlockItem.ImageBlock>>) : NoteBlockRenderGroup
}

fun groupBlocksForRendering(blocks: List<NoteBlockItem>): List<NoteBlockRenderGroup> {
    val result = mutableListOf<NoteBlockRenderGroup>()
    var currentThumbnails = mutableListOf<Pair<Int, NoteBlockItem.ImageBlock>>()

    blocks.forEachIndexed { index, block ->
        if (block is NoteBlockItem.ImageBlock && block.isThumbnail) {
            currentThumbnails.add(Pair(index, block))
            if (currentThumbnails.size == 5) {
                result.add(NoteBlockRenderGroup.ThumbnailRow(currentThumbnails.toList()))
                currentThumbnails = mutableListOf()
            }
        } else {
            if (currentThumbnails.isNotEmpty()) {
                result.add(NoteBlockRenderGroup.ThumbnailRow(currentThumbnails.toList()))
                currentThumbnails = mutableListOf()
            }
            result.add(NoteBlockRenderGroup.Single(index, block))
        }
    }

    if (currentThumbnails.isNotEmpty()) {
        result.add(NoteBlockRenderGroup.ThumbnailRow(currentThumbnails.toList()))
    }

    return result
}

fun saveBitmapToInternalStorage(context: Context, bitmap: Bitmap): String {
    val imagesDir = File(context.filesDir, "note_images")
    if (!imagesDir.exists()) imagesDir.mkdirs()
    val imageFile = File(imagesDir, "img_${UUID.randomUUID()}.png")
    FileOutputStream(imageFile).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
    }
    return imageFile.absolutePath
}

fun copyUriToInternalStorage(context: Context, uri: Uri, isClipboard: Boolean = false): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val imagesDir = File(context.filesDir, "note_images")
        if (!imagesDir.exists()) imagesDir.mkdirs()
        val uriStr = uri.toString().lowercase()
        val isClipUri = isClipboard || uriStr.contains("gboard") || uriStr.contains("keyboard") || uriStr.contains("clip") || uriStr.contains("inputmethod")
        val prefix = if (isClipUri) "clip_gboard_" else "gallery_img_"
        val imageFile = File(imagesDir, "${prefix}${UUID.randomUUID()}.png")
        FileOutputStream(imageFile).use { out ->
            inputStream.copyTo(out)
        }
        imageFile.absolutePath
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

fun annotatedStringToJson(annotatedString: AnnotatedString): String {
    val obj = JSONObject()
    obj.put("text", annotatedString.text)
    val spansArr = JSONArray()
    for (range in annotatedString.spanStyles) {
        val spanObj = JSONObject()
        spanObj.put("start", range.start)
        spanObj.put("end", range.end)
        val style = range.item
        if (style.fontWeight == FontWeight.Bold || (style.fontWeight?.weight ?: 400) >= 700) {
            spanObj.put("bold", true)
        }
        if (style.fontStyle == FontStyle.Italic) {
            spanObj.put("italic", true)
        }
        if (style.textDecoration?.contains(TextDecoration.Underline) == true) {
            spanObj.put("underline", true)
        }
        if (style.color != Color.Unspecified) {
            spanObj.put("color", formatNoteColor(style.color))
        }
        if (style.fontSize != TextUnit.Unspecified) {
            spanObj.put("fontSize", style.fontSize.value)
        }
        val fontId = FontManager.getFontIdByFamily(style.fontFamily)
        if (fontId.isNotEmpty() && fontId != "system") {
            spanObj.put("fontFamily", fontId)
        }
        spansArr.put(spanObj)
    }
    obj.put("spans", spansArr)
    return obj.toString()
}

fun jsonToAnnotatedString(jsonStr: String): AnnotatedString {
    if (jsonStr.isBlank()) return AnnotatedString("")
    return try {
        if (jsonStr.trim().startsWith("{") && jsonStr.trim().endsWith("}")) {
            val obj = JSONObject(jsonStr)
            val text = obj.optString("text", "")
            val spansArr = obj.optJSONArray("spans") ?: JSONArray()
            val spans = mutableListOf<AnnotatedString.Range<SpanStyle>>()

            for (i in 0 until spansArr.length()) {
                val spanObj = spansArr.getJSONObject(i)
                val start = spanObj.optInt("start", 0).coerceIn(0, text.length)
                val end = spanObj.optInt("end", 0).coerceIn(0, text.length)

                val isBold = spanObj.optBoolean("bold", false)
                val isItalic = spanObj.optBoolean("italic", false)
                val isUnderline = spanObj.optBoolean("underline", false)
                val fontSizeVal = spanObj.optDouble("fontSize", -1.0)
                val fontFamilyStr = spanObj.optString("fontFamily", "")

                if (start < end) {
                    var spanStyle = SpanStyle()
                    if (isBold) spanStyle = spanStyle.copy(fontWeight = FontWeight.Bold)
                    if (isItalic) spanStyle = spanStyle.copy(fontStyle = FontStyle.Italic)
                    if (isUnderline) spanStyle = spanStyle.copy(textDecoration = TextDecoration.Underline)
                    val parsedColor = parseNoteColor(spanObj.opt("color"))
                    if (parsedColor != null) {
                        spanStyle = spanStyle.copy(color = parsedColor)
                    }
                    if (fontSizeVal >= 0) {
                        spanStyle = spanStyle.copy(fontSize = fontSizeVal.toFloat().sp)
                    }
                    if (fontFamilyStr.isNotEmpty()) {
                        val fontFamily = FontManager.getFontFamilyById(fontFamilyStr)
                        if (fontFamily != null) {
                            spanStyle = spanStyle.copy(fontFamily = fontFamily)
                        }
                    }
                    spans.add(AnnotatedString.Range(spanStyle, start, end))
                }
            }
            AnnotatedString(text = text, spanStyles = spans)
        } else {
            htmlToAnnotatedString(jsonStr)
        }
    } catch (e: Exception) {
        htmlToAnnotatedString(jsonStr)
    }
}

fun mergeAdjacentSpans(spans: List<AnnotatedString.Range<SpanStyle>>): List<AnnotatedString.Range<SpanStyle>> {
    if (spans.size <= 1) return spans
    val sorted = spans.sortedBy { it.start }
    val merged = mutableListOf<AnnotatedString.Range<SpanStyle>>()
    var current = sorted[0]

    for (i in 1 until sorted.size) {
        val next = sorted[i]
        if (current.end == next.start && current.item == next.item) {
            current = AnnotatedString.Range(current.item, current.start, next.end)
        } else {
            merged.add(current)
            current = next
        }
    }
    merged.add(current)
    return merged
}

fun applyStyleToNotesString(
    current: AnnotatedString,
    selectionStart: Int,
    selectionEnd: Int,
    formatType: FormatType,
    colorValue: Color = Color.Unspecified,
    sizeOffset: Int = 0,
    fontFamilyValue: FontFamily? = null
): AnnotatedString {
    val text = current.text
    if (text.isEmpty()) return current

    val startRaw = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val endRaw = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
    val start = if (startRaw == endRaw) 0 else startRaw
    val end = if (startRaw == endRaw) text.length else endRaw

    if (start >= end) return current

    if (formatType == FormatType.FONT) {
        return applyFontToAnnotatedString(current, selectionStart, selectionEnd, fontFamilyValue)
    }

    val existingSpans = current.spanStyles.toMutableList()

    if (formatType == FormatType.CLEAR) {
        val lines = text.split("\n")
        val lineStarts = IntArray(lines.size)
        val lineEnds = IntArray(lines.size)
        var currPos = 0
        for (i in lines.indices) {
            lineStarts[i] = currPos
            lineEnds[i] = currPos + lines[i].length
            currPos = lineEnds[i] + 1
        }

        val prefixRegex = Regex("""^(•|-|\*|\d+\.|\d+\)|☐|☑|\[\s*\]|\[x\])\s+""")
        val newLines = lines.toMutableList()
        val affectedIndices = mutableListOf<Int>()
        for (i in lines.indices) {
            val lStart = lineStarts[i]
            val lEnd = lineEnds[i]
            val intersects = end > lStart && start <= lEnd
            if (intersects) {
                affectedIndices.add(i)
            }
        }

        for (idx in affectedIndices) {
            newLines[idx] = newLines[idx].replace(prefixRegex, "")
        }
        val cleanedText = newLines.joinToString("\n")

        val newSpans = mutableListOf<AnnotatedString.Range<SpanStyle>>()
        for (range in existingSpans) {
            if (range.end <= start || range.start >= end) {
                newSpans.add(range)
            } else {
                if (range.start < start) {
                    newSpans.add(AnnotatedString.Range(range.item, range.start, start))
                }
                if (range.end > end) {
                    newSpans.add(AnnotatedString.Range(range.item, end, range.end))
                }
            }
        }
        return AnnotatedString(text = cleanedText, spanStyles = mergeAdjacentSpans(newSpans))
    }

    val predicate: (SpanStyle) -> Boolean = when (formatType) {
        FormatType.BOLD -> { style -> style.fontWeight == FontWeight.Bold }
        FormatType.ITALIC -> { style -> style.fontStyle == FontStyle.Italic }
        FormatType.UNDERLINE -> { style -> style.textDecoration?.contains(TextDecoration.Underline) == true }
        FormatType.COLOR -> { style -> style.color == colorValue }
        FormatType.SIZE -> { style -> style.fontSize == (16 + sizeOffset).sp }
        FormatType.FONT -> { style -> style.fontFamily == fontFamilyValue }
        FormatType.CLEAR -> { _ -> false }
    }

    val isAlreadyApplied = isFormatFullyApplied(existingSpans, start, end, predicate)

    val newSpans = mutableListOf<AnnotatedString.Range<SpanStyle>>()

    for (range in existingSpans) {
        val rStart = range.start
        val rEnd = range.end
        val style = range.item

        val noOverlap = rEnd <= start || rStart >= end
        if (noOverlap) {
            newSpans.add(range)
        } else {
            if (rStart < start) {
                newSpans.add(AnnotatedString.Range(style, rStart, start))
            }
            if (rEnd > end) {
                newSpans.add(AnnotatedString.Range(style, end, rEnd))
            }

            val overlapStart = maxOf(rStart, start)
            val overlapEnd = minOf(rEnd, end)

            val modifiedStyle = when (formatType) {
                FormatType.BOLD -> if (isAlreadyApplied) style.copy(fontWeight = null) else style.copy(fontWeight = FontWeight.Bold)
                FormatType.ITALIC -> if (isAlreadyApplied) style.copy(fontStyle = null) else style.copy(fontStyle = FontStyle.Italic)
                FormatType.UNDERLINE -> if (isAlreadyApplied) style.copy(textDecoration = null) else style.copy(textDecoration = TextDecoration.Underline)
                FormatType.COLOR -> if (isAlreadyApplied) style.copy(color = Color.Unspecified) else style.copy(color = colorValue)
                FormatType.SIZE -> if (isAlreadyApplied) style.copy(fontSize = TextUnit.Unspecified) else style.copy(fontSize = (16 + sizeOffset).sp)
                FormatType.FONT -> if (isAlreadyApplied) style.copy(fontFamily = null) else style.copy(fontFamily = fontFamilyValue)
                FormatType.CLEAR -> SpanStyle()
            }

            if (hasAnyAttribute(modifiedStyle)) {
                newSpans.add(AnnotatedString.Range(modifiedStyle, overlapStart, overlapEnd))
            }
        }
    }

    if (!isAlreadyApplied && formatType != FormatType.CLEAR) {
        val targetStyle = when (formatType) {
            FormatType.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
            FormatType.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
            FormatType.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
            FormatType.COLOR -> if (colorValue != Color.Unspecified) SpanStyle(color = colorValue) else null
            FormatType.SIZE -> SpanStyle(fontSize = (16 + sizeOffset).sp)
            FormatType.FONT -> if (fontFamilyValue != null) SpanStyle(fontFamily = fontFamilyValue) else null
            FormatType.CLEAR -> null
        }

        if (targetStyle != null) {
            val covered = mutableListOf<Pair<Int, Int>>()
            for (range in existingSpans) {
                val oStart = maxOf(range.start, start)
                val oEnd = minOf(range.end, end)
                if (oStart < oEnd) {
                    covered.add(oStart to oEnd)
                }
            }
            covered.sortBy { it.first }

            var currentGapStart = start
            for ((cStart, cEnd) in covered) {
                if (cStart > currentGapStart) {
                    newSpans.add(AnnotatedString.Range(targetStyle, currentGapStart, cStart))
                }
                currentGapStart = maxOf(currentGapStart, cEnd)
            }
            if (currentGapStart < end) {
                newSpans.add(AnnotatedString.Range(targetStyle, currentGapStart, end))
            }
        }
    }

    return AnnotatedString(text = text, spanStyles = mergeAdjacentSpans(newSpans))
}

private fun hasAnyAttribute(style: SpanStyle): Boolean {
    return style.fontWeight != null || style.fontStyle != null || style.textDecoration != null || (style.color != Color.Unspecified) || style.fontSize != TextUnit.Unspecified || style.fontFamily != null
}

fun parseNoteContentToBlocks(content: String): List<NoteBlockItem> {
    val blocks = mutableListOf<NoteBlockItem>()
    if (content.trim().startsWith("{") && content.trim().endsWith("}")) {
        try {
            val rootObj = JSONObject(content)
            val blocksArr = rootObj.optJSONArray("blocks")
            if (blocksArr != null) {
                for (i in 0 until blocksArr.length()) {
                    val blockObj = blocksArr.getJSONObject(i)
                    val type = blockObj.optString("type", "text")
                    if (type == "image") {
                        val path = blockObj.optString("path", "")
                        val isThumb = blockObj.optBoolean("thumb", false)
                        if (path.isNotEmpty()) {
                            blocks.add(NoteBlockItem.ImageBlock(path = path, isThumbnail = isThumb))
                        }
                    } else {
                        val jsonStr = blockObj.optString("content", "")
                        val annotated = jsonToAnnotatedString(jsonStr)
                        blocks.add(NoteBlockItem.TextBlock(textFieldValue = TextFieldValue(annotatedString = annotated)))
                    }
                }
            }
        } catch (e: Exception) {}
    }

    if (blocks.isEmpty()) {
        val regex = Regex("""<img src="file://([^"]+)"(?:\s+data-thumb="(true|false)")?\s*/?>""")
        var lastIndex = 0
        regex.findAll(content).forEach { matchResult ->
            val textBefore = content.substring(lastIndex, matchResult.range.first)
            if (textBefore.isNotBlank()) {
                blocks.add(
                    NoteBlockItem.TextBlock(
                        textFieldValue = TextFieldValue(annotatedString = htmlToAnnotatedString(textBefore))
                    )
                )
            }
            val imgPath = matchResult.groupValues[1]
            val isThumb = matchResult.groupValues.getOrNull(2) == "true"
            if (imgPath.isNotEmpty()) {
                blocks.add(NoteBlockItem.ImageBlock(path = imgPath, isThumbnail = isThumb))
            }
            lastIndex = matchResult.range.last + 1
        }
        if (lastIndex < content.length) {
            val remainingText = content.substring(lastIndex)
            if (remainingText.isNotBlank()) {
                blocks.add(
                    NoteBlockItem.TextBlock(
                        textFieldValue = TextFieldValue(annotatedString = htmlToAnnotatedString(remainingText))
                    )
                )
            }
        }
        if (blocks.isEmpty()) {
            blocks.add(NoteBlockItem.TextBlock(textFieldValue = TextFieldValue(annotatedString = htmlToAnnotatedString(content))))
        }
    }
    return blocks
}

fun buildContentFromBlocks(blocks: List<NoteBlockItem>): String {
    val rootObj = JSONObject()
    val blocksArr = JSONArray()
    blocks.forEach { block ->
        val blockObj = JSONObject()
        when (block) {
            is NoteBlockItem.TextBlock -> {
                blockObj.put("type", "text")
                blockObj.put("content", annotatedStringToJson(block.textFieldValue.annotatedString))
            }
            is NoteBlockItem.ImageBlock -> {
                blockObj.put("type", "image")
                blockObj.put("path", block.path)
                blockObj.put("thumb", block.isThumbnail)
            }
        }
        blocksArr.put(blockObj)
    }
    rootObj.put("blocks", blocksArr)
    return rootObj.toString()
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NotesEditor(
    noteItem: ClipboardItem? = null,
    isCreatingNew: Boolean = noteItem == null,
    onBack: () -> Unit,
    onNoteSaved: (() -> Unit)? = null,
    onNoteSavedWithId: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    val setOrientationLock = LocalOrientationLock.current
    DisposableEffect(Unit) {
        setOrientationLock(true)
        onDispose {
            setOrientationLock(false)
        }
    }

    var isEditingMode by remember { mutableStateOf(isCreatingNew) }
    var activeNoteBlocks by remember { mutableStateOf<List<NoteBlockItem>>(listOf(NoteBlockItem.TextBlock())) }
    var focusedBlockIndex by remember { mutableIntStateOf(0) }
    var lastSelectedRange by remember { mutableStateOf(TextRange.Zero) }

    LaunchedEffect(noteItem, isCreatingNew) {
        if (noteItem != null) {
            activeNoteBlocks = parseNoteContentToBlocks(noteItem.content)
            focusedBlockIndex = 0
            isEditingMode = false
        } else if (isCreatingNew) {
            activeNoteBlocks = listOf(NoteBlockItem.TextBlock())
            focusedBlockIndex = 0
            isEditingMode = true
        }
    }

    LaunchedEffect(activeNoteBlocks) {
        if (!isCreatingNew && noteItem != null) {
            val finalContent = buildContentFromBlocks(activeNoteBlocks)
            if (finalContent.isNotBlank()) {
                val updated = noteItem.copy(content = finalContent)
                ClipboardHistoryManager.updateItem(context, updated)
            }
        }
    }

    var savedOriginalContent by remember(noteItem) { mutableStateOf(noteItem?.content ?: "") }
    var currentIsNote by remember(noteItem) { mutableStateOf(noteItem?.isNote ?: false) }
    var showConvertDialog by remember { mutableStateOf(false) }
    var pendingExitAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val useDark = com.HojuNK.essent_all.LocalUseDark.current
    val topBarBg = if (useDark) Color.Black else Color.White
    val textColor = if (useDark) Color.White else Color.Black
    val mutedColor = if (useDark) Color.Gray else Color.DarkGray
    val cardBg = if (useDark) Color(0xFF1A1A1A) else Color(0xFFF0F0F0)
    val borderColor = if (useDark) Color(0xFF333333) else Color.LightGray

    val yellowColor = Color(0xFFD700)
    val grayBorder = borderColor

    var activeColor by remember { mutableStateOf<Color>(Color(0xFFFF3B30)) }
    var showColorPalette by remember { mutableStateOf(false) }
    var showStructureMenu by remember { mutableStateOf(false) }
    var activeStructureType by remember { mutableStateOf(StructureType.BULLET) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var currentSizeOffset by remember { mutableIntStateOf(0) }
    var showFontMenu by remember { mutableStateOf(false) }
    var activeFontName by remember { mutableStateOf("system") }
    var showAdvancedColorPicker by remember { mutableStateOf(false) }
    var showAttachmentMenu by remember { mutableStateOf(false) }
    var showCanvasDialog by remember { mutableStateOf(false) }
    var zoomImagePath by remember { mutableStateOf<String?>(null) }
    var activeControlsBlockId by remember { mutableStateOf<String?>(null) }
    var fullScreenViewerIndex by remember { mutableIntStateOf(-1) }

    var undoStack by remember { mutableStateOf(listOf<List<NoteBlockItem>>()) }
    var redoStack by remember { mutableStateOf(listOf<List<NoteBlockItem>>()) }

    fun performFinalSave(convertIsNote: Boolean, onComplete: () -> Unit) {
        val finalContent = buildContentFromBlocks(activeNoteBlocks)
        if (finalContent.isNotBlank()) {
            savedOriginalContent = finalContent
            currentIsNote = convertIsNote
            if (noteItem != null) {
                val updated = noteItem.copy(
                    content = finalContent,
                    isNote = convertIsNote
                )
                ClipboardHistoryManager.updateItem(context, updated)
                onNoteSaved?.invoke()
            } else if (isCreatingNew) {
                val newId = ClipboardHistoryManager.addItemAndGetId(context, finalContent, "text", isNote = true)
                onNoteSavedWithId?.invoke(newId)
            }
            keyboardController?.hide()
            Toast.makeText(context, "Заметка сохранена", Toast.LENGTH_SHORT).show()
            isEditingMode = false
        }
        onComplete()
    }

    fun requestSaveAndExit(onComplete: () -> Unit) {
        if (!isEditingMode && !isCreatingNew) {
            onComplete()
            return
        }

        val currentContent = buildContentFromBlocks(activeNoteBlocks)
        val hasContentChanged = noteItem != null && currentContent != savedOriginalContent
        val isFromClipboard = noteItem != null && !currentIsNote

        if (isFromClipboard && hasContentChanged) {
            if (ClipboardConvertPreferences.getDontAsk(context)) {
                val shouldConvert = ClipboardConvertPreferences.getAlwaysConvert(context)
                performFinalSave(shouldConvert, onComplete)
            } else {
                pendingExitAction = onComplete
                showConvertDialog = true
            }
        } else {
            performFinalSave(currentIsNote, onComplete)
        }
    }

    val saveCurrentNote = {
        requestSaveAndExit(onComplete = {})
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = copyUriToInternalStorage(context, uri, isClipboard = false)
            if (savedPath != null) {
                activeNoteBlocks = activeNoteBlocks + NoteBlockItem.ImageBlock(path = savedPath)
                Toast.makeText(context, "Фото добавлено", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun pushUndoState() {
        undoStack = (undoStack + listOf(activeNoteBlocks)).takeLast(30)
        redoStack = emptyList()
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            val previous = undoStack.last()
            redoStack = (redoStack + listOf(activeNoteBlocks)).takeLast(30)
            undoStack = undoStack.dropLast(1)
            activeNoteBlocks = previous
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            val next = redoStack.last()
            undoStack = (undoStack + listOf(activeNoteBlocks)).takeLast(30)
            redoStack = redoStack.dropLast(1)
            activeNoteBlocks = next
        }
    }

    BackHandler(enabled = true) {
        if (zoomImagePath != null) {
            zoomImagePath = null
        } else if (showCanvasDialog) {
            showCanvasDialog = false
        } else if (showAttachmentMenu) {
            showAttachmentMenu = false
        } else if (isEditingMode) {
            requestSaveAndExit(onComplete = { isEditingMode = false })
        } else {
            onBack()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = topBarBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    val screenTitle = when {
                        isCreatingNew -> "Создаем заметку"
                        isEditingMode -> "Редактирование"
                        else -> "Заметка"
                    }
                    TypewriterTitle(targetText = screenTitle, animate = false)
                },
                modifier = Modifier
                    .drawBehind {
                        val blurHeight = 45.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(topBarBg, topBarBg.copy(alpha = 0.5f)),
                                startY = 0f,
                                endY = size.height
                            ),
                            size = size
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(topBarBg.copy(alpha = 0.5f), Color.Transparent),
                                startY = size.height,
                                endY = size.height + blurHeight
                            ),
                            topLeft = Offset(0f, size.height),
                            size = Size(size.width, blurHeight)
                        )
                    },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = Color.Transparent,
                    actionIconContentColor = textColor,
                    navigationIconContentColor = textColor,
                    titleContentColor = textColor
                ),
                navigationIcon = {
                    IconButton(onClick = {
                        if (zoomImagePath != null) {
                            zoomImagePath = null
                        } else if (showCanvasDialog) {
                            showCanvasDialog = false
                        } else if (showAttachmentMenu) {
                            showAttachmentMenu = false
                        } else if (isEditingMode) {
                            requestSaveAndExit(onComplete = { isEditingMode = false })
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = textColor)
                    }
                },
                actions = {
                    if (isEditingMode || isCreatingNew) {
                        IconButton(onClick = saveCurrentNote) {
                            Surface(
                                shape = CircleShape,
                                color = textColor,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Save Note",
                                        tint = cardBg,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    } else if (noteItem != null) {
                        IconButton(onClick = { isEditingMode = true }) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF333333),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Note",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (isEditingMode || isCreatingNew) {
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = Color(0xFF222222),
                    border = BorderStroke(1.dp, Color(0xFF333333)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    val activeTargetBlock = activeNoteBlocks.getOrNull(getSafeTargetBlockIndex(focusedBlockIndex, activeNoteBlocks))
                    val activeTfv = (activeTargetBlock as? NoteBlockItem.TextBlock)?.textFieldValue ?: TextFieldValue("")
                    val isColorActive = remember(activeTfv) { isFormatActive(activeTfv, FormatType.COLOR) }
                    val isItalicActive = remember(activeTfv) { isFormatActive(activeTfv, FormatType.ITALIC) }
                    val isBoldActive = remember(activeTfv) { isFormatActive(activeTfv, FormatType.BOLD) }
                    val isUnderlineActive = remember(activeTfv) { isFormatActive(activeTfv, FormatType.UNDERLINE) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        if (showAdvancedColorPicker) {
                            AdvancedColorPickerDialog(
                                onDismiss = { showAdvancedColorPicker = false },
                                onSelectColor = { color ->
                                    pushUndoState()
                                    activeColor = color
                                    val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                    val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                    if (targetBlock is NoteBlockItem.TextBlock) {
                                        val currentTfv = targetBlock.textFieldValue
                                        val newAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.COLOR, color)
                                        val mutable = activeNoteBlocks.toMutableList()
                                        mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = newAnnotated))
                                        activeNoteBlocks = mutable
                                    }
                                    showAdvancedColorPicker = false
                                    showColorPalette = false
                                }
                            )
                        }

                        if (showColorPalette) {
                            ColorPaletteBar(
                                palette = defaultColorPalette,
                                activeColor = activeColor,
                                onSelectColor = { paletteItem ->
                                    if (paletteItem.isClear) {
                                        pushUndoState()
                                        val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                        val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                        if (targetBlock is NoteBlockItem.TextBlock) {
                                            val currentTfv = targetBlock.textFieldValue
                                            val newAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.CLEAR, Color.Unspecified)
                                            val mutable = activeNoteBlocks.toMutableList()
                                            mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = newAnnotated))
                                            activeNoteBlocks = mutable
                                        }
                                        showColorPalette = false
                                    } else {
                                        pushUndoState()
                                        val newColor = paletteItem.color
                                        activeColor = newColor
                                        val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                        val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                        if (targetBlock is NoteBlockItem.TextBlock) {
                                            val currentTfv = targetBlock.textFieldValue
                                            val newAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.COLOR, newColor)
                                            val mutable = activeNoteBlocks.toMutableList()
                                            mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = newAnnotated))
                                            activeNoteBlocks = mutable
                                        }
                                        showColorPalette = false
                                    }
                                },
                                onOpenAdvancedPalette = {
                                    showAdvancedColorPicker = true
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (showStructureMenu) {
                            StructureSelectionBar(
                                activeType = activeStructureType,
                                onSelectType = { selectedType ->
                                    pushUndoState()
                                    activeStructureType = selectedType
                                    val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                    val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                    if (targetBlock is NoteBlockItem.TextBlock) {
                                        val currentTfv = targetBlock.textFieldValue
                                        val newTfv = applyStructureToTextBlock(currentTfv, selectedType, currentTfv.selection.start, currentTfv.selection.end)
                                        val mutable = activeNoteBlocks.toMutableList()
                                        mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = newTfv)
                                        activeNoteBlocks = mutable
                                    }
                                    showStructureMenu = false
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (showSizeMenu) {
                            SizeSliderBar(
                                currentSizeOffset = currentSizeOffset,
                                onSizeChanged = { newOffset ->
                                    pushUndoState()
                                    currentSizeOffset = newOffset
                                    val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                    val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                    if (targetBlock is NoteBlockItem.TextBlock) {
                                        val currentTfv = targetBlock.textFieldValue
                                        val newAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.SIZE, sizeOffset = newOffset)
                                        val mutable = activeNoteBlocks.toMutableList()
                                        mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = newAnnotated))
                                        activeNoteBlocks = mutable
                                    }
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (showFontMenu) {
                            FontSelectionBar(
                                activeFont = activeFontName,
                                onSelectFont = { fontItem ->
                                    pushUndoState()
                                    activeFontName = fontItem.id
                                    val fontFamily = fontItem.fontFamily
                                    val targetBlockIndex = getSafeTargetBlockIndex(focusedBlockIndex, activeNoteBlocks)
                                    if (targetBlockIndex >= 0) {
                                        val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                        if (targetBlock is NoteBlockItem.TextBlock) {
                                            val currentTfv = targetBlock.textFieldValue
                                            val newAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.FONT, fontFamilyValue = fontFamily)
                                            val mutable = activeNoteBlocks.toMutableList()
                                            mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = newAnnotated))
                                            activeNoteBlocks = mutable
                                        }
                                    }
                                    showFontMenu = false
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Кнопка + (Вложения)
                            Surface(
                                onClick = { showAttachmentMenu = true },
                                shape = CircleShape,
                                color = Color.White,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Add, "Attachment", tint = Color.Black, modifier = Modifier.size(26.dp))
                                }
                            }

                            Surface(
                                onClick = { undo() },
                                shape = CircleShape,
                                color = Color(0xFF333333),
                                enabled = undoStack.isNotEmpty(),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = if (undoStack.isNotEmpty()) Color.White else Color.Gray, modifier = Modifier.size(20.dp))
                                }
                            }
                            Surface(
                                onClick = { redo() },
                                shape = CircleShape,
                                color = Color(0xFF333333),
                                enabled = redoStack.isNotEmpty(),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.Redo, "Redo", tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray, modifier = Modifier.size(20.dp))
                                }
                            }
                            Surface(
                                modifier = Modifier.size(40.dp).combinedClickable(
                                    onClick = {
                                        pushUndoState()
                                        val colorToApply = if (activeColor == Color.Unspecified) Color(0xFFFF3B30) else activeColor
                                        val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                        val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                        if (targetBlock is NoteBlockItem.TextBlock) {
                                            val currentTfv = targetBlock.textFieldValue
                                            val newAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.COLOR, colorToApply)
                                            val mutable = activeNoteBlocks.toMutableList()
                                            mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = newAnnotated))
                                            activeNoteBlocks = mutable
                                        }
                                    },
                                    onLongClick = {
                                        showColorPalette = !showColorPalette
                                        showStructureMenu = false
                                    }
                                ),
                                shape = CircleShape,
                                color = if (isColorActive || showColorPalette) Color.White else Color(0xFF333333)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.FormatColorText, "Text Color", tint = if (isColorActive || showColorPalette) Color.Black else if (activeColor != Color.Unspecified) activeColor else Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Surface(
                                onClick = {
                                    pushUndoState()
                                    val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                    val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                    if (targetBlock is NoteBlockItem.TextBlock) {
                                        val currentTfv = targetBlock.textFieldValue
                                        val newAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.ITALIC)
                                        val mutable = activeNoteBlocks.toMutableList()
                                        mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = newAnnotated))
                                        activeNoteBlocks = mutable
                                    }
                                },
                                shape = CircleShape,
                                color = if (isItalicActive) Color.White else Color(0xFF333333),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.FormatItalic, "Italic", tint = if (isItalicActive) Color.Black else Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Surface(
                                onClick = {
                                    pushUndoState()
                                    val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                    val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                    if (targetBlock is NoteBlockItem.TextBlock) {
                                        val currentTfv = targetBlock.textFieldValue
                                        val newAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.BOLD)
                                        val mutable = activeNoteBlocks.toMutableList()
                                        mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = newAnnotated))
                                        activeNoteBlocks = mutable
                                    }
                                },
                                shape = CircleShape,
                                color = if (isBoldActive) Color.White else Color(0xFF333333),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.FormatBold, "Bold", tint = if (isBoldActive) Color.Black else Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Surface(
                                onClick = {
                                    pushUndoState()
                                    val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                    val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                    if (targetBlock is NoteBlockItem.TextBlock) {
                                        val currentTfv = targetBlock.textFieldValue
                                        val newAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.UNDERLINE)
                                        val mutable = activeNoteBlocks.toMutableList()
                                        mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = newAnnotated))
                                        activeNoteBlocks = mutable
                                    }
                                },
                                shape = CircleShape,
                                color = if (isUnderlineActive) Color.White else Color(0xFF333333),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.FormatUnderlined, "Underline", tint = if (isUnderlineActive) Color.Black else Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            // Кнопка Структурного форматирования (списки/маркеры/флажки)
                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .combinedClickable(
                                        onClick = {
                                            pushUndoState()
                                            val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                            val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                            if (targetBlock is NoteBlockItem.TextBlock) {
                                                val currentTfv = targetBlock.textFieldValue
                                                val newTfv = applyStructureToTextBlock(currentTfv, activeStructureType, currentTfv.selection.start, currentTfv.selection.end)
                                                val mutable = activeNoteBlocks.toMutableList()
                                                mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = newTfv)
                                                activeNoteBlocks = mutable
                                            }
                                        },
                                        onLongClick = {
                                            showStructureMenu = !showStructureMenu
                                            showColorPalette = false
                                        }
                                    ),
                                shape = CircleShape,
                                color = if (showStructureMenu) yellowColor else Color(0xFF333333)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when (activeStructureType) {
                                            StructureType.BULLET -> Icons.AutoMirrored.Filled.FormatListBulleted
                                            StructureType.NUMBER -> Icons.Default.FormatListNumbered
                                            StructureType.CHECKBOX -> Icons.Default.Checklist
                                        },
                                        contentDescription = "Structural Formatting",
                                        tint = if (showStructureMenu) Color.Black else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Size Button
                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .combinedClickable(
                                        onClick = {
                                            pushUndoState()
                                            showSizeMenu = !showSizeMenu
                                            showFontMenu = false
                                            showStructureMenu = false
                                            showColorPalette = false
                                        },
                                        onLongClick = {
                                            showSizeMenu = !showSizeMenu
                                            showFontMenu = false
                                            showStructureMenu = false
                                            showColorPalette = false
                                        }
                                    ),
                                shape = CircleShape,
                                color = if (showSizeMenu) yellowColor else Color(0xFF333333)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.FormatSize,
                                        contentDescription = "Text Size",
                                        tint = if (showSizeMenu) Color.Black else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Font Button
                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .combinedClickable(
                                        onClick = {
                                            pushUndoState()
                                            showFontMenu = !showFontMenu
                                            showSizeMenu = false
                                            showStructureMenu = false
                                            showColorPalette = false
                                        },
                                        onLongClick = {
                                            showFontMenu = !showFontMenu
                                            showSizeMenu = false
                                            showStructureMenu = false
                                            showColorPalette = false
                                        }
                                    ),
                                shape = CircleShape,
                                color = if (showFontMenu) yellowColor else Color(0xFF333333)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.TextFields,
                                        contentDescription = "Font Family",
                                        tint = if (showFontMenu) Color.Black else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // Кнопка Очистить формат (Ластик) - Последняя в списке
                            Surface(
                                onClick = {
                                    pushUndoState()
                                    val targetBlockIndex = focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1)
                                    val targetBlock = activeNoteBlocks.getOrNull(targetBlockIndex)
                                    if (targetBlock is NoteBlockItem.TextBlock) {
                                        val currentTfv = targetBlock.textFieldValue
                                        val cleanedAnnotated = applyStyleToNotesString(currentTfv.annotatedString, currentTfv.selection.start, currentTfv.selection.end, FormatType.CLEAR)
                                        val mutable = activeNoteBlocks.toMutableList()
                                        mutable[targetBlockIndex] = targetBlock.copy(textFieldValue = currentTfv.copy(annotatedString = cleanedAnnotated))
                                        activeNoteBlocks = mutable
                                        Toast.makeText(context, "Формат сброшен", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = CircleShape,
                                color = Color(0xFF333333),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.CleaningServices, "Clear Format", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        val topPadding = paddingValues.calculateTopPadding()
        val bottomPadding = paddingValues.calculateBottomPadding()

        val imeBottomPadding = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
        LaunchedEffect(focusedBlockIndex, imeBottomPadding > 0.dp) {
            if (isEditingMode && imeBottomPadding > 0.dp && activeNoteBlocks.isNotEmpty()) {
                delay(120)
                listState.animateScrollToItem(focusedBlockIndex.coerceIn(0, activeNoteBlocks.size - 1))
            }
        }

        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            val renderGroups = remember(activeNoteBlocks) { groupBlocksForRendering(activeNoteBlocks) }
            val allImageBlocks = remember(activeNoteBlocks) { activeNoteBlocks.filterIsInstance<NoteBlockItem.ImageBlock>() }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = topPadding + 16.dp,
                    bottom = bottomPadding + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(renderGroups.size, key = { gIdx ->
                    when (val group = renderGroups[gIdx]) {
                        is NoteBlockRenderGroup.Single -> group.block.id
                        is NoteBlockRenderGroup.ThumbnailRow -> group.items.firstOrNull()?.second?.id ?: gIdx.toString()
                    }
                }) { gIdx ->
                    when (val group = renderGroups[gIdx]) {
                        is NoteBlockRenderGroup.Single -> {
                            val idx = group.index
                            when (val block = group.block) {
                                is NoteBlockItem.TextBlock -> {
                                    RichAndroidTextField(
                                        textFieldValue = block.textFieldValue,
                                        onValueChange = { newTfv ->
                                            val finalTfv = processTextChange(block.textFieldValue, newTfv)
                                            val mutable = activeNoteBlocks.toMutableList()
                                            mutable[idx] = block.copy(textFieldValue = finalTfv)
                                            activeNoteBlocks = mutable
                                        },
                                        onSelectionChanged = { range ->
                                            lastSelectedRange = range
                                        },
                                        onFocused = {
                                            focusedBlockIndex = idx
                                            lastSelectedRange = block.textFieldValue.selection
                                        },
                                        readOnly = !isEditingMode,
                                        onImageReceived = { uri ->
                                            val path = copyUriToInternalStorage(context, uri, isClipboard = true)
                                            if (path != null) {
                                                val mutable = activeNoteBlocks.toMutableList()
                                                mutable.add(idx + 1, NoteBlockItem.ImageBlock(path = path))
                                                activeNoteBlocks = mutable
                                                Toast.makeText(context, "Фото вставлено из клавиатуры", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        onClick = {
                                            if (!isEditingMode) {
                                                isEditingMode = true
                                            }
                                        },
                                        onToggleCheckboxAtLine = { lineIdx ->
                                            pushUndoState()
                                            val newTfv = toggleCheckboxAtLine(block.textFieldValue, lineIdx)
                                            if (newTfv !== block.textFieldValue) {
                                                val mutable = activeNoteBlocks.toMutableList()
                                                mutable[idx] = block.copy(textFieldValue = newTfv)
                                                activeNoteBlocks = mutable
                                                val finalContent = buildContentFromBlocks(activeNoteBlocks)
                                                if (noteItem != null) {
                                                    ClipboardHistoryManager.updateItem(context, noteItem.copy(content = finalContent))
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        placeholder = "Введите текст области..."
                                    )
                                }
                                is NoteBlockItem.ImageBlock -> {
                                    val bitmap = remember(block.path) {
                                        try {
                                            BitmapFactory.decodeFile(block.path)
                                        } catch (e: Exception) {
                                            null
                                        }
                                    }
                                    val aspectRatio = if (bitmap != null && bitmap.height > 0) {
                                        bitmap.width.toFloat() / bitmap.height.toFloat()
                                    } else 1.77f

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(aspectRatio.coerceIn(0.5f, 3.0f))
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(Color(0xFF1A1A1A))
                                            .border(1.dp, grayBorder, RoundedCornerShape(24.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    if (activeControlsBlockId != null) {
                                                        activeControlsBlockId = null
                                                    } else {
                                                        val imgIdx = allImageBlocks.indexOfFirst { it.id == block.id }
                                                        if (imgIdx >= 0) fullScreenViewerIndex = imgIdx
                                                    }
                                                },
                                                onLongClick = {
                                                    if (isEditingMode) {
                                                        activeControlsBlockId = if (activeControlsBlockId == block.id) null else block.id
                                                    }
                                                }
                                            )
                                    ) {
                                        if (bitmap != null) {
                                            Image(
                                                bitmap = bitmap.asImageBitmap(),
                                                contentDescription = "Inserted Image",
                                                contentScale = ContentScale.FillWidth,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("Ошибка загрузки картинки", color = Color.Gray)
                                            }
                                        }

                                        if (isEditingMode && activeControlsBlockId == block.id) {
                                            Row(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp)
                                                    .background(Color.Black.copy(alpha = 0.85f), CircleShape)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (idx > 0) {
                                                    IconButton(
                                                        onClick = {
                                                            val mutable = activeNoteBlocks.toMutableList()
                                                            val item = mutable.removeAt(idx)
                                                            mutable.add(idx - 1, item)
                                                            activeNoteBlocks = mutable
                                                        },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = Color.White, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                if (idx < activeNoteBlocks.size - 1) {
                                                    IconButton(
                                                        onClick = {
                                                            val mutable = activeNoteBlocks.toMutableList()
                                                            val item = mutable.removeAt(idx)
                                                            mutable.add(idx + 1, item)
                                                            activeNoteBlocks = mutable
                                                        },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = Color.White, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                IconButton(
                                                    onClick = {
                                                        val mutable = activeNoteBlocks.toMutableList()
                                                        mutable[idx] = block.copy(isThumbnail = true)
                                                        activeNoteBlocks = mutable
                                                        activeControlsBlockId = null
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Default.CropSquare, contentDescription = "Thumbnail Size", tint = Color.White, modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = {
                                                        val mutable = activeNoteBlocks.toMutableList()
                                                        mutable.removeAt(idx)
                                                        activeNoteBlocks = mutable
                                                        activeControlsBlockId = null
                                                    },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Default.Delete, contentDescription = "Delete Image", tint = Color(0xFFFF5555), modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        is NoteBlockRenderGroup.ThumbnailRow -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                group.items.forEach { (idx, block) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFF1A1A1A))
                                            .border(1.dp, grayBorder, RoundedCornerShape(12.dp))
                                            .combinedClickable(
                                                onClick = {
                                                    if (activeControlsBlockId != null) {
                                                        activeControlsBlockId = null
                                                    } else {
                                                        val imgIdx = allImageBlocks.indexOfFirst { it.id == block.id }
                                                        if (imgIdx >= 0) fullScreenViewerIndex = imgIdx
                                                    }
                                                },
                                                onLongClick = {
                                                    if (isEditingMode) {
                                                        activeControlsBlockId = if (activeControlsBlockId == block.id) null else block.id
                                                    }
                                                }
                                            )
                                    ) {
                                        val bitmap = remember(block.path) {
                                            try { BitmapFactory.decodeFile(block.path) } catch (e: Exception) { null }
                                        }
                                        if (bitmap != null) {
                                            Image(
                                                bitmap = bitmap.asImageBitmap(),
                                                contentDescription = "Thumbnail Image",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                Text("?", color = Color.Gray)
                                            }
                                        }

                                        if (isEditingMode && activeControlsBlockId == block.id) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color.Black.copy(alpha = 0.85f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.SpaceEvenly
                                                ) {
                                                    Row {
                                                        if (idx > 0) {
                                                            IconButton(onClick = {
                                                                val mutable = activeNoteBlocks.toMutableList()
                                                                val item = mutable.removeAt(idx)
                                                                mutable.add(idx - 1, item)
                                                                activeNoteBlocks = mutable
                                                            }, modifier = Modifier.size(28.dp)) {
                                                                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                        if (idx < activeNoteBlocks.size - 1) {
                                                            IconButton(onClick = {
                                                                val mutable = activeNoteBlocks.toMutableList()
                                                                val item = mutable.removeAt(idx)
                                                                mutable.add(idx + 1, item)
                                                                activeNoteBlocks = mutable
                                                            }, modifier = Modifier.size(28.dp)) {
                                                                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                            }
                                                        }
                                                    }
                                                    Row {
                                                        IconButton(onClick = {
                                                            val mutable = activeNoteBlocks.toMutableList()
                                                            mutable[idx] = block.copy(isThumbnail = false)
                                                            activeNoteBlocks = mutable
                                                            activeControlsBlockId = null
                                                        }, modifier = Modifier.size(28.dp)) {
                                                            Icon(Icons.Default.AspectRatio, "Large", tint = Color.White, modifier = Modifier.size(16.dp))
                                                        }
                                                        IconButton(onClick = {
                                                            val mutable = activeNoteBlocks.toMutableList()
                                                            mutable.removeAt(idx)
                                                            activeNoteBlocks = mutable
                                                            activeControlsBlockId = null
                                                        }, modifier = Modifier.size(28.dp)) {
                                                            Icon(Icons.Default.Delete, "Delete", tint = Color(0xFFFF5555), modifier = Modifier.size(16.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                repeat(5 - group.items.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Всплывающее меню вложений
    if (showAttachmentMenu) {
        ModalBottomSheet(
            onDismissRequest = { showAttachmentMenu = false },
            containerColor = Color(0xFF1E1E1E),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Добавить вложение", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))

                ListItem(
                    headlineContent = { Text("Область", color = Color.White) },
                    leadingContent = { Icon(Icons.Default.CropSquare, contentDescription = null, tint = Color.White) },
                    modifier = Modifier.clickable {
                        showAttachmentMenu = false
                        activeNoteBlocks = activeNoteBlocks + NoteBlockItem.TextBlock()
                        Toast.makeText(context, "Текстовая область добавлена", Toast.LENGTH_SHORT).show()
                    }
                )
                ListItem(
                    headlineContent = { Text("Фото", color = Color.White) },
                    leadingContent = { Icon(Icons.Default.Image, contentDescription = null, tint = Color.White) },
                    modifier = Modifier.clickable {
                        showAttachmentMenu = false
                        photoPickerLauncher.launch("image/*")
                    }
                )
                ListItem(
                    headlineContent = { Text("Рисунок", color = Color.White) },
                    leadingContent = { Icon(Icons.Default.Brush, contentDescription = null, tint = Color.White) },
                    modifier = Modifier.clickable {
                        showAttachmentMenu = false
                        showCanvasDialog = true
                    }
                )
                ListItem(
                    headlineContent = { Text("Голосовое", color = Color.White) },
                    leadingContent = { Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White) },
                    modifier = Modifier.clickable {
                        showAttachmentMenu = false
                        Toast.makeText(context, "Функция в разработке", Toast.LENGTH_SHORT).show()
                    }
                )
                ListItem(
                    headlineContent = { Text("Файл", color = Color.White) },
                    leadingContent = { Icon(Icons.Default.AttachFile, contentDescription = null, tint = Color.White) },
                    modifier = Modifier.clickable {
                        showAttachmentMenu = false
                        Toast.makeText(context, "Функция в разработке", Toast.LENGTH_SHORT).show()
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Экран рисования (Холст)
    if (showCanvasDialog) {
        DrawingCanvasDialog(
            onDismiss = { showCanvasDialog = false },
            onSaveImage = { bitmap ->
                val savedPath = saveBitmapToInternalStorage(context, bitmap)
                activeNoteBlocks = activeNoteBlocks + NoteBlockItem.ImageBlock(path = savedPath)
                showCanvasDialog = false
                Toast.makeText(context, "Рисунок добавлен", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Полноэкранный просмотрщик изображений с пролистыванием и приближением
    if (fullScreenViewerIndex >= 0) {
        val allImages = activeNoteBlocks.filterIsInstance<NoteBlockItem.ImageBlock>()
        ImageZoomViewerDialog(
            imagePaths = allImages.map { it.path },
            initialIndex = fullScreenViewerIndex,
            onDismiss = { fullScreenViewerIndex = -1 }
        )
    }

    if (showConvertDialog) {
        ConvertClipboardNoteDialog(
            onDismiss = { showConvertDialog = false },
            onConfirm = { rememberChoice, convert ->
                showConvertDialog = false
                if (rememberChoice) {
                    ClipboardConvertPreferences.setPreference(context, dontAsk = true, convert = convert)
                }
                performFinalSave(convertIsNote = convert, onComplete = {
                    pendingExitAction?.invoke()
                    pendingExitAction = null
                })
            }
        )
    }
}

@Composable
fun ConvertClipboardNoteDialog(
    onDismiss: () -> Unit,
    onConfirm: (rememberChoice: Boolean, convert: Boolean) -> Unit
) {
    var dontAskAgain by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = Color(0xFF1A1A1A)) {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Перевод в заметки",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Сохранить и перевести текст из буфера обмена в заметки (влияет лишь на фильтры)",
                    color = Color.Gray,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(24.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { dontAskAgain = !dontAskAgain },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Checkbox(
                        checked = dontAskAgain,
                        onCheckedChange = { dontAskAgain = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = Color.White,
                            uncheckedColor = Color.Gray,
                            checkmarkColor = Color.Black
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Запомнить выбор и больше не спрашивать",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(Modifier.height(24.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { onConfirm(dontAskAgain, false) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray, contentColor = Color.White)
                    ) {
                        Text("Оставить")
                    }
                    Button(
                        onClick = { onConfirm(dontAskAgain, true) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black)
                    ) {
                        Text("Перевести", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

data class DrawPathData(
    val path: androidx.compose.ui.graphics.Path,
    val color: Color,
    val strokeWidth: Float,
    val isMarkerTool: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawingCanvasDialog(
    onDismiss: () -> Unit,
    onSaveImage: (Bitmap) -> Unit
) {
    var paths by remember { mutableStateOf(listOf<DrawPathData>()) }
    var redoStack by remember { mutableStateOf(listOf<DrawPathData>()) }

    var currentPath by remember { mutableStateOf<androidx.compose.ui.graphics.Path?>(null) }
    var currentColor by remember { mutableStateOf(Color.White) }
    var isMarkerTool by remember { mutableStateOf(false) }
    var strokeWidth by remember { mutableFloatStateOf(6f) }

    val colors = listOf(
        Color.White, Color(0xFFFFD700), Color(0xFFFF3B30),
        Color(0xFF34C759), Color(0xFF007AFF), Color(0xFFAF52DE)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        Scaffold(
            containerColor = Color.Black,
            topBar = {
                TopAppBar(
                    title = { Text("Холст", color = Color.White, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                if (paths.isNotEmpty()) {
                                    redoStack = (redoStack + paths.last()).takeLast(30)
                                    paths = paths.dropLast(1)
                                }
                            },
                            enabled = paths.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (paths.isNotEmpty()) Color.White else Color.Gray)
                        }

                        IconButton(
                            onClick = {
                                if (redoStack.isNotEmpty()) {
                                    val last = redoStack.last()
                                    paths = paths + last
                                    redoStack = redoStack.dropLast(1)
                                }
                            },
                            enabled = redoStack.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray)
                        }

                        Button(
                            onClick = {
                                val bitmap = Bitmap.createBitmap(1080, 1080, Bitmap.Config.ARGB_8888)
                                val canvas = android.graphics.Canvas(bitmap)
                                canvas.drawColor(android.graphics.Color.BLACK)

                                val paint = android.graphics.Paint().apply {
                                    isAntiAlias = true
                                    style = android.graphics.Paint.Style.STROKE
                                    strokeCap = android.graphics.Paint.Cap.ROUND
                                    strokeJoin = android.graphics.Paint.Join.ROUND
                                }

                                paths.forEach { pathData ->
                                    paint.color = pathData.color.toArgb()
                                    paint.strokeWidth = pathData.strokeWidth * 2.5f
                                    paint.alpha = if (pathData.isMarkerTool) 100 else 255
                                    canvas.drawPath(pathData.path.asAndroidPath(), paint)
                                }

                                onSaveImage(bitmap)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text("Добавить", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black)
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .background(Color(0xFF121212))
                        .border(1.dp, Color(0xFF333333))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val newPath = androidx.compose.ui.graphics.Path().apply {
                                        moveTo(offset.x, offset.y)
                                    }
                                    currentPath = newPath
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentPath?.lineTo(change.position.x, change.position.y)
                                },
                                onDragEnd = {
                                    currentPath?.let { p ->
                                        paths = paths + DrawPathData(
                                            path = p,
                                            color = currentColor,
                                            strokeWidth = strokeWidth,
                                            isMarkerTool = isMarkerTool
                                        )
                                        redoStack = emptyList()
                                    }
                                    currentPath = null
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        paths.forEach { pathData ->
                            drawPath(
                                path = pathData.path,
                                color = pathData.color.copy(alpha = if (pathData.isMarkerTool) 0.4f else 1f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = pathData.strokeWidth,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                                )
                            )
                        }
                        currentPath?.let { p ->
                            drawPath(
                                path = p,
                                color = currentColor.copy(alpha = if (isMarkerTool) 0.4f else 1f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = strokeWidth,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !isMarkerTool,
                            onClick = { isMarkerTool = false; strokeWidth = 6f },
                            label = { Text("Ручка") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                        )
                        FilterChip(
                            selected = isMarkerTool,
                            onClick = { isMarkerTool = true; strokeWidth = 22f },
                            label = { Text("Маркер") },
                            leadingIcon = { Icon(Icons.Default.Brush, contentDescription = null) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        colors.forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(if (currentColor == col) 2.dp else 0.dp, Color.Yellow, CircleShape)
                                    .clickable { currentColor = col }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImageZoomViewerDialog(
    imagePaths: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit
) {
    if (imagePaths.isEmpty()) {
        onDismiss()
        return
    }

    val startIndex = initialIndex.coerceIn(0, imagePaths.size - 1)
    val pagerState = rememberPagerState(initialPage = startIndex) { imagePaths.size }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .zIndex(10f),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${imagePaths.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val path = imagePaths.getOrNull(page) ?: ""
                var scale by remember(page) { mutableFloatStateOf(1f) }
                var offset by remember(page) { mutableStateOf(Offset.Zero) }

                val bitmap = remember(path) {
                    try {
                        BitmapFactory.decodeFile(path)
                    } catch (e: Exception) {
                        null
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Zoomed Image",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(scale > 1.05f) {
                                    if (scale > 1.05f) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            scale = (scale * zoom).coerceIn(1f, 5f)
                                            if (scale > 1f) {
                                                offset += pan
                                            } else {
                                                offset = Offset.Zero
                                            }
                                        }
                                    }
                                }
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                        )
                    } else {
                        Text("Не удалось загрузить изображение", color = Color.Gray)
                    }
                }
            }
        }
    }
}
