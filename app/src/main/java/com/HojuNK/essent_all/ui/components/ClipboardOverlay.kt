package com.HojuNK.essent_all.ui.components
import com.HojuNK.essent_all.ui.editor.*
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.text.Html
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.util.Log
import android.view.WindowManager
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import com.HojuNK.essent_all.ui.editor.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatClear
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SwapHoriz
import com.HojuNK.essent_all.ClipboardConvertPreferences
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.HojuNK.essent_all.ClipboardHistoryManager
import com.HojuNK.essent_all.ClipboardItem
import com.HojuNK.essent_all.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

val NdotFontFamily = try {
    val field = R.font::class.java.getField("ndot55")
    val resId = field.getInt(null)
    FontFamily(Font(resId))
} catch (e: Exception) {
    FontFamily.Monospace
}

enum class ClipboardOverlayState {
    MINIMAL,   // ~100.dp (only handle bar + bottom buttons)
    COLLAPSED, // ~320.dp (standard keyboard size)
    EXPANDED   // ~90% screen height
}

enum class NoteFilter(val title: String) {
    ALL("Все"),
    CLIPBOARD("Буфер"),
    NOTES("Заметки"),
    PINNED("Закрепленное"),
    UNPINNED("Незакрепленное"),
    FAVORITES("Избранное"),
    NOT_FAVORITES("Неизбранное"),
    WITH_PHOTO("С фото"),
    WITHOUT_PHOTO("Без фото"),
    LINKS("Ссылки"),
    FORMATTED("С форматированием"),
    PLAIN_TEXT("Чистый текст"),
    SHORT("Короткие"),
    LONG("Длинные")
}

val noteOppositePairs = listOf(
    Pair(NoteFilter.PINNED, NoteFilter.UNPINNED),
    Pair(NoteFilter.FAVORITES, NoteFilter.NOT_FAVORITES),
    Pair(NoteFilter.WITH_PHOTO, NoteFilter.WITHOUT_PHOTO),
    Pair(NoteFilter.SHORT, NoteFilter.LONG)
)

sealed class NoteFilterItem {
    data class Single(val filter: NoteFilter) : NoteFilterItem()
    data class PairItem(val first: NoteFilter, val second: NoteFilter) : NoteFilterItem()
}

val noteFilterItems = listOf(
    NoteFilterItem.Single(NoteFilter.ALL),
    NoteFilterItem.Single(NoteFilter.CLIPBOARD),
    NoteFilterItem.Single(NoteFilter.NOTES),
    NoteFilterItem.PairItem(NoteFilter.PINNED, NoteFilter.UNPINNED),
    NoteFilterItem.PairItem(NoteFilter.FAVORITES, NoteFilter.NOT_FAVORITES),
    NoteFilterItem.PairItem(NoteFilter.WITH_PHOTO, NoteFilter.WITHOUT_PHOTO),
    NoteFilterItem.PairItem(NoteFilter.SHORT, NoteFilter.LONG),
    NoteFilterItem.Single(NoteFilter.LINKS),
    NoteFilterItem.Single(NoteFilter.FORMATTED),
    NoteFilterItem.Single(NoteFilter.PLAIN_TEXT)
)

fun hasLink(text: String): Boolean {
    val urlRegex = Regex("""(https?://|www\.)\S+""", RegexOption.IGNORE_CASE)
    return urlRegex.containsMatchIn(text)
}

fun hasFormatting(text: String): Boolean {
    val formatRegex = Regex("""<[^>]+>|•|☐|☑|\[\s*\]|\[x\]|^\d+\.\s""", RegexOption.MULTILINE)
    return formatRegex.containsMatchIn(text)
}

fun stripHtmlAndStructures(text: String): String {
    if (text.trim().startsWith("{") && text.trim().endsWith("}")) {
        try {
            val rootObj = org.json.JSONObject(text)
            val blocksArr = rootObj.optJSONArray("blocks")
            if (blocksArr != null) {
                val sb = StringBuilder()
                for (i in 0 until blocksArr.length()) {
                    val blockObj = blocksArr.getJSONObject(i)
                    val type = blockObj.optString("type", "text")
                    if (type == "text") {
                        val jsonStr = blockObj.optString("content", "")
                        val plainText = try {
                            val obj = org.json.JSONObject(jsonStr)
                            obj.optString("text", "")
                        } catch (e: Exception) {
                            jsonStr.replace(Regex("""<[^>]+>"""), "")
                        }
                        if (plainText.isNotBlank()) {
                            if (sb.isNotEmpty()) sb.append("\n")
                            sb.append(plainText)
                        }
                    } else if (type == "image") {
                        if (sb.isNotEmpty()) sb.append("\n")
                        sb.append("[Изображение]")
                    }
                }
                return sb.toString()
            }
        } catch (e: Exception) {}
    }
    return text.replace(Regex("""<[^>]+>"""), "")
}

data class ColorPaletteItem(
    val name: String,
    val color: Color,
    val isClear: Boolean = false
)

val defaultColorPalette = listOf(
    ColorPaletteItem("Без цвета", Color.Unspecified, isClear = true),
    ColorPaletteItem("Белый", Color.White),
    ColorPaletteItem("Черный", Color.Black),
    ColorPaletteItem("Красный", Color(0xFFFF3B30)),
    ColorPaletteItem("Оранжевый", Color(0xFFFF9500)),
    ColorPaletteItem("Желтый", Color(0xFFFFCC00)),
    ColorPaletteItem("Зеленый", Color(0xFF34C759)),
    ColorPaletteItem("Голубой", Color(0xFF007AFF)),
    ColorPaletteItem("Фиолетовый", Color(0xFFAF52DE)),
    ColorPaletteItem("Розовый", Color(0xFFFF2D55))
)

fun htmlToAnnotatedString(html: String): AnnotatedString {
    if (html.isBlank()) return AnnotatedString("")
    if (html.trim().startsWith("{") && html.trim().endsWith("}")) {
        return try {
            val rootObj = JSONObject(html)
            val blocksArr = rootObj.optJSONArray("blocks")
            if (blocksArr != null) {
                val sb = StringBuilder()
                val spans = mutableListOf<AnnotatedString.Range<SpanStyle>>()
                for (i in 0 until blocksArr.length()) {
                    val blockObj = blocksArr.getJSONObject(i)
                    val type = blockObj.optString("type", "text")
                    if (type == "text") {
                        val jsonStr = blockObj.optString("content", "")
                        val annotated = jsonToAnnotatedString(jsonStr)
                        val startOffset = sb.length
                        sb.append(annotated.text)
                        for (span in annotated.spanStyles) {
                            spans.add(AnnotatedString.Range(span.item, span.start + startOffset, span.end + startOffset))
                        }
                        if (i < blocksArr.length() - 1) {
                            sb.append("\n")
                        }
                    } else if (type == "image") {
                        val startOffset = sb.length
                        sb.append("[Изображение]")
                        spans.add(AnnotatedString.Range(SpanStyle(color = Color.Gray, fontStyle = FontStyle.Italic), startOffset, sb.length))
                        if (i < blocksArr.length() - 1) {
                            sb.append("\n")
                        }
                    }
                }
                AnnotatedString(text = sb.toString(), spanStyles = spans)
            } else {
                jsonToAnnotatedString(html)
            }
        } catch (e: Exception) {
            jsonToAnnotatedString(html)
        }
    }
    return try {
        val spanned = if (html.contains("<") && html.contains(">")) {
            Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY)
        } else null
        if (spanned != null) {
            buildAnnotatedString {
                val rawText = spanned.toString()
                append(rawText)
                spanned.getSpans(0, spanned.length, Any::class.java).forEach { span ->
                    val start = spanned.getSpanStart(span).coerceIn(0, rawText.length)
                    val end = spanned.getSpanEnd(span).coerceIn(0, rawText.length)
                    if (start < end) {
                        when (span) {
                            is StyleSpan -> {
                                when (span.style) {
                                    Typeface.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, end)
                                    Typeface.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, end)
                                    Typeface.BOLD_ITALIC -> addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic), start, end)
                                }
                            }
                            is UnderlineSpan -> addStyle(SpanStyle(textDecoration = TextDecoration.Underline), start, end)
                            is ForegroundColorSpan -> addStyle(SpanStyle(color = Color(span.foregroundColor)), start, end)
                            is AbsoluteSizeSpan -> addStyle(SpanStyle(fontSize = span.size.sp), start, end)
                            is TypefaceSpan -> {
                                if (span.family == "monospace" || span.family == "ndot55") {
                                    addStyle(SpanStyle(fontFamily = NdotFontFamily), start, end)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            AnnotatedString(html)
        }
    } catch (e: Exception) {
        AnnotatedString(html)
    }
}



fun annotatedStringToHtml(annotatedString: AnnotatedString): String {
    val text = annotatedString.text
    if (text.isEmpty()) return ""
    if (annotatedString.spanStyles.isEmpty()) return text

    return try {
        val ssb = SpannableStringBuilder(text)
        for (range in annotatedString.spanStyles) {
            val start = range.start.coerceIn(0, text.length)
            val end = range.end.coerceIn(0, text.length)
            if (start >= end) continue
            val style = range.item

            if (style.fontWeight == FontWeight.Bold && style.fontStyle == FontStyle.Italic) {
                ssb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (style.fontWeight == FontWeight.Bold) {
                ssb.setSpan(StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            } else if (style.fontStyle == FontStyle.Italic) {
                ssb.setSpan(StyleSpan(Typeface.ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            if (style.textDecoration?.contains(TextDecoration.Underline) == true) {
                ssb.setSpan(UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            if (style.color != Color.Unspecified) {
                val colorInt = style.color.toArgb()
                ssb.setSpan(ForegroundColorSpan(colorInt), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            if (style.fontSize != TextUnit.Unspecified) {
                ssb.setSpan(AbsoluteSizeSpan(style.fontSize.value.toInt(), true), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            if (style.fontFamily == NdotFontFamily) {
                ssb.setSpan(TypefaceSpan("monospace"), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        val rawHtml = Html.toHtml(ssb)
        cleanHtml(rawHtml)
    } catch (e: Exception) {
        text
    }
}

private fun cleanHtml(html: String): String {
    var result = html.trim()
    if (result.startsWith("<p dir=\"ltr\">") && result.endsWith("</p>")) {
        result = result.substring("<p dir=\"ltr\">".length, result.length - "</p>".length).trim()
    } else if (result.startsWith("<p>") && result.endsWith("</p>")) {
        result = result.substring("<p>".length, result.length - "</p>".length).trim()
    }
    return result
}

@Composable
fun BlinkingCaretAtRect(rect: Rect) {
    val infiniteTransition = rememberInfiniteTransition(label = "caret_blink")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "caret_alpha"
    )
    val caretHeightDp = with(LocalDensity.current) { rect.height.toDp() }.coerceAtLeast(18.dp)

    Box(
        modifier = Modifier
            .offset { IntOffset(rect.left.toInt(), rect.top.toInt()) }
            .width(2.5.dp)
            .height(caretHeightDp)
            .graphicsLayer { this.alpha = alpha }
            .background(Color.White)
    )
}



sealed interface OverlayRenderGroup {
    data class Single(val index: Int, val block: NoteBlockItem) : OverlayRenderGroup
    data class ThumbnailRow(val items: List<Pair<Int, NoteBlockItem.ImageBlock>>) : OverlayRenderGroup
}

fun groupBlocksForOverlay(blocks: List<NoteBlockItem>): List<OverlayRenderGroup> {
    val result = mutableListOf<OverlayRenderGroup>()
    var currentThumbnails = mutableListOf<Pair<Int, NoteBlockItem.ImageBlock>>()

    for (i in blocks.indices) {
        val block = blocks[i]
        if (block is NoteBlockItem.ImageBlock && block.isThumbnail) {
            currentThumbnails.add(i to block)
            if (currentThumbnails.size == 4) {
                result.add(OverlayRenderGroup.ThumbnailRow(currentThumbnails.toList()))
                currentThumbnails = mutableListOf()
            }
        } else {
            if (currentThumbnails.isNotEmpty()) {
                result.add(OverlayRenderGroup.ThumbnailRow(currentThumbnails.toList()))
                currentThumbnails = mutableListOf()
            }
            result.add(OverlayRenderGroup.Single(i, block))
        }
    }
    if (currentThumbnails.isNotEmpty()) {
        result.add(OverlayRenderGroup.ThumbnailRow(currentThumbnails.toList()))
    }
    return result
}



@Composable
fun OverlayBlocksRenderer(
    itemId: String = "",
    content: String = "",
    blocksList: List<NoteBlockItem>? = null,
    modifier: Modifier = Modifier.fillMaxSize(),
    isEditing: Boolean = false,
    onBlocksChanged: (List<NoteBlockItem>) -> Unit = {},
    focusRequester: FocusRequester? = null,
    onTapTextToEdit: () -> Unit = {},
    onSelectionChanged: (TextRange) -> Unit = {},
    onFocusBlock: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val blocks = blocksList ?: parseNoteContentToBlocks(content)
    val renderGroups = groupBlocksForOverlay(blocks)

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(renderGroups.size) { gIdx ->
            when (val group = renderGroups[gIdx]) {
                is OverlayRenderGroup.Single -> {
                    val idx = group.index
                    val block = group.block
                    when (block) {
                        is NoteBlockItem.TextBlock -> {
                            RichAndroidTextField(
                                textFieldValue = block.textFieldValue,
                                onValueChange = { newTfv ->
                                    val finalTfv = processTextChange(block.textFieldValue, newTfv)
                                    val mutable = blocks.toMutableList()
                                    mutable[idx] = block.copy(textFieldValue = finalTfv)
                                    onBlocksChanged(mutable)
                                },
                                onSelectionChanged = { range ->
                                    onSelectionChanged(range)
                                },
                                onFocused = {
                                    onFocusBlock(idx)
                                    onSelectionChanged(block.textFieldValue.selection)
                                },
                                readOnly = !isEditing,
                                onImageReceived = { uri ->
                                    val path = copyUriToInternalStorage(context, uri, isClipboard = true)
                                    if (path != null) {
                                        val mutable = blocks.toMutableList()
                                        mutable.add(idx + 1, NoteBlockItem.ImageBlock(path = path))
                                        onBlocksChanged(mutable)
                                        Toast.makeText(context, "Фото вставлено из клавиатуры", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onClick = {
                                    if (!isEditing) {
                                        onTapTextToEdit()
                                    }
                                },
                                onToggleCheckboxAtLine = { lineIdx ->
                                    val newTfv = toggleCheckboxAtLine(block.textFieldValue, lineIdx)
                                    if (newTfv !== block.textFieldValue) {
                                        val mutable = blocks.toMutableList()
                                        mutable[idx] = block.copy(textFieldValue = newTfv)
                                        onBlocksChanged(mutable)
                                        val finalContent = buildContentFromBlocks(mutable)
                                        if (itemId.isNotEmpty()) {
                                            val historyItem = ClipboardHistoryManager.getHistory(context).find { it.id == itemId }
                                            if (historyItem != null) {
                                                val updated = historyItem.copy(content = finalContent)
                                                ClipboardHistoryManager.updateItem(context, updated)
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = "Введите текст записи..."
                            )
                        }
                        is NoteBlockItem.ImageBlock -> {
                            val bitmap = remember(block.path) {
                                try {
                                    android.graphics.BitmapFactory.decodeFile(block.path)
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
                                    .border(1.dp, Color(0xFF333333), RoundedCornerShape(24.dp))
                                    .clickable {
                                        onTapTextToEdit()
                                    }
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
                            }
                        }
                    }
                }
                is OverlayRenderGroup.ThumbnailRow -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        group.items.forEach { (_, block) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF1A1A1A))
                            ) {
                                val bitmap = remember(block.path) {
                                    try { android.graphics.BitmapFactory.decodeFile(block.path) } catch (e: Exception) { null }
                                }
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap.asImageBitmap(),
                                        contentDescription = "Thumbnail",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                        repeat(4 - group.items.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

fun preserveSpansOnTextChange(
    oldAnnotated: AnnotatedString,
    newTextValue: TextFieldValue
): TextFieldValue {
    val oldText = oldAnnotated.text
    val newText = newTextValue.text

    if (oldText == newText) {
        return newTextValue.copy(
            annotatedString = AnnotatedString(
                text = newText,
                spanStyles = oldAnnotated.spanStyles
            )
        )
    }

    val diff = newText.length - oldText.length
    val selStart = newTextValue.selection.start

    val newSpans = mutableListOf<AnnotatedString.Range<SpanStyle>>()
    for (range in oldAnnotated.spanStyles) {
        var start = range.start
        var end = range.end

        if (diff > 0) {
            val changePos = (selStart - diff).coerceAtLeast(0)
            if (changePos < start) {
                start += diff
                end += diff
            } else if (changePos in start until end) {
                end += diff
            }
        } else if (diff < 0) {
            val deletePos = selStart
            val deleteCount = -diff
            val deleteEnd = deletePos + deleteCount

            if (deleteEnd <= start) {
                start += diff
                end += diff
            } else if (deletePos >= end) {
                // deletion after span
            } else {
                if (deletePos <= start && deleteEnd >= end) {
                    continue
                }
                if (deletePos <= start) {
                    start = deletePos
                    end = (end + diff).coerceAtLeast(deletePos)
                } else if (deleteEnd >= end) {
                    end = deletePos
                } else {
                    end = (end + diff).coerceAtLeast(start)
                }
            }
        }

        val clampedStart = start.coerceIn(0, newText.length)
        val clampedEnd = end.coerceIn(clampedStart, newText.length)
        if (clampedStart < clampedEnd) {
            newSpans.add(AnnotatedString.Range(range.item, clampedStart, clampedEnd))
        }
    }

    return newTextValue.copy(
        annotatedString = AnnotatedString(
            text = newText,
            spanStyles = mergeAdjacentSpans(newSpans)
        )
    )
}



private fun formatTimestamp(timestamp: Long): String {
    return try {
        val sdf = SimpleDateFormat("d MMMM HH:mm", Locale.forLanguageTag("ru"))
        sdf.format(Date(timestamp))
    } catch (e: Exception) {
        ""
    }
}

private fun formatHeaderDate(timestamp: Long): String {
    val itemCal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val nowCal = Calendar.getInstance()

    val isToday = itemCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
            itemCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)

    if (isToday) return "Сегодня"

    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = itemCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            itemCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)

    if (isYesterday) return "Вчера"

    return try {
        val sdf = SimpleDateFormat("d MMMM", Locale.forLanguageTag("ru"))
        sdf.format(Date(timestamp))
    } catch (e: Exception) {
        ""
    }
}

private fun itemTimestamp(item: ClipboardItem): Long = item.timestamp

@Composable
internal fun ColorPaletteBar(
    palette: List<ColorPaletteItem>,
    activeColor: Color,
    onSelectColor: (ColorPaletteItem) -> Unit,
    onOpenAdvancedPalette: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF252525),
        border = BorderStroke(1.dp, Color(0xFF3B3B3B))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(palette) { item ->
                    Surface(
                        onClick = { onSelectColor(item) },
                        shape = CircleShape,
                        color = if (item.isClear) Color(0xFF333333) else item.color,
                        border = if (item.color == activeColor && !item.isClear) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, Color(0xFF555555)),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (item.isClear) {
                                Icon(
                                    imageVector = Icons.Filled.FormatClear,
                                    contentDescription = "Original",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (onOpenAdvancedPalette != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    onClick = onOpenAdvancedPalette,
                    shape = CircleShape,
                    color = Color(0xFF333333),
                    border = BorderStroke(1.dp, Color(0xFF555555)),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.FormatColorText,
                            contentDescription = "Advanced Palette",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClipboardOverlayContent(
    isScreenLocked: Boolean = false,
    activePackageName: String? = null,
    initialState: ClipboardOverlayState = ClipboardOverlayState.COLLAPSED,
    isFullScreen: Boolean = false,
    onDismiss: () -> Unit,
    onPasteItem: (String) -> Unit,
    onPinChanged: (Boolean) -> Unit = {},
    onHeightChanged: (Int) -> Unit = {},
    onKeyboardFocusRequested: (Boolean) -> Unit = {},
    onToggleCustomizableMode: (Boolean) -> Unit = {},
    onMoveOverlay: (Float, Float) -> Unit = { _, _ -> },
    onResizeCorner: (Float, Float, String) -> Unit = { _, _, _ -> },
    onSaveCustomLayout: () -> Unit = {},
    onResetCustomLayout: () -> Unit = {}
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    val scope = rememberCoroutineScope()
    val transitionProgress = remember { Animatable(0f) }

    var sessionCreatedIds by remember { mutableStateOf(setOf<String>()) }
    var isMinimizedToCircle by remember { mutableStateOf(false) }

    var selectedDetailItem by remember { mutableStateOf<ClipboardItem?>(null) }
    var isEditingDetail by remember { mutableStateOf(false) }

    var showOverlayConvertDialog by remember { mutableStateOf(false) }
    var pendingOverlayExitAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var originalOverlayContent by remember(selectedDetailItem) { mutableStateOf(selectedDetailItem?.content ?: "") }

    var isCreatingNewItem by remember { mutableStateOf(false) }

    var history by remember {
        mutableStateOf(
            try {
                ClipboardHistoryManager.getHistory(context)
            } catch (e: Exception) {
                emptyList()
            }
        )
    }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }

    LaunchedEffect(isScreenLocked) {
        if (isScreenLocked) {
            sessionCreatedIds = emptySet()
            selectedDetailItem = null
            isEditingDetail = false
            isCreatingNewItem = false
            isMinimizedToCircle = false
            scope.launch { transitionProgress.snapTo(0f) }
        }
    }

    var activeColor by remember { mutableStateOf<Color>(Color(0xFFFF3B30)) }
    var showColorPalette by remember { mutableStateOf(false) }
    var showSizeMenu by remember { mutableStateOf(false) }
    var showFontMenu by remember { mutableStateOf(false) }
    var showStructureMenu by remember { mutableStateOf(false) }
    var activeStructureType by remember { mutableStateOf(StructureType.BULLET) }
    var showSettingsMenu by remember { mutableStateOf(false) }
    var currentSizeOffset by remember { mutableIntStateOf(0) }
    var activeFontName by remember { mutableStateOf("system") }
    var undoStack by remember { mutableStateOf(listOf<List<NoteBlockItem>>()) }
    var redoStack by remember { mutableStateOf(listOf<List<NoteBlockItem>>()) }
    var lastSelectedRange by remember { mutableStateOf(TextRange.Zero) }
    var focusedBlockIndex by remember { mutableIntStateOf(0) }

    var currentBlocks by remember { mutableStateOf<List<NoteBlockItem>>(emptyList()) }

    fun performOverlayFinalSave(convertIsNote: Boolean, onComplete: () -> Unit) {
        if (selectedDetailItem != null) {
            val currentContent = buildContentFromBlocks(currentBlocks)
            if (currentContent.isNotBlank()) {
                val updatedItem = selectedDetailItem!!.copy(
                    content = currentContent,
                    isNote = convertIsNote
                )
                ClipboardHistoryManager.updateItem(context, updatedItem)
                history = ClipboardHistoryManager.getHistory(context)
                selectedDetailItem = updatedItem
                originalOverlayContent = currentContent
                isEditingDetail = false
            }
        }
        onComplete()
    }

    fun requestOverlaySaveAndExit(onComplete: () -> Unit) {
        if (!isEditingDetail || selectedDetailItem == null) {
            onComplete()
            return
        }

        val currentContent = buildContentFromBlocks(currentBlocks)
        val hasContentChanged = currentContent != originalOverlayContent
        val isFromClipboard = !selectedDetailItem!!.isNote

        if (isFromClipboard && hasContentChanged) {
            if (ClipboardConvertPreferences.getDontAsk(context)) {
                val shouldConvert = ClipboardConvertPreferences.getAlwaysConvert(context)
                performOverlayFinalSave(shouldConvert, onComplete)
            } else {
                pendingOverlayExitAction = onComplete
                showOverlayConvertDialog = true
            }
        } else {
            performOverlayFinalSave(selectedDetailItem!!.isNote, onComplete)
        }
    }

    LaunchedEffect(isEditingDetail, isCreatingNewItem, selectedDetailItem) {
        showColorPalette = false
        showSizeMenu = false
        showFontMenu = false
        focusedBlockIndex = 0
        if (isEditingDetail && selectedDetailItem != null) {
            currentBlocks = parseNoteContentToBlocks(selectedDetailItem!!.content)
        } else if (isCreatingNewItem) {
            currentBlocks = listOf(NoteBlockItem.TextBlock())
        }
    }

    fun pushUndoState() {
        if (undoStack.lastOrNull() != currentBlocks) {
            undoStack = (undoStack + listOf(currentBlocks)).takeLast(30)
            redoStack = emptyList()
        }
    }

    fun handleFormatAction(
        formatType: FormatType,
        colorValue: Color = Color.Unspecified,
        sizeOffset: Int = 0,
        fontFamilyValue: FontFamily? = null
    ) {
        pushUndoState()
        if (isEditingDetail || isCreatingNewItem) {
            if (currentBlocks.isEmpty()) {
                currentBlocks = listOf(NoteBlockItem.TextBlock())
            }
            val mutableBlocks = currentBlocks.toMutableList()
            val textBlockIdx = focusedBlockIndex.takeIf { it in mutableBlocks.indices && mutableBlocks[it] is NoteBlockItem.TextBlock }
                ?: mutableBlocks.indexOfFirst { it is NoteBlockItem.TextBlock }
            if (textBlockIdx != -1) {
                val tb = mutableBlocks[textBlockIdx] as NoteBlockItem.TextBlock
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
                mutableBlocks[textBlockIdx] = tb.copy(textFieldValue = tfv.copy(annotatedString = newAnnotated))
                currentBlocks = mutableBlocks
            }
        }
    }

    fun undo() {
        if (undoStack.isNotEmpty()) {
            val previous = undoStack.last()
            redoStack = (redoStack + listOf(currentBlocks)).takeLast(30)
            undoStack = undoStack.dropLast(1)
            currentBlocks = previous
        }
    }

    fun redo() {
        if (redoStack.isNotEmpty()) {
            val next = redoStack.last()
            undoStack = (undoStack + listOf(currentBlocks)).takeLast(30)
            redoStack = redoStack.dropLast(1)
            currentBlocks = next
        }
    }

    LaunchedEffect(isEditingDetail, isCreatingNewItem, selectedDetailItem) {
        showColorPalette = false
        undoStack = emptyList()
        redoStack = emptyList()
    }

    var isCustomizableMode by remember { mutableStateOf(false) }
    var isCornerResizeActive by remember { mutableStateOf(false) }

    val focusRequester = remember { FocusRequester() }

    var expandedMenuItemId by remember { mutableStateOf<String?>(null) }
    var overlayState by remember { mutableStateOf(if (isFullScreen) ClipboardOverlayState.EXPANDED else initialState) }

    LaunchedEffect(isEditingDetail, isCreatingNewItem) {
        if (isEditingDetail || isCreatingNewItem) {
            overlayState = ClipboardOverlayState.EXPANDED
        }
        kotlinx.coroutines.delay(50)
        onKeyboardFocusRequested(isEditingDetail || isCreatingNewItem)
    }

    var selectedFilters by remember { mutableStateOf(setOf<NoteFilter>()) }
    var visible by remember { mutableStateOf(false) }

    var isDragging by remember { mutableStateOf(false) }
    var dragHeightPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        visible = true
    }

    LaunchedEffect(selectedFilters, searchQuery, isSearchActive, selectedDetailItem, isCreatingNewItem, isCustomizableMode, showSettingsMenu) {
        expandedMenuItemId = null
    }

    val backDispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    if (backDispatcherOwner != null) {
        val isBackActive = isSearchActive || selectedDetailItem != null || isCreatingNewItem || isCustomizableMode || isMinimizedToCircle || showSettingsMenu || showOverlayConvertDialog
        BackHandler(enabled = isBackActive) {
            if (showOverlayConvertDialog) {
                showOverlayConvertDialog = false
            } else if (showSettingsMenu) {
                showSettingsMenu = false
            } else if (isMinimizedToCircle) {
                isMinimizedToCircle = false
            } else if (isCustomizableMode) {
                isCustomizableMode = false
                isCornerResizeActive = false
            } else if (isEditingDetail) {
                requestOverlaySaveAndExit(onComplete = { isEditingDetail = false })
            } else if (selectedDetailItem != null) {
                selectedDetailItem = null
            } else if (isCreatingNewItem) {
                isCreatingNewItem = false
            } else if (isSearchActive) {
                isSearchActive = false
                searchQuery = ""
            }
        }
    }

    val yellowColor = Color(0xFFD700)
    val darkBg = Color(0xFF1A1A1A)
    val grayBorder = Color(0xFF444444)

    val screenHeight = configuration.screenHeightDp.dp
    val minimalHeight = 100.dp
    val collapsedHeight = 320.dp
    val expandedHeight = screenHeight * 0.90f

    val minimalPx = with(density) { minimalHeight.toPx() }
    val collapsedPx = with(density) { collapsedHeight.toPx() }
    val expandedPx = with(density) { expandedHeight.toPx() }

    val targetHeightDp = when (overlayState) {
        ClipboardOverlayState.MINIMAL -> minimalHeight
        ClipboardOverlayState.COLLAPSED -> collapsedHeight
        ClipboardOverlayState.EXPANDED -> expandedHeight
    }

    val animatedHeightDp by animateDpAsState(
        targetValue = targetHeightDp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "clipboard_height"
    )

    val currentDisplayHeight = if (isDragging) with(density) { dragHeightPx.toDp() } else animatedHeightDp
    val isCompactMode = currentDisplayHeight < 200.dp
    val totalHeightPx = with(density) { (currentDisplayHeight + 36.dp).toPx() }.toInt()

    LaunchedEffect(totalHeightPx, isMinimizedToCircle) {
        if (!isCustomizableMode && !isMinimizedToCircle) {
            onHeightChanged(totalHeightPx)
        } else if (isMinimizedToCircle) {
            onHeightChanged(100)
        }
    }

    val currentTime = System.currentTimeMillis()
    val displayItems = remember(history, isScreenLocked, sessionCreatedIds) {
        if (isScreenLocked) {
            history.filter { it.id in sessionCreatedIds }
        } else {
            history
        }
    }

    val filteredItems = remember(displayItems, selectedFilters, searchQuery) {
        var items = displayItems

        if (selectedFilters.isNotEmpty()) {
            val additiveFilters = selectedFilters.filter { filter ->
                noteOppositePairs.none { it.first == filter || it.second == filter } && filter != NoteFilter.ALL
            }
            val activeOppositePairs = noteOppositePairs.filter { pair ->
                selectedFilters.contains(pair.first) || selectedFilters.contains(pair.second)
            }

            items = items.filter { item ->
                val matchesAdditive = additiveFilters.isEmpty() || additiveFilters.any { filter ->
                    when (filter) {
                        NoteFilter.CLIPBOARD -> !item.isNote
                        NoteFilter.NOTES -> item.isNote
                        NoteFilter.LINKS -> hasLink(item.content)
                        NoteFilter.FORMATTED -> hasFormatting(item.content)
                        NoteFilter.PLAIN_TEXT -> !hasFormatting(item.content)
                        else -> false
                    }
                }

                val matchesOpposite = activeOppositePairs.all { pair ->
                    val (a, b) = pair
                    if (selectedFilters.contains(a)) {
                        when (a) {
                            NoteFilter.PINNED -> item.isFixed
                            NoteFilter.FAVORITES -> item.isPinned
                            NoteFilter.WITH_PHOTO -> extractCardImageInfo(item).isImage
                            NoteFilter.SHORT -> stripHtmlAndStructures(item.content).lines().filter { l -> l.isNotBlank() }.size <= 5
                            else -> true
                        }
                    } else if (selectedFilters.contains(b)) {
                        when (b) {
                            NoteFilter.UNPINNED -> !item.isFixed
                            NoteFilter.NOT_FAVORITES -> !item.isPinned
                            NoteFilter.WITHOUT_PHOTO -> !extractCardImageInfo(item).isImage
                            NoteFilter.LONG -> stripHtmlAndStructures(item.content).lines().filter { l -> l.isNotBlank() }.size > 5
                            else -> true
                        }
                    } else {
                        true
                    }
                }

                if (additiveFilters.isNotEmpty()) {
                    matchesAdditive && matchesOpposite
                } else {
                    matchesOpposite
                }
            }
        }

        if (searchQuery.isNotBlank()) {
            items = items.filter {
                it.content.contains(searchQuery, ignoreCase = true) ||
                extractCardImageInfo(it).title.contains(searchQuery, ignoreCase = true)
            }
        }

        items
    }

    val groupedItems = remember(filteredItems) {
        filteredItems.groupBy { formatHeaderDate(it.timestamp) }
    }

    val isEditingOrCreating = isEditingDetail || isCreatingNewItem

    if (isMinimizedToCircle) {
        val configuration = LocalConfiguration.current
        val density = LocalDensity.current
        val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
        val screenHeightPx = with(density) { configuration.screenHeightDp.dp.toPx() }

        var bubbleOffsetX by remember { mutableFloatStateOf((screenWidthPx - 80f).coerceAtLeast(16f)) }
        var bubbleOffsetY by remember { mutableFloatStateOf((screenHeightPx * 0.35f).coerceIn(100f, (screenHeightPx - 120f).coerceAtLeast(100f))) }

        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            Surface(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            bubbleOffsetX.toInt().coerceIn(0, (screenWidthPx - 56f).toInt().coerceAtLeast(0)),
                            bubbleOffsetY.toInt().coerceIn(0, (screenHeightPx - 56f).toInt().coerceAtLeast(0))
                        )
                    }
                    .size(56.dp)
                    .shadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(0xFF1A1A1A))
                    .border(2.dp, Color(0xFFD700), CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = {
                                bubbleOffsetX = if (bubbleOffsetX < screenWidthPx / 2f) 16f else (screenWidthPx - 72f).coerceAtLeast(16f)
                                bubbleOffsetY = bubbleOffsetY.coerceIn(0f, screenHeightPx - 56f)
                            }
                        ) { change, dragAmount ->
                            change.consume()
                            bubbleOffsetX = (bubbleOffsetX + dragAmount.x).coerceIn(0f, screenWidthPx - 56f)
                            bubbleOffsetY = (bubbleOffsetY + dragAmount.y).coerceIn(0f, screenHeightPx - 56f)
                        }
                    }
                    .clickable {
                        scope.launch {
                            isMinimizedToCircle = false
                            transitionProgress.snapTo(1f)
                            transitionProgress.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            )
                            overlayState = ClipboardOverlayState.COLLAPSED
                        }
                    },
                shape = CircleShape,
                color = Color(0xFF1A1A1A)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Expand",
                        tint = Color(0xFFD700),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .clickable { expandedMenuItemId = null },
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ) + fadeIn(animationSpec = tween(300)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(200)
            ) + fadeOut(animationSpec = tween(200))
        ) {
            val widthFraction = (1f - transitionProgress.value).coerceIn(0.05f, 1f)
            val translationX = transitionProgress.value * 400f
            val cardAlpha = (1f - transitionProgress.value).coerceIn(0f, 1f)

            Surface(
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .graphicsLayer {
                        this.translationX = translationX
                        this.alpha = cardAlpha
                    }
                    .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 20.dp)
                    .height(currentDisplayHeight)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(28.dp),
                        clip = false,
                        ambientColor = Color.Black,
                        spotColor = Color.Black
                    )
                    .clickable(enabled = false) {},
                shape = RoundedCornerShape(28.dp),
                color = darkBg,
                border = if (isCustomizableMode) BorderStroke(2.dp, yellowColor) else null,
                shadowElevation = 24.dp
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .pointerInput(isCustomizableMode) {
                                    if (isCustomizableMode) {
                                        detectDragGestures { change, dragAmount ->
                                            change.consume()
                                            onMoveOverlay(dragAmount.x, dragAmount.y)
                                        }
                                    } else {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                expandedMenuItemId = null
                                                isDragging = true
                                                dragHeightPx = when (overlayState) {
                                                    ClipboardOverlayState.MINIMAL -> minimalPx
                                                    ClipboardOverlayState.COLLAPSED -> collapsedPx
                                                    ClipboardOverlayState.EXPANDED -> expandedPx
                                                }
                                            },
                                            onDragEnd = {
                                                val distMin = abs(dragHeightPx - minimalPx)
                                                val distCol = abs(dragHeightPx - collapsedPx)
                                                val distExp = abs(dragHeightPx - expandedPx)

                                                overlayState = when {
                                                    distMin <= distCol && distMin <= distExp -> ClipboardOverlayState.MINIMAL
                                                    distCol <= distExp -> ClipboardOverlayState.COLLAPSED
                                                    else -> ClipboardOverlayState.EXPANDED
                                                }
                                                isDragging = false
                                            },
                                            onDragCancel = {
                                                isDragging = false
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragHeightPx = (dragHeightPx - dragAmount).coerceIn(minimalPx, expandedPx)
                                            }
                                        )
                                    }
                                }
                                .clickable {
                                    if (!isCustomizableMode) {
                                        expandedMenuItemId = null
                                        overlayState = when (overlayState) {
                                            ClipboardOverlayState.MINIMAL -> ClipboardOverlayState.COLLAPSED
                                            ClipboardOverlayState.COLLAPSED -> ClipboardOverlayState.EXPANDED
                                            ClipboardOverlayState.EXPANDED -> ClipboardOverlayState.COLLAPSED
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isCustomizableMode) yellowColor else Color.Gray)
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))

                        if (isScreenLocked && displayItems.isEmpty() && !isCreatingNewItem && selectedDetailItem == null) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(24.dp)
                                ) {
                                    Text(text = "🔒", fontSize = 42.sp)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Буфер обмена заблокирован",
                                        color = Color.White,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Чтобы увидеть записи и заметки, разблокируйте телефон",
                                        color = Color.Gray,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else if (isCreatingNewItem) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { isCreatingNewItem = false }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                                }

                                Text(
                                    text = "Новая запись",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    style = MaterialTheme.typography.titleMedium
                                )

                                Button(
                                    onClick = {
                                        val finalContent = buildContentFromBlocks(currentBlocks)
                                        if (finalContent.isNotBlank()) {
                                            val newId = ClipboardHistoryManager.addItemAndGetId(context, finalContent, "text", isNote = true)
                                            if (isScreenLocked) {
                                                sessionCreatedIds = sessionCreatedIds + newId
                                            }
                                            history = ClipboardHistoryManager.getHistory(context)
                                            isCreatingNewItem = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Сохранить", color = Color.Black, fontSize = 13.sp)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OverlayBlocksRenderer(
                                itemId = "new",
                                blocksList = currentBlocks,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                isEditing = true,
                                onBlocksChanged = { newBlocks ->
                                    currentBlocks = newBlocks
                                },
                                focusRequester = focusRequester,
                                onSelectionChanged = { range -> lastSelectedRange = range },
                                onFocusBlock = { focusedBlockIndex = it }
                            )

                            LaunchedEffect(Unit) {
                                kotlinx.coroutines.delay(150)
                                try {
                                    focusRequester.requestFocus()
                                } catch (e: Exception) {}
                            }
                        } else if (selectedDetailItem != null) {
                            val item = selectedDetailItem!!
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Left back button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF333333))
                                        .clickable {
                                            if (isEditingDetail) {
                                                requestOverlaySaveAndExit(onComplete = { isEditingDetail = false })
                                            } else {
                                                selectedDetailItem = null
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // Title: "Заметка" vs "Редактирование"
                                Text(
                                    text = if (isEditingDetail) "Редактирование" else "Заметка",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )

                                // Right button: Pencil (in reading) or Check (in editing)
                                if (isEditingDetail) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                            .clickable {
                                                requestOverlaySaveAndExit(onComplete = {})
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Save",
                                            tint = Color.Black,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF333333))
                                            .clickable {
                                                overlayState = ClipboardOverlayState.EXPANDED
                                                currentBlocks = parseNoteContentToBlocks(item.content)
                                                originalOverlayContent = item.content
                                                isEditingDetail = true
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (isEditingDetail) {
                                OverlayBlocksRenderer(
                                    itemId = item.id,
                                    blocksList = currentBlocks,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    isEditing = true,
                                    onBlocksChanged = { newBlocks ->
                                        currentBlocks = newBlocks
                                    },
                                    focusRequester = focusRequester,
                                    onSelectionChanged = { range -> lastSelectedRange = range },
                                    onFocusBlock = { focusedBlockIndex = it }
                                )

                                LaunchedEffect(Unit) {
                                    kotlinx.coroutines.delay(150)
                                    try {
                                        focusRequester.requestFocus()
                                    } catch (e: Exception) {}
                                }
                            } else {
                                OverlayBlocksRenderer(
                                    content = item.content,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    onTapTextToEdit = {
                                        overlayState = ClipboardOverlayState.EXPANDED
                                        currentBlocks = parseNoteContentToBlocks(item.content)
                                        isEditingDetail = true
                                    }
                                )
                            }
                        } else if (showSettingsMenu) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF252525))
                                    .border(1.dp, Color(0xFF333333), RoundedCornerShape(16.dp))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Функции оверлея",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF333333))
                                            .clickable { showSettingsMenu = false },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Close Settings",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Function item: Move / Resize (Перемещение)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (isCustomizableMode) yellowColor.copy(alpha = 0.2f) else Color(0xFF1E1E1E))
                                        .border(1.dp, if (isCustomizableMode) yellowColor else Color(0xFF333333), RoundedCornerShape(12.dp))
                                        .combinedClickable(
                                            onClick = {
                                                isCustomizableMode = !isCustomizableMode
                                                if (!isCustomizableMode) isCornerResizeActive = false
                                                showSettingsMenu = false
                                                Toast.makeText(
                                                    context,
                                                    if (isCustomizableMode) "Режим перемещения включен" else "Обычный режим",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            onLongClick = {
                                                isCustomizableMode = true
                                                isCornerResizeActive = true
                                                showSettingsMenu = false
                                                Toast.makeText(context, "Режим изменения углов активирован", Toast.LENGTH_SHORT).show()
                                            }
                                        )
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(if (isCustomizableMode) yellowColor else Color(0xFF333333)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.OpenWith,
                                            contentDescription = "Move",
                                            tint = if (isCustomizableMode) Color.Black else Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Перемещение и размер",
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Нажмите для перемещения, удержание — углы",
                                            color = Color.Gray,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        } else if (!isCompactMode) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedContent(
                                    targetState = isSearchActive,
                                    transitionSpec = {
                                        (fadeIn(animationSpec = tween(220)) + expandHorizontally()).togetherWith(
                                            fadeOut(animationSpec = tween(180)) + shrinkHorizontally()
                                        )
                                    },
                                    label = "search_transition"
                                ) { searching ->
                                    if (searching) {
                                        OutlinedTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp),
                                            placeholder = { Text(stringResource(R.string.clipboard_search_hint), color = Color.Gray, fontSize = 14.sp) },
                                            leadingIcon = {
                                                IconButton(onClick = {
                                                    isSearchActive = false
                                                    searchQuery = ""
                                                }) {
                                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = yellowColor)
                                                }
                                            },
                                            trailingIcon = {
                                                if (searchQuery.isNotEmpty()) {
                                                    IconButton(onClick = { searchQuery = "" }) {
                                                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color.Gray)
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = yellowColor,
                                                unfocusedBorderColor = grayBorder,
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                cursorColor = yellowColor
                                            ),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                    } else {
                                        val restItems = remember { noteFilterItems.filter { it !is NoteFilterItem.Single || it.filter != NoteFilter.ALL } }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(44.dp),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            LazyRow(
                                                modifier = Modifier.fillMaxWidth(),
                                                contentPadding = PaddingValues(start = 75.dp, end = 16.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                items(restItems, key = { 
                                                    when(it) {
                                                        is NoteFilterItem.Single -> it.filter.name
                                                        is NoteFilterItem.PairItem -> "${it.first.name}_${it.second.name}"
                                                    }
                                                }) { item ->
                                                    val toggleFilter: (NoteFilter) -> Unit = { filter ->
                                                        val oppositePair = noteOppositePairs.find { it.first == filter || it.second == filter }
                                                        if (oppositePair != null) {
                                                            val (a, b) = oppositePair
                                                            selectedFilters = if (selectedFilters.contains(filter)) {
                                                                selectedFilters - filter
                                                            } else {
                                                                selectedFilters - a - b + filter
                                                            }
                                                        } else {
                                                            selectedFilters = if (selectedFilters.contains(filter)) {
                                                                selectedFilters - filter
                                                            } else {
                                                                selectedFilters + filter
                                                            }
                                                        }
                                                    }

                                                    when (item) {
                                                        is NoteFilterItem.Single -> {
                                                            val filter = item.filter
                                                            val isSelected = selectedFilters.contains(filter)

                                                            Box(
                                                                modifier = Modifier
                                                                    .height(34.dp)
                                                                    .clip(RoundedCornerShape(20.dp))
                                                                    .background(if (isSelected) Color.White else Color(0xFF1E1E1E))
                                                                    .border(1.dp, if (isSelected) Color.White else Color(0xFF333333), RoundedCornerShape(20.dp))
                                                                    .clickable { toggleFilter(filter) }
                                                                    .padding(horizontal = 14.dp),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Text(
                                                                    text = filter.title,
                                                                    color = if (isSelected) Color.Black else Color.White,
                                                                    fontSize = 12.sp,
                                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                                )
                                                            }
                                                        }
                                                        is NoteFilterItem.PairItem -> {
                                                            val (a, b) = item
                                                            val isASelected = selectedFilters.contains(a)
                                                            val isBSelected = selectedFilters.contains(b)

                                                            Row(
                                                                modifier = Modifier
                                                                    .height(34.dp)
                                                                    .clip(RoundedCornerShape(20.dp))
                                                                    .background(Color(0xFF1E1E1E))
                                                                    .border(1.dp, Color(0xFF333333), RoundedCornerShape(20.dp)),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .fillMaxHeight()
                                                                        .clickable { toggleFilter(a) }
                                                                        .background(if (isASelected) Color.White else Color.Transparent)
                                                                        .padding(horizontal = 10.dp),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Text(
                                                                        text = a.title,
                                                                        color = if (isASelected) Color.Black else Color.White,
                                                                        fontSize = 12.sp,
                                                                        fontWeight = if (isASelected) FontWeight.Bold else FontWeight.Normal
                                                                    )
                                                                }
                                                                Box(
                                                                    modifier = Modifier
                                                                        .width(1.dp)
                                                                        .fillMaxHeight(0.6f)
                                                                        .background(Color.Gray.copy(alpha = 0.5f))
                                                                )
                                                                Box(
                                                                    modifier = Modifier
                                                                        .fillMaxHeight()
                                                                        .clickable { toggleFilter(b) }
                                                                        .background(if (isBSelected) Color.White else Color.Transparent)
                                                                        .padding(horizontal = 10.dp),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Text(
                                                                        text = b.title,
                                                                        color = if (isBSelected) Color.Black else Color.White,
                                                                        fontSize = 12.sp,
                                                                        fontWeight = if (isBSelected) FontWeight.Bold else FontWeight.Normal
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            // Fixed All button on the left
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.CenterStart)
                                                    .fillMaxHeight()
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            0.0f to darkBg,
                                                            0.7f to darkBg,
                                                            1.0f to darkBg.copy(alpha = 0f)
                                                        )
                                                    )
                                                    .padding(end = 10.dp),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                val isSelected = selectedFilters.isEmpty()
                                                val showCross = selectedFilters.isNotEmpty()

                                                Box(
                                                    modifier = Modifier
                                                        .height(34.dp)
                                                        .clip(RoundedCornerShape(20.dp))
                                                        .background(if (isSelected) Color.White else Color(0xFF1E1E1E))
                                                        .border(1.dp, if (isSelected) Color.White else Color(0xFF333333), RoundedCornerShape(20.dp))
                                                        .clickable { selectedFilters = emptySet() }
                                                        .padding(horizontal = 14.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center
                                                    ) {
                                                        if (showCross) {
                                                            Icon(
                                                                imageVector = Icons.Default.Close,
                                                                contentDescription = "Reset filters",
                                                                tint = Color.Gray,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        } else {
                                                            Text(
                                                                text = NoteFilter.ALL.title,
                                                                color = if (isSelected) Color.Black else Color.White,
                                                                fontSize = 12.sp,
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (filteredItems.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.clipboard_empty),
                                        color = Color.Gray,
                                        fontSize = 14.sp
                                    )
                                }
                            } else {
                                val pinnedNotes = remember(filteredItems) {
                                    filteredItems.filter { it.isFixed }
                                }
                                LazyColumn(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (pinnedNotes.isNotEmpty()) {
                                        item(key = "pinned_header") {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PushPin,
                                                    contentDescription = "Pinned",
                                                    tint = yellowColor,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Закрепленное",
                                                    color = Color.White,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        items(pinnedNotes, key = { "pinned_${it.id}" }) { item ->
                                            ClipboardCard(
                                                item = item,
                                                showStarIcon = !selectedFilters.contains(NoteFilter.FAVORITES),
                                                showPinIcon = !selectedFilters.contains(NoteFilter.PINNED),
                                                isMenuExpanded = expandedMenuItemId == "pinned_${item.id}",
                                                onToggleMenu = {
                                                    expandedMenuItemId = if (expandedMenuItemId == "pinned_${item.id}") null else "pinned_${item.id}"
                                                },
                                                onTap = {
                                                    expandedMenuItemId = null
                                                    selectedDetailItem = item
                                                    isEditingDetail = false
                                                },
                                                onCopy = {
                                                    expandedMenuItemId = null
                                                    ClipboardHistoryManager.copyToClipboard(context, item)
                                                    Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
                                                },
                                                onPaste = {
                                                    expandedMenuItemId = null
                                                    onPasteItem(item.content)
                                                },
                                                onDelete = {
                                                    expandedMenuItemId = null
                                                    ClipboardHistoryManager.removeItem(context, item.id)
                                                    history = ClipboardHistoryManager.getHistory(context)
                                                },
                                                onPin = {
                                                    ClipboardHistoryManager.togglePin(context, item.id)
                                                    history = ClipboardHistoryManager.getHistory(context)
                                                },
                                                onFixNote = {
                                                    ClipboardHistoryManager.toggleFixed(context, item.id)
                                                    history = ClipboardHistoryManager.getHistory(context)
                                                }
                                            )
                                        }

                                        item(key = "pinned_divider") {
                                            HorizontalDivider(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                                color = Color.Gray.copy(alpha = 0.35f),
                                                thickness = 1.dp
                                            )
                                        }
                                    }

                                    groupedItems.forEach { (dateHeader, itemsForDate) ->
                                        item(key = "header_$dateHeader") {
                                            Text(
                                                text = dateHeader,
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp, start = 4.dp)
                                            )
                                        }
                                        items(itemsForDate, key = { it.id }) { item ->
                                            ClipboardCard(
                                                item = item,
                                                showStarIcon = !selectedFilters.contains(NoteFilter.FAVORITES),
                                                showPinIcon = !selectedFilters.contains(NoteFilter.PINNED),
                                                isMenuExpanded = expandedMenuItemId == item.id,
                                                onToggleMenu = {
                                                    expandedMenuItemId = if (expandedMenuItemId == item.id) null else item.id
                                                },
                                                onTap = {
                                                    expandedMenuItemId = null
                                                    selectedDetailItem = item
                                                    isEditingDetail = false
                                                },
                                                onCopy = {
                                                    expandedMenuItemId = null
                                                    ClipboardHistoryManager.copyToClipboard(context, item)
                                                    Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
                                                },
                                                onPaste = {
                                                    expandedMenuItemId = null
                                                    onPasteItem(item.content)
                                                },
                                                onDelete = {
                                                    expandedMenuItemId = null
                                                    ClipboardHistoryManager.removeItem(context, item.id)
                                                    history = ClipboardHistoryManager.getHistory(context)
                                                },
                                                onPin = {
                                                    ClipboardHistoryManager.togglePin(context, item.id)
                                                    history = ClipboardHistoryManager.getHistory(context)
                                                },
                                                onFixNote = {
                                                    ClipboardHistoryManager.toggleFixed(context, item.id)
                                                    history = ClipboardHistoryManager.getHistory(context)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        if (isEditingOrCreating && showSizeMenu) {
                            SizeSliderBar(
                                currentSizeOffset = currentSizeOffset,
                                onSizeChanged = { newOffset ->
                                    currentSizeOffset = newOffset
                                    handleFormatAction(FormatType.SIZE, sizeOffset = newOffset)
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (isEditingOrCreating && showFontMenu) {
                            FontSelectionBar(
                                activeFont = activeFontName,
                                onSelectFont = { fontItem ->
                                    activeFontName = fontItem.id
                                    handleFormatAction(FormatType.FONT, fontFamilyValue = fontItem.fontFamily)
                                    showFontMenu = false
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (isEditingOrCreating && showStructureMenu) {
                            StructureSelectionBar(
                                activeType = activeStructureType,
                                onSelectType = { selectedType ->
                                    activeStructureType = selectedType
                                    val mutable = currentBlocks.toMutableList()
                                    val targetIdx = focusedBlockIndex.takeIf { it in mutable.indices && mutable[it] is NoteBlockItem.TextBlock }
                                        ?: mutable.indexOfFirst { it is NoteBlockItem.TextBlock }
                                    if (targetIdx >= 0) {
                                        val block = mutable[targetIdx] as NoteBlockItem.TextBlock
                                        val newTfv = applyStructureToTextBlock(block.textFieldValue, selectedType, block.textFieldValue.selection.start, block.textFieldValue.selection.end)
                                        mutable[targetIdx] = block.copy(textFieldValue = newTfv)
                                        currentBlocks = mutable
                                    }
                                    showStructureMenu = false
                                }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        if (isEditingOrCreating && showColorPalette) {
                            ColorPaletteBar(
                                palette = defaultColorPalette,
                                activeColor = activeColor,
                                onSelectColor = { paletteItem ->
                                    val newColor = if (paletteItem.isClear) Color.Unspecified else paletteItem.color
                                    if (!paletteItem.isClear) {
                                        activeColor = newColor
                                    }
                                    val format = if (paletteItem.isClear) FormatType.CLEAR else FormatType.COLOR
                                    handleFormatAction(format, colorValue = newColor)
                                    showColorPalette = false
                                }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isCornerResizeActive) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isCornerResizeActive) {
                                Button(
                                    onClick = {
                                        isCustomizableMode = false
                                        isCornerResizeActive = false
                                        onSaveCustomLayout()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = yellowColor),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("ОК", color = Color.Black, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        isCustomizableMode = false
                                        isCornerResizeActive = false
                                        onResetCustomLayout()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333333)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(40.dp)
                                ) {
                                    Text("Сбросить", color = Color.White, fontSize = 14.sp)
                                }
                            } else if (isEditingOrCreating) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // 1. Undo
                                    Surface(
                                        onClick = { undo() },
                                        shape = CircleShape,
                                        color = Color(0xFF333333),
                                        enabled = undoStack.isNotEmpty(),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                                contentDescription = "Undo",
                                                tint = if (undoStack.isNotEmpty()) Color.White else Color.Gray,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    // 2. Redo
                                    Surface(
                                        onClick = { redo() },
                                        shape = CircleShape,
                                        color = Color(0xFF333333),
                                        enabled = redoStack.isNotEmpty(),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Redo,
                                                contentDescription = "Redo",
                                                tint = if (redoStack.isNotEmpty()) Color.White else Color.Gray,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    // Structure (Lists / Checkboxes)
                                    Surface(
                                        onClick = {
                                            showStructureMenu = !showStructureMenu
                                            showSizeMenu = false
                                            showFontMenu = false
                                            showColorPalette = false
                                        },
                                        shape = CircleShape,
                                        color = Color(0xFF333333),
                                        border = if (showStructureMenu) BorderStroke(2.dp, yellowColor) else null,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = when (activeStructureType) {
                                                    StructureType.BULLET -> Icons.AutoMirrored.Filled.FormatListBulleted
                                                    StructureType.NUMBER -> Icons.Default.FormatListNumbered
                                                    StructureType.CHECKBOX -> Icons.Default.Checklist
                                                },
                                                contentDescription = "Structure",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    // 3. Text Color
                                    Surface(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .combinedClickable(
                                                onClick = {
                                                    val colorToApply = if (activeColor == Color.Unspecified) Color(0xFFFF3B30) else activeColor
                                                    handleFormatAction(FormatType.COLOR, colorValue = colorToApply)
                                                },
                                                onLongClick = {
                                                    showColorPalette = !showColorPalette
                                                }
                                            ),
                                        shape = CircleShape,
                                        color = Color(0xFF333333),
                                        border = if (showColorPalette) BorderStroke(2.dp, yellowColor) else null
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.FormatColorText,
                                                contentDescription = "Text Color",
                                                tint = if (activeColor != Color.Unspecified) activeColor else Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    // 4. Italic
                                    Surface(
                                        onClick = {
                                            handleFormatAction(FormatType.ITALIC)
                                        },
                                        shape = CircleShape,
                                        color = Color(0xFF333333),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.FormatItalic,
                                                contentDescription = "Italic",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    // 5. Bold
                                    Surface(
                                        onClick = {
                                            handleFormatAction(FormatType.BOLD)
                                        },
                                        shape = CircleShape,
                                        color = Color(0xFF333333),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.FormatBold,
                                                contentDescription = "Bold",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    // 6. Underline
                                    Surface(
                                        onClick = {
                                            handleFormatAction(FormatType.UNDERLINE)
                                        },
                                        shape = CircleShape,
                                        color = Color(0xFF333333),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.FormatUnderlined,
                                                contentDescription = "Underline",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    // 7. Size
                                    Surface(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .combinedClickable(
                                                onClick = {
                                                    showSizeMenu = !showSizeMenu
                                                    showFontMenu = false
                                                    showColorPalette = false
                                                },
                                                onLongClick = {
                                                    showSizeMenu = !showSizeMenu
                                                    showFontMenu = false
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

                                    // 8. Font
                                    Surface(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .combinedClickable(
                                                onClick = {
                                                    showFontMenu = !showFontMenu
                                                    showSizeMenu = false
                                                    showColorPalette = false
                                                },
                                                onLongClick = {
                                                    showFontMenu = !showFontMenu
                                                    showSizeMenu = false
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

                                    // 9. Clear Format (Eraser)
                                    Surface(
                                        onClick = {
                                            handleFormatAction(FormatType.CLEAR)
                                            Toast.makeText(context, "Формат сброшен", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = CircleShape,
                                        color = Color(0xFF333333),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.CleaningServices,
                                                contentDescription = "Clear Format",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Surface(
                                    onClick = {
                                        expandedMenuItemId = null
                                        visible = false
                                        onDismiss()
                                    },
                                    shape = CircleShape,
                                    color = Color(0xFF333333),
                                    border = null,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Close",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Left: Settings (Gear) + Minimize
                                    Row(
                                        modifier = Modifier.align(Alignment.CenterStart),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // 1. Settings button (Gear)
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(if (showSettingsMenu) yellowColor else Color(0xFF333333))
                                                .clickable {
                                                    expandedMenuItemId = null
                                                    showSettingsMenu = !showSettingsMenu
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Settings,
                                                contentDescription = "Settings",
                                                tint = if (showSettingsMenu) Color.Black else Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(8.dp))

                                        // 2. Minimize to Circle button
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF333333))
                                                .clickable {
                                                    expandedMenuItemId = null
                                                    scope.launch {
                                                        overlayState = ClipboardOverlayState.MINIMAL
                                                        kotlinx.coroutines.delay(180)
                                                        transitionProgress.animateTo(
                                                            targetValue = 1f,
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                stiffness = Spring.StiffnessLow
                                                            )
                                                        )
                                                        isMinimizedToCircle = true
                                                        transitionProgress.snapTo(0f)
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = "Minimize to Circle",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    // Center: Plus button (strictly centered across panel width, with circular background and white icon)
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF333333))
                                            .clickable {
                                                expandedMenuItemId = null
                                                showSettingsMenu = false
                                                overlayState = ClipboardOverlayState.EXPANDED
                                                isCreatingNewItem = true
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Add",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    // Right: Close button
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF333333))
                                            .clickable {
                                                expandedMenuItemId = null
                                                visible = false
                                                onDismiss()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Close",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isCornerResizeActive) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .size(40.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        onResizeCorner(-drag.x, -drag.y, "TOP_LEFT")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(shape = CircleShape, color = yellowColor, modifier = Modifier.size(16.dp), border = BorderStroke(2.dp, Color.Black)) {}
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(40.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        onResizeCorner(drag.x, -drag.y, "TOP_RIGHT")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(shape = CircleShape, color = yellowColor, modifier = Modifier.size(16.dp), border = BorderStroke(2.dp, Color.Black)) {}
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .size(40.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        onResizeCorner(-drag.x, drag.y, "BOTTOM_LEFT")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(shape = CircleShape, color = yellowColor, modifier = Modifier.size(16.dp), border = BorderStroke(2.dp, Color.Black)) {}
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(40.dp)
                                .pointerInput(Unit) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        onResizeCorner(drag.x, drag.y, "BOTTOM_RIGHT")
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(shape = CircleShape, color = yellowColor, modifier = Modifier.size(16.dp), border = BorderStroke(2.dp, Color.Black)) {}
                        }
                    }
                }
            }
        }

        if (showOverlayConvertDialog) {
            OverlayConvertClipboardDialog(
                onDismiss = { showOverlayConvertDialog = false },
                onConfirm = { rememberChoice, convert ->
                    showOverlayConvertDialog = false
                    if (rememberChoice) {
                        ClipboardConvertPreferences.setPreference(context, dontAsk = true, convert = convert)
                    }
                    performOverlayFinalSave(convertIsNote = convert, onComplete = {
                        pendingOverlayExitAction?.invoke()
                        pendingOverlayExitAction = null
                    })
                }
            )
        }
    }
}

@Composable
fun OverlayConvertClipboardDialog(
    onDismiss: () -> Unit,
    onConfirm: (rememberChoice: Boolean, convert: Boolean) -> Unit
) {
    var dontAskAgain by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f))
            .clickable(enabled = true, onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, Color(0xFF333333)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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

fun extractCleanNoteText(content: String): AnnotatedString {
    if (content.isBlank()) return AnnotatedString("")
    val trimmed = content.trim()
    if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
        try {
            val blocks = parseNoteContentToBlocks(trimmed)
            val textBlocks = blocks.filterIsInstance<NoteBlockItem.TextBlock>()
            if (textBlocks.isNotEmpty()) {
                val sb = StringBuilder()
                val spans = mutableListOf<AnnotatedString.Range<SpanStyle>>()
                textBlocks.forEachIndexed { i, textBlock ->
                    val startOffset = sb.length
                    val annotated = textBlock.textFieldValue.annotatedString
                    sb.append(annotated.text)
                    for (span in annotated.spanStyles) {
                        spans.add(AnnotatedString.Range(span.item, span.start + startOffset, span.end + startOffset))
                    }
                    if (i < textBlocks.size - 1) {
                        sb.append("\n")
                    }
                }
                return AnnotatedString(text = sb.toString(), spanStyles = spans)
            }
        } catch (e: Exception) {}
    }
    return htmlToAnnotatedString(content)
}

data class CardImageInfo(
    val isImage: Boolean,
    val imagePath: String?,
    val title: String,
    val totalImageCount: Int = 1,
    val isImageFirst: Boolean = true
)

fun extractCardImageInfo(item: ClipboardItem): CardImageInfo {
    val content = item.content.trim()
    var imagePath: String? = null
    val texts = mutableListOf<String>()
    var imageCount = 0
    var isImageFirst = true

    if (content.startsWith("{") && content.endsWith("}")) {
        try {
            val blocks = parseNoteContentToBlocks(content)
            var firstBlockDetermined = false
            for (block in blocks) {
                when (block) {
                    is NoteBlockItem.ImageBlock -> {
                        imageCount++
                        if (imagePath == null && block.path.isNotBlank()) {
                            imagePath = block.path
                        }
                        if (!firstBlockDetermined) {
                            isImageFirst = true
                            firstBlockDetermined = true
                        }
                    }
                    is NoteBlockItem.TextBlock -> {
                        val txt = block.textFieldValue.annotatedString.text.trim()
                        if (txt.isNotBlank()) {
                            texts.add(txt)
                            if (!firstBlockDetermined) {
                                isImageFirst = false
                                firstBlockDetermined = true
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {}
    }

    if (imagePath == null) {
        if (item.type == "image" || content.startsWith("content://") || content.startsWith("file://") || (content.startsWith("/") && (content.endsWith(".png", ignoreCase = true) || content.endsWith(".jpg", ignoreCase = true) || content.endsWith(".jpeg", ignoreCase = true) || content.endsWith(".webp", ignoreCase = true)))) {
            if (!content.startsWith("{")) {
                imagePath = content
                imageCount = 1
                isImageFirst = true
            }
        }
    }

    if (imagePath == null) {
        val regex = Regex("""<img src="file://([^"]+)"(?:\s+data-thumb="(true|false)")?\s*/?>""")
        val matches = regex.findAll(content).toList()
        if (matches.isNotEmpty()) {
            imageCount = matches.size
            imagePath = matches.first().groupValues[1]
            val firstMatchIndex = content.indexOf("<img")
            val textBeforeImg = content.substring(0, firstMatchIndex.coerceAtLeast(0)).replace(Regex("""<[^>]+>"""), "").trim()
            if (textBeforeImg.isNotBlank()) {
                isImageFirst = false
            } else {
                isImageFirst = true
            }
            val textWithoutImg = content.replace(regex, "").replace(Regex("""<[^>]+>"""), "").trim()
            if (textWithoutImg.isNotBlank()) {
                texts.add(textWithoutImg)
            }
        }
    }

    val isImage = imagePath != null || item.type == "image"
    if (isImage && imageCount == 0) {
        imageCount = 1
    }

    val titleText = if (texts.isNotEmpty()) {
        texts.joinToString("\n")
    } else {
        val path = imagePath ?: ""
        when {
            path.contains("Screenshot", ignoreCase = true) || path.contains("screenshot", ignoreCase = true) -> "Скриншот"
            path.contains("clip", ignoreCase = true) || path.contains("gboard", ignoreCase = true) || path.contains("keyboard", ignoreCase = true) || path.contains("inputmethod", ignoreCase = true) -> "Из буфера"
            item.type == "image" && !item.isNote && (path.startsWith("content://") || path.contains("clip")) -> "Из буфера"
            else -> "Из галереи"
        }
    }

    return CardImageInfo(
        isImage = isImage,
        imagePath = imagePath,
        title = titleText,
        totalImageCount = imageCount,
        isImageFirst = isImageFirst
    )
}

fun loadSampledBitmap(context: Context, pathOrUri: String, reqWidth: Int = 800, reqHeight: Int = 800): android.graphics.Bitmap? {
    if (pathOrUri.isBlank()) return null
    val cleanPath = pathOrUri.removePrefix("file://")
    return try {
        if (cleanPath.startsWith("content://")) {
            val uri = Uri.parse(cleanPath)
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            }
            if (options.outWidth <= 0 || options.outHeight <= 0) return null
            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
            options.inJustDecodeBounds = false
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            }
        } else {
            val file = java.io.File(cleanPath)
            if (!file.exists()) return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(cleanPath, options)
            if (options.outWidth <= 0 || options.outHeight <= 0) return null
            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
            options.inJustDecodeBounds = false
            BitmapFactory.decodeFile(cleanPath, options)
        }
    } catch (e: Exception) {
        null
    }
}

private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
    val (height: Int, width: Int) = options.outHeight to options.outWidth
    var inSampleSize = 1
    if (height > reqHeight || width > reqWidth) {
        val halfHeight = height / 2
        val halfWidth = width / 2
        while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
            inSampleSize *= 2
        }
    }
    return inSampleSize
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ClipboardCard(
    item: ClipboardItem,
    showStarIcon: Boolean = true,
    showPinIcon: Boolean = true,
    isMenuExpanded: Boolean = false,
    isNoteStyle: Boolean = false,
    isCardLayout: Boolean = false,
    clickable: Boolean = true,
    maxLines: Int = 3,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onSelectToggle: () -> Unit = {},
    onToggleMenu: () -> Unit,
    onTap: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit,
    onFixNote: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val useDark = com.HojuNK.essent_all.LocalUseDark.current
    val cardColor = if (useDark) Color(0xFF2B2B2B) else Color(0xFFE5E5E5)
    val textColor = if (useDark) Color.White else Color.Black
    val mutedColor = if (useDark) Color(0xFFAAAAAA) else Color(0xFF666666)
    val borderColor = if (useDark) Color(0xFF333333) else Color.LightGray

    val cardInfo = remember(item.content, item.type) {
        extractCardImageInfo(item)
    }

    val loadedBitmapState = produceState<ImageBitmap?>(initialValue = null, key1 = cardInfo.imagePath) {
        val path = cardInfo.imagePath
        if (!path.isNullOrBlank()) {
            value = withContext(Dispatchers.IO) {
                loadSampledBitmap(context, path, 800, 800)?.asImageBitmap()
            }
        } else {
            value = null
        }
    }
    val loadedBitmap = loadedBitmapState.value

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (clickable) {
                        Modifier.combinedClickable(
                            onClick = {
                                if (isSelectionMode) {
                                    onSelectToggle()
                                } else {
                                    onTap()
                                }
                            },
                            onLongClick = {
                                if (!isSelectionMode) {
                                    onToggleMenu()
                                }
                            }
                        )
                    } else Modifier
                ),
            shape = RoundedCornerShape(24.dp),
            color = cardColor,
            border = if (isSelected) BorderStroke(2.dp, textColor) else null
        ) {
            if (cardInfo.isImage && isCardLayout) {
                // Card layout (Grid format): 1:1 image FULL card width, with Title placed below image if image is first or no text
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (!cardInfo.isImageFirst) {
                        // Text block comes BEFORE image block -> Title at top
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = cardInfo.title,
                                color = textColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = maxLines,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelectionMode) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onSelectToggle() },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = textColor,
                                        uncheckedColor = mutedColor,
                                        checkmarkColor = if (useDark) Color.Black else Color.White
                                    )
                                )
                            }
                        }
                    } else if (isSelectionMode) {
                        // Image is first, but selection mode is active -> show top row with checkbox
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { onSelectToggle() },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = textColor,
                                    uncheckedColor = mutedColor,
                                    checkmarkColor = if (useDark) Color.Black else Color.White
                                )
                            )
                        }
                    }

                    // Full-width 1:1 image preview (matches card outer border width)
                    val bitmap = loadedBitmap
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (useDark) Color(0xFF1A1A1A) else Color(0xFFD6D6D6)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap,
                                contentDescription = cardInfo.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = mutedColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (cardInfo.title.contains("Скриншот", ignoreCase = true)) "Скриншот" else "Изображение",
                                    color = mutedColor,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        if (cardInfo.totalImageCount > 1) {
                            val remaining = cardInfo.totalImageCount - 1
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.75f)
                            ) {
                                Text(
                                    text = "+$remaining",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (cardInfo.isImageFirst) {
                        // Image is FIRST (or pure screenshot/copied photo): Title is placed BELOW photo, above timestamp!
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)
                        ) {
                            Text(
                                text = cardInfo.title,
                                color = textColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = maxLines,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatTimestamp(item.timestamp),
                                    color = mutedColor,
                                    fontSize = 11.sp
                                )
                                if (showStarIcon && item.isPinned) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Favorite",
                                        tint = textColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                if (showPinIcon && item.isFixed) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Pinned",
                                        tint = textColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        // Text was BEFORE image: Bottom info row has timestamp & pin icon
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatTimestamp(item.timestamp),
                                    color = mutedColor,
                                    fontSize = 11.sp
                                )
                                if (showStarIcon && item.isPinned) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Favorite",
                                        tint = textColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                if (showPinIcon && item.isFixed) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Pinned",
                                        tint = textColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (cardInfo.isImage) {
                        // Stripe / Overlay layout: Left column with Title & timestamp, Right side small square image preview
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = cardInfo.title,
                                color = textColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = maxLines,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatTimestamp(item.timestamp),
                                    color = mutedColor,
                                    fontSize = 11.sp
                                )
                                if (showStarIcon && item.isPinned) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Favorite",
                                        tint = textColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                if (showPinIcon && item.isFixed) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Pinned",
                                        tint = textColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        val bitmap = loadedBitmap
                        val innerStripeRadius = 12.dp // Radius_inner = max(0.dp, 24.dp - 12.dp) = 12.dp
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(innerStripeRadius))
                                .background(if (useDark) Color(0xFF1A1A1A) else Color(0xFFD6D6D6)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap,
                                    contentDescription = cardInfo.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = mutedColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            if (cardInfo.totalImageCount > 1) {
                                val remaining = cardInfo.totalImageCount - 1
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(2.dp)
                                        .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = "+$remaining",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        // Standard text layout
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            val parsedText = remember(item.content, useDark) {
                                val annotated = htmlToAnnotatedString(item.content)
                                if (!useDark) {
                                    val newSpans = annotated.spanStyles.map { range ->
                                        if (range.item.color == Color.White || range.item.color == Color(0xFFFFFFFF) || range.item.color == Color(0xFFFFFF)) {
                                            AnnotatedString.Range(range.item.copy(color = Color.Black), range.start, range.end)
                                        } else {
                                            range
                                        }
                                    }
                                    AnnotatedString(text = annotated.text, spanStyles = newSpans)
                                } else {
                                    annotated
                                }
                            }
                            Text(
                                text = parsedText,
                                color = textColor,
                                fontSize = 14.sp,
                                maxLines = maxLines,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatTimestamp(item.timestamp),
                                    color = mutedColor,
                                    fontSize = 11.sp
                                )
                                if (showStarIcon && item.isPinned) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Favorite",
                                        tint = textColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                if (showPinIcon && item.isFixed) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = "Pinned",
                                        tint = textColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (isSelectionMode) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onSelectToggle() },
                            colors = CheckboxDefaults.colors(
                                checkedColor = textColor,
                                uncheckedColor = mutedColor,
                                checkmarkColor = if (useDark) Color.Black else Color.White
                            )
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isMenuExpanded,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ) + fadeIn(animationSpec = tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + fadeOut(animationSpec = tween(150))
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, start = 8.dp, end = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (useDark) Color(0xFF1E1E1E) else Color(0xFFF2F2F2),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCopy) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = textColor)
                    }

                    IconButton(onClick = onPaste) {
                        Icon(Icons.AutoMirrored.Filled.AssignmentReturn, contentDescription = "Paste", tint = textColor)
                    }

                    IconButton(onClick = onPin) {
                        Icon(
                            imageVector = if (item.isPinned) Icons.Filled.Star else Icons.Outlined.Star,
                            contentDescription = "Favorite",
                            tint = textColor
                        )
                    }

                    if (onFixNote != null) {
                        IconButton(onClick = onFixNote) {
                            Icon(
                                imageVector = if (item.isFixed) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = "Pin to top",
                                tint = textColor
                            )
                        }
                    }

                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF5555))
                    }
                }
            }
        }
    }
}
