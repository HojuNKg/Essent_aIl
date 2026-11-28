package com.HojuNK.essent_all.util

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState as FoundationLazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

interface AutoScrollableState {
    fun dispatchRawDelta(delta: Float): Float
}

fun FoundationLazyListState.asAutoScrollable() = object : AutoScrollableState {
    override fun dispatchRawDelta(delta: Float): Float = this@asAutoScrollable.dispatchRawDelta(delta)
}

fun LazyGridState.asAutoScrollable() = object : AutoScrollableState {
    override fun dispatchRawDelta(delta: Float): Float = this@asAutoScrollable.dispatchRawDelta(delta)
}

fun LazyStaggeredGridState.asAutoScrollable() = object : AutoScrollableState {
    override fun dispatchRawDelta(delta: Float): Float = this@asAutoScrollable.dispatchRawDelta(delta)
}

class DragToSelectState {
    var containerBounds by mutableStateOf<Rect?>(null)
    val itemPositions = mutableStateMapOf<Int, Rect>()
    var isPainting by mutableStateOf(false)
    var targetState by mutableStateOf(true)
    var currentPointerY by mutableFloatStateOf(0f)
    var currentPointerPos by mutableStateOf<Offset?>(null)
}

@Composable
fun rememberDragToSelectState(): DragToSelectState {
    return remember { DragToSelectState() }
}

@Composable
fun Modifier.dragToSelectHandler(
    state: DragToSelectState,
    itemsCount: Int,
    getItemId: (Int) -> String,
    selectedIds: Set<String>,
    onSelectionChanged: (Set<String>) -> Unit,
    isSelectionMode: Boolean,
    autoScrollState: AutoScrollableState?,
    autoScrollThreshold: Dp = 70.dp,
    maxScrollSpeedDp: Dp = 15.dp
): Modifier {
    val density = LocalDensity.current
    val thresholdPx = with(density) { autoScrollThreshold.toPx() }
    val maxScrollSpeedPx = with(density) { maxScrollSpeedDp.toPx() }

    LaunchedEffect(state.isPainting) {
        if (state.isPainting) {
            while (state.isPainting) {
                val bounds = state.containerBounds
                val y = state.currentPointerY
                if (bounds != null && bounds.height > 0f) {
                    val topThreshold = bounds.top + thresholdPx
                    val bottomThreshold = bounds.bottom - thresholdPx

                    var delta = 0f
                    if (y < topThreshold) {
                        val factor = ((topThreshold - y) / thresholdPx).coerceIn(0.1f, 3.0f)
                        delta = -maxScrollSpeedPx * factor
                    } else if (y > bottomThreshold) {
                        val factor = ((y - bottomThreshold) / thresholdPx).coerceIn(0.1f, 3.0f)
                        delta = maxScrollSpeedPx * factor
                    }

                    if (delta != 0f && autoScrollState != null) {
                        autoScrollState.dispatchRawDelta(delta)

                        val pos = state.currentPointerPos
                        if (pos != null) {
                            state.itemPositions.entries.find { (_, rect) -> rect.contains(pos) }?.key?.let { idx ->
                                val key = getItemId(idx)
                                if (selectedIds.contains(key) != state.targetState) {
                                    val newSel = if (state.targetState) selectedIds + key else selectedIds - key
                                    onSelectionChanged(newSel)
                                }
                            }
                        }
                    }
                }
                delay(16)
            }
        }
    }

    if (!isSelectionMode) return this

    return this.pointerInput(itemsCount, isSelectionMode, selectedIds) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val containerTopLeft = state.containerBounds?.topLeft ?: Offset.Zero
            val startPosInRoot = down.position + containerTopLeft

            val hitIndex = state.itemPositions.entries.find { (_, rect) ->
                rect.contains(startPosInRoot)
            }?.key

            if (hitIndex != null) {
                val key = getItemId(hitIndex)
                val target = !selectedIds.contains(key)
                state.targetState = target
                state.isPainting = true
                state.currentPointerPos = startPosInRoot
                state.currentPointerY = startPosInRoot.y

                val newSel = if (target) selectedIds + key else selectedIds - key
                onSelectionChanged(newSel)
            }

            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val isReleased = event.type == PointerEventType.Release || event.changes.all { !it.pressed }
                    val change = event.changes.firstOrNull()

                    if (change != null) {
                        val currPos = change.position + containerTopLeft
                        state.currentPointerPos = currPos
                        state.currentPointerY = currPos.y

                        state.itemPositions.entries.find { (_, rect) -> rect.contains(currPos) }?.key?.let { idx ->
                            val key = getItemId(idx)
                            if (selectedIds.contains(key) != state.targetState) {
                                val newSel = if (state.targetState) selectedIds + key else selectedIds - key
                                onSelectionChanged(newSel)
                            }
                        }
                    }

                    if (isReleased) {
                        break
                    }
                }
            } finally {
                state.isPainting = false
                state.currentPointerPos = null
            }
        }
    }
}
