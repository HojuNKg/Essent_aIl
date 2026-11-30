package com.HojuNK.essent_all.ui.components

import android.app.SearchManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.speech.tts.TextToSpeech
import android.view.Surface
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.HojuNK.essent_all.util.A11ySnapshot
import com.HojuNK.essent_all.util.OcrEngineMode
import com.HojuNK.essent_all.util.ScreenOcrHelper
import com.HojuNK.essent_all.util.ScreenTextItem
import com.HojuNK.essent_all.util.ScreenTranslatorHelper
import com.HojuNK.essent_all.util.SupportedLanguage
import com.HojuNK.essent_all.util.TranslationLanguages
import com.HojuNK.essent_all.util.cropBitmap
import com.HojuNK.essent_all.util.blockText
import com.HojuNK.essent_all.util.SelectionLayout
import com.HojuNK.essent_all.util.Caret
import com.HojuNK.essent_all.util.Box
import com.HojuNK.essent_all.util.InkAnalyzer
import com.HojuNK.essent_all.util.Measure
import kotlinx.coroutines.launch
import com.HojuNK.essent_all.util.searchImageWithGoogleLens
import kotlin.math.abs

enum class CaretHandle { A, B }

enum class ScreenSearchOverlayState {
    MINIMAL,   // 100.dp (handle + bottom icon buttons)
    COLLAPSED, // 320.dp (handle + translation panel + bottom icon buttons)
    EXPANDED   // 85% of screen height
}

@Composable
fun ScreenSearchOverlayContent(
    screenshotState: State<Bitmap?>? = null,
    textItemsState: State<List<ScreenTextItem>>? = null,
    a11ySnapshotState: State<A11ySnapshot?>? = null,
    screenshot: Bitmap? = null,
    textItems: List<ScreenTextItem> = emptyList(),
    a11ySnapshot: A11ySnapshot? = null,
    liveSnapshotState: State<A11ySnapshot?>? = null,
    isLiveModeActive: Boolean = false,
    isPassthroughActive: Boolean = false,
    onToggleLiveMode: (Boolean) -> Unit = {},
    onTogglePassthrough: () -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var isLiveMode by remember { mutableStateOf(isLiveModeActive) }

    val currentStaticBitmap = screenshotState?.value ?: screenshot
    val currentStaticItems = textItemsState?.value ?: textItems
    val currentStaticSnapshot = a11ySnapshotState?.value ?: a11ySnapshot
    val currentLiveSnapshot = liveSnapshotState?.value

    val effectiveSnapshot = if (isLiveMode) currentLiveSnapshot ?: currentStaticSnapshot else currentStaticSnapshot
    val effectiveTextItems = remember(isLiveMode, currentStaticItems, currentLiveSnapshot) {
        if (isLiveMode) {
            currentLiveSnapshot?.items ?: emptyList()
        } else {
            currentStaticItems
        }
    }

    var selectedItem by remember { mutableStateOf<ScreenTextItem?>(null) }
    var levelsUp by remember { mutableStateOf(0) }
    var translatedText by remember { mutableStateOf<String?>(null) }
    var detectedSourceLangTag by remember { mutableStateOf<String?>(null) }
    var isTranslating by remember { mutableStateOf(false) }

    // Free text selection state
    var isFreeSelecting by remember { mutableStateOf(false) }
    var caretA by remember { mutableStateOf<Caret?>(null) }
    var caretB by remember { mutableStateOf<Caret?>(null) }

    // Panel height state & drag animation (exact Clipboard Overlay specs)
    var overlayState by remember { mutableStateOf(ScreenSearchOverlayState.MINIMAL) }
    var isDragging by remember { mutableStateOf(false) }
    var dragHeightPx by remember { mutableFloatStateOf(0f) }

    var activeTextItems by remember(effectiveTextItems) { mutableStateOf(effectiveTextItems) }
    var currentEngineMode by remember { mutableStateOf(OcrEngineMode.getSavedEngineMode(context)) }
    var showEnginePicker by remember { mutableStateOf(false) }
    var isRescanning by remember { mutableStateOf(false) }

    var targetLanguage by remember {
        mutableStateOf(TranslationLanguages.getSavedTargetLanguage(context))
    }
    var showLanguagePicker by remember { mutableStateOf(false) }

    val translatorHelper = remember { ScreenTranslatorHelper() }
    val ocrHelper = remember { ScreenOcrHelper.get(context) }
    val scope = rememberCoroutineScope()
    var refiningId by remember { mutableStateOf<String?>(null) }
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }

    val textPaint = remember { android.text.TextPaint().apply { textSize = 16f } }
    val measure: Measure = { str -> textPaint.measureText(str) }

    val selectionLayout = remember(activeTextItems, currentStaticBitmap, isLiveMode) {
        if (activeTextItems.isEmpty()) null
        else {
            val texts = activeTextItems.map { it.text }
            val boxes = activeTextItems.map { Box(it.boundingBox.left.toFloat(), it.boundingBox.top.toFloat(), it.boundingBox.right.toFloat(), it.boundingBox.bottom.toFloat()) }
            val inks = activeTextItems.map { item ->
                if (!isLiveMode && currentStaticBitmap != null) {
                    val r = item.boundingBox
                    val left = r.left.coerceIn(0, currentStaticBitmap.width - 1)
                    val top = r.top.coerceIn(0, currentStaticBitmap.height - 1)
                    val right = r.right.coerceIn(left + 1, currentStaticBitmap.width)
                    val bottom = r.bottom.coerceIn(top + 1, currentStaticBitmap.height)
                    val w = right - left
                    val h = bottom - top
                    if (w > 0 && h > 0) {
                        val pixels = IntArray(w * h)
                        try {
                            currentStaticBitmap.getPixels(pixels, 0, w, left, top, w, h)
                            InkAnalyzer.analyze(pixels, w, h, left, top)
                        } catch (e: Exception) { emptyList() }
                    } else emptyList()
                } else emptyList()
            }
            SelectionLayout.build(texts, boxes, inks, measure)
        }
    }

    val currentText = remember(selectedItem, levelsUp, effectiveSnapshot) {
        val item = selectedItem ?: return@remember ""
        if (item.nodeIndex >= 0 && effectiveSnapshot != null && effectiveSnapshot.nodes.isNotEmpty()) {
            blockText(effectiveSnapshot.nodes, item.nodeIndex, levelsUp)
        } else {
            item.text
        }
    }

    val freeSelectedText = remember(isFreeSelecting, caretA, caretB, selectionLayout) {
        if (isFreeSelecting && selectionLayout != null && caretA != null && caretB != null) {
            selectionLayout.text(caretA!!, caretB!!)
        } else ""
    }

    val activeSelectedText = if (isFreeSelecting && freeSelectedText.isNotEmpty()) freeSelectedText else currentText

    DisposableEffect(Unit) {
        val tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                // TTS initialized
            }
        }
        ttsEngine = tts
        onDispose {
            translatorHelper.close()
            ttsEngine?.stop()
            ttsEngine?.shutdown()
        }
    }

    val accentColor = Color.White
    val darkBg = Color(0xFF1A1A1A)

    fun performTranslation(text: String, target: SupportedLanguage) {
        if (text.isBlank()) return
        isTranslating = true
        translatedText = null
        translatorHelper.translateWithAutoDetect(text, target.mlKitCode) { sourceTag, result ->
            detectedSourceLangTag = sourceTag
            translatedText = result
            isTranslating = false
        }
    }

    fun rescanWithEngine(mode: OcrEngineMode) {
        if (!isLiveMode && currentStaticBitmap == null) return
        isRescanning = true
        currentEngineMode = mode
        OcrEngineMode.saveEngineMode(context, mode)
        if (isLiveMode) {
            isRescanning = false
        } else {
            ocrHelper.recognizeBitmap(currentStaticBitmap!!, mode, effectiveSnapshot) { newItems ->
                activeTextItems = newItems
                isRescanning = false
                selectedItem = null
                isFreeSelecting = false
                caretA = null
                caretB = null
                levelsUp = 0
                translatedText = null
                overlayState = ScreenSearchOverlayState.MINIMAL
            }
        }
    }

    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation != Configuration.ORIENTATION_LANDSCAPE

    val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    val rotation = try {
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay?.rotation ?: Surface.ROTATION_0
    } catch (e: Exception) {
        Surface.ROTATION_0
    }

    val contentScale = if (isPortrait) ContentScale.FillWidth else ContentScale.FillHeight
    val alignment = when {
        isPortrait -> Alignment.BottomCenter
        rotation == Surface.ROTATION_90 -> Alignment.CenterEnd
        rotation == Surface.ROTATION_270 -> Alignment.CenterStart
        else -> Alignment.CenterEnd
    }

    val density = LocalDensity.current

    val screenHeight = configuration.screenHeightDp.dp
    val minimalHeight = 100.dp
    val collapsedHeight = 320.dp
    val expandedHeight = screenHeight * 0.85f

    val minimalPx = with(density) { minimalHeight.toPx() }
    val collapsedPx = with(density) { collapsedHeight.toPx() }
    val expandedPx = with(density) { expandedHeight.toPx() }

    val targetHeightDp = when (overlayState) {
        ScreenSearchOverlayState.MINIMAL -> minimalHeight
        ScreenSearchOverlayState.COLLAPSED -> collapsedHeight
        ScreenSearchOverlayState.EXPANDED -> expandedHeight
    }

    val animatedHeightDp by animateDpAsState(
        targetValue = targetHeightDp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "screen_search_height"
    )

    val currentDisplayHeight = if (isDragging) with(density) { dragHeightPx.toDp() } else animatedHeightDp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isLiveMode) Color.Transparent else Color.Black)
    ) {
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }

        val (realW, realH) = remember(configuration) {
            com.HojuNK.essent_all.util.getRealScreenSize(context)
        }

        val bmpW = if (!isLiveMode && currentStaticBitmap != null && currentStaticBitmap.width > 0) currentStaticBitmap.width.toFloat() else realW.toFloat()
        val bmpH = if (!isLiveMode && currentStaticBitmap != null && currentStaticBitmap.height > 0) currentStaticBitmap.height.toFloat() else realH.toFloat()

        var imgX = 0f
        var imgY = 0f
        var scaleX = 1f
        var scaleY = 1f

        if (bmpW > 0 && bmpH > 0) {
            if (isPortrait) {
                val scale = containerW / bmpW
                scaleX = scale
                scaleY = scale
                val scaledH = bmpH * scale
                imgX = 0f
                imgY = containerH - scaledH
            } else {
                val scale = containerH / bmpH
                scaleX = scale
                scaleY = scale
                val scaledW = bmpW * scale
                imgY = 0f
                imgX = if (rotation == Surface.ROTATION_90 || rotation != Surface.ROTATION_270) {
                    containerW - scaledW
                } else {
                    0f
                }
            }
        }

        // Screenshot background (drawn ONLY in Static/Screenshot mode)
        if (!isLiveMode && currentStaticBitmap != null) {
            Image(
                bitmap = currentStaticBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = contentScale,
                alignment = alignment,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Overlay canvas & gesture detection
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isFreeSelecting, selectionLayout, activeTextItems, imgX, imgY, scaleX, scaleY) {
                    if (isFreeSelecting && selectionLayout != null) {
                        var draggingHandle: CaretHandle? = null
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val posA = selectionLayout.caretPos(caretA ?: selectionLayout.first())
                                val posB = selectionLayout.caretPos(caretB ?: selectionLayout.last())
                                val screenAx = imgX + posA.x * scaleX
                                val screenAy = imgY + (posA.top + posA.bottom) / 2f * scaleY
                                val screenBx = imgX + posB.x * scaleX
                                val screenBy = imgY + (posB.top + posB.bottom) / 2f * scaleY

                                val distA = kotlin.math.abs(startOffset.x - screenAx) + kotlin.math.abs(startOffset.y - screenAy)
                                val distB = kotlin.math.abs(startOffset.x - screenBx) + kotlin.math.abs(startOffset.y - screenBy)

                                draggingHandle = if (distA < distB) CaretHandle.A else CaretHandle.B
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val currentPos = change.position
                                val bx = (currentPos.x - imgX) / scaleX
                                val by = (currentPos.y - imgY) / scaleY
                                val hit = selectionLayout.hit(bx, by)
                                if (hit != null) {
                                    if (draggingHandle == CaretHandle.A) caretA = hit
                                    else caretB = hit
                                    if (overlayState != ScreenSearchOverlayState.MINIMAL && activeSelectedText.isNotEmpty()) {
                                        performTranslation(activeSelectedText, targetLanguage)
                                    }
                                }
                            },
                            onDragEnd = { draggingHandle = null },
                            onDragCancel = { draggingHandle = null }
                        )
                    } else {
                        detectTapGestures(
                            onTap = { tapOffset ->
                                val tapped = activeTextItems.find { item ->
                                    val r = item.boundingBox
                                    val left = imgX + r.left * scaleX
                                    val right = imgX + r.right * scaleX
                                    val top = imgY + r.top * scaleY
                                    val bottom = imgY + r.bottom * scaleY

                                    tapOffset.x >= left && tapOffset.x <= right &&
                                            tapOffset.y >= top && tapOffset.y <= bottom
                                }
                                selectedItem = tapped
                                isFreeSelecting = false
                                caretA = null
                                caretB = null
                                levelsUp = 0
                                translatedText = null
                                detectedSourceLangTag = null
                                isTranslating = false

                                if (tapped != null && overlayState != ScreenSearchOverlayState.MINIMAL) {
                                    performTranslation(tapped.text, targetLanguage)
                                }

                                if (!isLiveMode && tapped != null && currentStaticBitmap != null &&
                                    (currentEngineMode == OcrEngineMode.AUTO || currentEngineMode == OcrEngineMode.DEFAULT) &&
                                    !tapped.refined
                                ) {
                                    refiningId = tapped.id
                                    scope.launch {
                                        val refined = ocrHelper.refineLine(currentStaticBitmap, tapped)
                                        activeTextItems = activeTextItems.map { if (it.id == refined.id) refined else it }
                                        if (selectedItem?.id == refined.id) selectedItem = refined
                                        if (refiningId == refined.id) refiningId = null
                                    }
                                }
                            },
                            onLongPress = { pressOffset ->
                                val bx = (pressOffset.x - imgX) / scaleX
                                val by = (pressOffset.y - imgY) / scaleY
                                val sl = selectionLayout
                                if (sl != null) {
                                    val wordRange = sl.wordAt(bx, by)
                                    if (wordRange != null) {
                                        caretA = wordRange.first
                                        caretB = wordRange.second
                                    } else {
                                        val hitCaret = sl.hit(bx, by)
                                        if (hitCaret != null) {
                                            caretA = hitCaret
                                            caretB = hitCaret
                                        }
                                    }
                                    isFreeSelecting = true
                                    selectedItem = null
                                    translatedText = null
                                    if (overlayState != ScreenSearchOverlayState.MINIMAL && freeSelectedText.isNotEmpty()) {
                                        performTranslation(freeSelectedText, targetLanguage)
                                    }
                                }
                            }
                        )
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (isFreeSelecting && selectionLayout != null && caretA != null && caretB != null) {
                    val highlights = selectionLayout.highlight(caretA!!, caretB!!)
                    highlights.forEach { box ->
                        val drawLeft = imgX + box.l * scaleX
                        val drawTop = imgY + box.t * scaleY
                        val drawW = box.w * scaleX
                        val drawH = box.h * scaleY
                        drawRect(
                            color = Color.White.copy(alpha = 0.4f),
                            topLeft = Offset(drawLeft, drawTop),
                            size = Size(drawW, drawH)
                        )
                    }

                    val posA = selectionLayout.caretPos(caretA!!)
                    val posB = selectionLayout.caretPos(caretB!!)

                    val handleAx = imgX + posA.x * scaleX
                    val handleAy = imgY + posA.top * scaleY
                    val handleAh = (posA.bottom - posA.top) * scaleY

                    val handleBx = imgX + posB.x * scaleX
                    val handleBy = imgY + posB.top * scaleY
                    val handleBh = (posB.bottom - posB.top) * scaleY

                    drawCircle(color = Color.White, radius = 8.dp.toPx(), center = Offset(handleAx, handleAy + handleAh / 2))
                    drawCircle(color = Color.White, radius = 8.dp.toPx(), center = Offset(handleBx, handleBy + handleBh / 2))
                } else {
                    activeTextItems.forEach { item ->
                        val r = item.boundingBox
                        val isSelected = selectedItem?.id == item.id
                        val strokeWidth = if (isSelected) 3.5.dp.toPx() else 1.5.dp.toPx()
                        val fillColor = if (isSelected) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f)
                        val strokeColor = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)

                        val drawLeft = imgX + r.left * scaleX
                        val drawTop = imgY + r.top * scaleY
                        val drawW = r.width() * scaleX
                        val drawH = r.height() * scaleY

                        drawRect(
                            color = fillColor,
                            topLeft = Offset(drawLeft, drawTop),
                            size = Size(drawW, drawH)
                        )
                        drawRect(
                            color = strokeColor,
                            topLeft = Offset(drawLeft, drawTop),
                            size = Size(drawW, drawH),
                            style = Stroke(width = strokeWidth)
                        )
                    }
                }
            }
        }

        // Empty state card when 0 items found
        if (activeTextItems.isEmpty() && !isRescanning) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = darkBg,
                    shape = RoundedCornerShape(28.dp),
                    shadowElevation = 24.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Текст не найден",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isLiveMode) "В активном окне приложения пока не обнаружен текст." else "Движок [${currentEngineMode.badge}] не обнаружил текстовых блоков.",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        if (!isLiveMode) {
                            Button(
                                onClick = { rescanWithEngine(OcrEngineMode.DEFAULT) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Вернуть режим по умолчанию [def]", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // Bottom Panel Container (EXACT Clipboard Overlay Specs & Style - NO OUTER BORDER)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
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
                border = null,
                shadowElevation = 24.dp
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
                    ) {
                        // Top Drag Handle Bar (Exact Clipboard Overlay Spec: 40.dp x 4.dp gray bar in 16.dp Box)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            isDragging = true
                                            dragHeightPx = when (overlayState) {
                                                ScreenSearchOverlayState.MINIMAL -> minimalPx
                                                ScreenSearchOverlayState.COLLAPSED -> collapsedPx
                                                ScreenSearchOverlayState.EXPANDED -> expandedPx
                                            }
                                        },
                                        onDragEnd = {
                                            val distMin = abs(dragHeightPx - minimalPx)
                                            val distCol = abs(dragHeightPx - collapsedPx)
                                            val distExp = abs(dragHeightPx - expandedPx)

                                            overlayState = when {
                                                distMin <= distCol && distMin <= distExp -> ScreenSearchOverlayState.MINIMAL
                                                distCol <= distExp -> ScreenSearchOverlayState.COLLAPSED
                                                else -> ScreenSearchOverlayState.EXPANDED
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
                                .clickable {
                                    overlayState = when (overlayState) {
                                        ScreenSearchOverlayState.MINIMAL -> ScreenSearchOverlayState.COLLAPSED
                                        ScreenSearchOverlayState.COLLAPSED -> ScreenSearchOverlayState.EXPANDED
                                        ScreenSearchOverlayState.EXPANDED -> ScreenSearchOverlayState.COLLAPSED
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.Gray)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Content Area (shown when height > 140.dp)
                        if (currentDisplayHeight > 140.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Header row of Card
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "ОРИГИНАЛЬНЫЙ ТЕКСТ",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                        selectedItem?.let { item ->
                                            if (item.nodeIndex >= 0 && effectiveSnapshot != null && effectiveSnapshot.nodes.isNotEmpty()) {
                                                Surface(
                                                    color = Color(0xFF333333),
                                                    shape = RoundedCornerShape(12.dp),
                                                    border = BorderStroke(1.dp, Color(0xFF444444)),
                                                    modifier = Modifier.clickable {
                                                        levelsUp++
                                                        translatedText = null
                                                        if (activeSelectedText.isNotEmpty()) {
                                                            performTranslation(activeSelectedText, targetLanguage)
                                                        }
                                                    }
                                                ) {
                                                    Text(
                                                        text = if (levelsUp > 0) "▲ шире ($levelsUp)" else "▲ шире",
                                                        color = Color.White,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF333333))
                                            .clickable { overlayState = ScreenSearchOverlayState.MINIMAL },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Collapse",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                // Text Content
                                Text(
                                    text = if (activeSelectedText.isNotEmpty()) activeSelectedText else "Выберите текст на экране для перевода",
                                    color = if (activeSelectedText.isNotEmpty()) Color.White else Color.Gray,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 8,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // Language selector pill
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = Color(0xFF333333),
                                        shape = RoundedCornerShape(20.dp),
                                        border = BorderStroke(1.dp, Color(0xFF444444)),
                                        modifier = Modifier.clickable { showLanguagePicker = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Language,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Перевод на: ${targetLanguage.name}",
                                                color = Color.White,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Icon(
                                                imageVector = Icons.Default.ArrowDropDown,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                // Translation output
                                if (isTranslating) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text("Определение языка и перевод...", color = Color.Gray, fontSize = 13.sp)
                                    }
                                } else if (translatedText != null) {
                                    Surface(
                                        color = Color(0xFF242424),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, Color(0xFF333333)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            val langHeader = if (detectedSourceLangTag != null) {
                                                "ПЕРЕВОД ($detectedSourceLangTag ➔ ${targetLanguage.code.uppercase()})"
                                            } else {
                                                "ПЕРЕВОД (${targetLanguage.code.uppercase()})"
                                            }
                                            Text(
                                                text = langHeader,
                                                color = Color.White.copy(alpha = 0.7f),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = translatedText!!,
                                                color = Color.White,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }

                                // Action buttons in expanded mode
                                if (activeSelectedText.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = {
                                                val textToCopy = translatedText ?: activeSelectedText
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                val clip = ClipData.newPlainText("Recognized Text", textToCopy)
                                                clipboard.setPrimaryClip(clip)
                                                Toast.makeText(context, "Текст скопирован в буфер обмена", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF333333),
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Копировать", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }

                                        Button(
                                            onClick = {
                                                val textToSpeak = translatedText ?: activeSelectedText
                                                ttsEngine?.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "screen_search_tts")
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF333333),
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(imageVector = Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Озвучить", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        // Bottom Icon Button Bar (CircleShape 40.dp buttons like Clipboard Overlay)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // 1. Live / Static Mode Icon Button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (isLiveMode) Color.Red.copy(alpha = 0.85f) else Color(0xFF333333))
                                        .clickable {
                                            val newLive = !isLiveMode
                                            isLiveMode = newLive
                                            onToggleLiveMode(newLive)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isLiveMode) Icons.Default.Videocam else Icons.Default.PhotoCamera,
                                        contentDescription = "Mode",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // 2. OCR Engine Picker Button (Always visible in both Static and Dynamic modes)
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF333333))
                                        .clickable { showEnginePicker = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = currentEngineMode.badge,
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                // 3. Translate Button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (overlayState != ScreenSearchOverlayState.MINIMAL) Color.White else Color(0xFF333333))
                                        .clickable {
                                            if (activeSelectedText.isNotEmpty()) {
                                                overlayState = if (overlayState == ScreenSearchOverlayState.MINIMAL) ScreenSearchOverlayState.COLLAPSED else ScreenSearchOverlayState.MINIMAL
                                                if (overlayState != ScreenSearchOverlayState.MINIMAL) {
                                                    performTranslation(activeSelectedText, targetLanguage)
                                                }
                                            } else {
                                                Toast.makeText(context, "Выберите текст на экране", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Translate,
                                        contentDescription = "Translate",
                                        tint = if (overlayState != ScreenSearchOverlayState.MINIMAL) Color.Black else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // 4. Web Search Button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF333333))
                                        .clickable {
                                            if (activeSelectedText.isNotEmpty()) {
                                                try {
                                                    val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                                                        putExtra(SearchManager.QUERY, activeSelectedText)
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    context.startActivity(intent)
                                                    onClose()
                                                } catch (e: Exception) {
                                                    Toast.makeText(context, "Не удалось открыть поиск", Toast.LENGTH_SHORT).show()
                                                }
                                            } else {
                                                Toast.makeText(context, "Выберите текст на экране", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                // 5. Image Search (Google Lens) Button
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF333333))
                                        .clickable {
                                            val bitmapToSearch = selectedItem?.let { item ->
                                                if (currentStaticBitmap != null) cropBitmap(currentStaticBitmap, item.boundingBox, paddingPx = 8) else null
                                            } ?: currentStaticBitmap
                                            if (bitmapToSearch != null) {
                                                searchImageWithGoogleLens(context, bitmapToSearch)
                                                onClose()
                                            } else {
                                                Toast.makeText(context, "Скриншот недоступен", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "Search Image",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            // 6. Close Button
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF333333))
                                    .clickable { onClose() },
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
        }

        // OCR Engine Selector In-Overlay Panel
        if (showEnginePicker) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .clickable { showEnginePicker = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color(0xFF222222),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ДВИЖОК РАСПОЗНАНАНИЯ (OCR)",
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 0.8.sp
                            )
                            IconButton(
                                onClick = { showEnginePicker = false },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = Color.Gray
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OcrEngineMode.entries.forEach { mode ->
                                val isSelected = mode == currentEngineMode
                                Surface(
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showEnginePicker = false
                                            rescanWithEngine(mode)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = mode.label,
                                            color = if (isSelected) Color.Black else Color.White,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "[${mode.badge}]",
                                            color = if (isSelected) Color.Black.copy(alpha = 0.7f) else Color.Gray,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Language Selector In-Overlay Panel
        if (showLanguagePicker) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f))
                    .clickable { showLanguagePicker = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color(0xFF222222),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .clickable(enabled = false) {}
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ВЫБЕРИТЕ ЯЗЫК ПЕРЕВОДА",
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 0.8.sp
                            )
                            IconButton(
                                onClick = { showLanguagePicker = false },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Close",
                                    tint = Color.Gray
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.heightIn(max = 300.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(TranslationLanguages.ALL) { lang ->
                                val isSelected = lang.code == targetLanguage.code
                                Surface(
                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            targetLanguage = lang
                                            TranslationLanguages.saveTargetLanguage(context, lang.code)
                                            showLanguagePicker = false
                                            if (activeSelectedText.isNotEmpty()) {
                                                performTranslation(activeSelectedText, lang)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = lang.name,
                                            color = if (isSelected) Color.Black else Color.White,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 14.sp
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.Black,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
