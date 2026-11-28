package com.HojuNK.essent_all.util

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Долгое нажатие + протяжка = выделение/снятие диапазона с автоскроллом.
 * События берутся на проходе Initial, то есть раньше пунктов и прокрутки.
 */
@Composable
fun Modifier.dragSelect(
    enabled: Boolean,
    listState: LazyListState,
    ids: List<String>,
    selected: Set<String>,
    onSelectionChange: (Set<String>) -> Unit
): Modifier {
    val currentIds by rememberUpdatedState(ids)
    val currentSelected by rememberUpdatedState(selected)
    val onChange by rememberUpdatedState(onSelectionChange)

    var anchor by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf(emptySet<String>()) }
    var selecting by remember { mutableStateOf(true) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var viewHeight by remember { mutableFloatStateOf(0f) }
    var moved by remember { mutableStateOf(false) }

    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val maxSpeed = with(LocalDensity.current) { 900.dp.toPx() } // в секунду

    fun findIdAt(y: Float, strict: Boolean): String? {
        val info = listState.layoutInfo
        val height = info.viewportSize.height
        if (height == 0) return null
        val pos = y.coerceIn(0f, height - 1f) + info.viewportStartOffset
        val visible = info.visibleItemsInfo
        val hit = visible.firstOrNull { pos < it.offset + it.size }
        val targetItem = if (strict) hit?.takeIf { pos >= it.offset } else (hit ?: visible.lastOrNull())
        val keyStr = targetItem?.key?.toString() ?: return null

        return currentIds.firstOrNull { id ->
            keyStr == id || keyStr == "rule_$id" || keyStr == "macro_$id" || keyStr == "note_$id" || keyStr == "glyph_$id" || keyStr.endsWith(id)
        } ?: currentIds.getOrNull(targetItem.index)
    }

    fun updateRange() {
        val anchorId = anchor ?: return
        val currentId = findIdAt(pointerY, strict = false) ?: return
        val from = currentIds.indexOf(anchorId)
        val to = currentIds.indexOf(currentId)

        if (from < 0 || to !in currentIds.indices) return
        val range = currentIds.subList(minOf(from, to), maxOf(from, to) + 1).toSet()
        onChange(if (selecting) snapshot + range else snapshot - range)
    }

    LaunchedEffect(anchor != null) {
        if (anchor == null) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1_000_000_000f
            last = now
            val zone = minOf(edge, viewHeight / 3f)
            if (!moved || zone <= 0f) continue
            val top = ((zone - pointerY) / zone).coerceIn(0f, 1f)
            val bottom = ((pointerY - (viewHeight - zone)) / zone).coerceIn(0f, 1f)
            val speed = (bottom - top) * maxSpeed
            if (speed != 0f) {
                listState.scrollBy(speed * seconds)
                updateRange()
            }
        }
    }

    return this.pointerInput(enabled, listState, currentIds) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)

            val cancelled = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed || event.changes.size > 1) break
                    val distance = (change.position - down.position).getDistance()
                    if (distance > viewConfiguration.touchSlop) break
                }
                true
            }
            if (cancelled != null) return@awaitEachGesture

            val id = findIdAt(down.position.y, strict = true) ?: return@awaitEachGesture

            snapshot = currentSelected
            selecting = id !in snapshot
            pointerY = down.position.y
            viewHeight = size.height.toFloat()
            moved = false
            anchor = id
            updateRange()

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    event.changes.forEach { it.consume() }
                    if (change == null || !change.pressed) break

                    pointerY = change.position.y
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        moved = true
                    }
                    updateRange()
                }
            } finally {
                anchor = null
            }
        }
    }
}

@Composable
fun Modifier.dragSelect(
    enabled: Boolean,
    gridState: LazyGridState,
    ids: List<String>,
    selected: Set<String>,
    onSelectionChange: (Set<String>) -> Unit
): Modifier {
    val currentIds by rememberUpdatedState(ids)
    val currentSelected by rememberUpdatedState(selected)
    val onChange by rememberUpdatedState(onSelectionChange)

    var anchor by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf(emptySet<String>()) }
    var selecting by remember { mutableStateOf(true) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var viewHeight by remember { mutableFloatStateOf(0f) }
    var moved by remember { mutableStateOf(false) }

    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val maxSpeed = with(LocalDensity.current) { 900.dp.toPx() }

    fun findIdAt(y: Float, strict: Boolean): String? {
        val info = gridState.layoutInfo
        val height = info.viewportSize.height
        if (height == 0) return null
        val pos = y.coerceIn(0f, height - 1f) + info.viewportStartOffset
        val visible = info.visibleItemsInfo
        val hit = visible.firstOrNull { pos < it.offset.y + it.size.height }
        val targetItem = if (strict) hit?.takeIf { pos >= it.offset.y } else (hit ?: visible.lastOrNull())
        val keyStr = targetItem?.key?.toString() ?: return null

        return currentIds.firstOrNull { id ->
            keyStr == id || keyStr == "macro_$id" || keyStr == "glyph_$id" || keyStr.endsWith(id)
        } ?: currentIds.getOrNull(targetItem.index)
    }

    fun updateRange() {
        val anchorId = anchor ?: return
        val currentId = findIdAt(pointerY, strict = false) ?: return
        val from = currentIds.indexOf(anchorId)
        val to = currentIds.indexOf(currentId)

        if (from < 0 || to !in currentIds.indices) return
        val range = currentIds.subList(minOf(from, to), maxOf(from, to) + 1).toSet()
        onChange(if (selecting) snapshot + range else snapshot - range)
    }

    LaunchedEffect(anchor != null) {
        if (anchor == null) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1_000_000_000f
            last = now
            val zone = minOf(edge, viewHeight / 3f)
            if (!moved || zone <= 0f) continue
            val top = ((zone - pointerY) / zone).coerceIn(0f, 1f)
            val bottom = ((pointerY - (viewHeight - zone)) / zone).coerceIn(0f, 1f)
            val speed = (bottom - top) * maxSpeed
            if (speed != 0f) {
                gridState.scrollBy(speed * seconds)
                updateRange()
            }
        }
    }

    return this.pointerInput(enabled, gridState, currentIds) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)

            val cancelled = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed || event.changes.size > 1) break
                    val distance = (change.position - down.position).getDistance()
                    if (distance > viewConfiguration.touchSlop) break
                }
                true
            }
            if (cancelled != null) return@awaitEachGesture

            val id = findIdAt(down.position.y, strict = true) ?: return@awaitEachGesture

            snapshot = currentSelected
            selecting = id !in snapshot
            pointerY = down.position.y
            viewHeight = size.height.toFloat()
            moved = false
            anchor = id
            updateRange()

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    event.changes.forEach { it.consume() }
                    if (change == null || !change.pressed) break

                    pointerY = change.position.y
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        moved = true
                    }
                    updateRange()
                }
            } finally {
                anchor = null
            }
        }
    }
}

@Composable
fun Modifier.dragSelect(
    enabled: Boolean,
    staggeredGridState: LazyStaggeredGridState,
    ids: List<String>,
    selected: Set<String>,
    onSelectionChange: (Set<String>) -> Unit
): Modifier {
    val currentIds by rememberUpdatedState(ids)
    val currentSelected by rememberUpdatedState(selected)
    val onChange by rememberUpdatedState(onSelectionChange)

    var anchor by remember { mutableStateOf<String?>(null) }
    var snapshot by remember { mutableStateOf(emptySet<String>()) }
    var selecting by remember { mutableStateOf(true) }
    var pointerY by remember { mutableFloatStateOf(0f) }
    var viewHeight by remember { mutableFloatStateOf(0f) }
    var moved by remember { mutableStateOf(false) }

    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val maxSpeed = with(LocalDensity.current) { 900.dp.toPx() }

    fun findIdAt(y: Float, strict: Boolean): String? {
        val info = staggeredGridState.layoutInfo
        val height = info.viewportSize.height
        if (height == 0) return null
        val pos = y.coerceIn(0f, height - 1f) + info.viewportStartOffset
        val visible = info.visibleItemsInfo
        val hit = visible.firstOrNull { pos < it.offset.y + it.size.height }
        val targetItem = if (strict) hit?.takeIf { pos >= it.offset.y } else (hit ?: visible.lastOrNull())
        val keyStr = targetItem?.key?.toString() ?: return null

        return currentIds.firstOrNull { id ->
            keyStr == id || keyStr == "note_$id" || keyStr.endsWith(id)
        } ?: currentIds.getOrNull(targetItem.index)
    }

    fun updateRange() {
        val anchorId = anchor ?: return
        val currentId = findIdAt(pointerY, strict = false) ?: return
        val from = currentIds.indexOf(anchorId)
        val to = currentIds.indexOf(currentId)

        if (from < 0 || to !in currentIds.indices) return
        val range = currentIds.subList(minOf(from, to), maxOf(from, to) + 1).toSet()
        onChange(if (selecting) snapshot + range else snapshot - range)
    }

    LaunchedEffect(anchor != null) {
        if (anchor == null) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / 1_000_000_000f
            last = now
            val zone = minOf(edge, viewHeight / 3f)
            if (!moved || zone <= 0f) continue
            val top = ((zone - pointerY) / zone).coerceIn(0f, 1f)
            val bottom = ((pointerY - (viewHeight - zone)) / zone).coerceIn(0f, 1f)
            val speed = (bottom - top) * maxSpeed
            if (speed != 0f) {
                staggeredGridState.scrollBy(speed * seconds)
                updateRange()
            }
        }
    }

    return this.pointerInput(enabled, staggeredGridState, currentIds) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)

            val cancelled = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed || event.changes.size > 1) break
                    val distance = (change.position - down.position).getDistance()
                    if (distance > viewConfiguration.touchSlop) break
                }
                true
            }
            if (cancelled != null) return@awaitEachGesture

            val id = findIdAt(down.position.y, strict = true) ?: return@awaitEachGesture

            snapshot = currentSelected
            selecting = id !in snapshot
            pointerY = down.position.y
            viewHeight = size.height.toFloat()
            moved = false
            anchor = id
            updateRange()

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                    event.changes.forEach { it.consume() }
                    if (change == null || !change.pressed) break

                    pointerY = change.position.y
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        moved = true
                    }
                    updateRange()
                }
            } finally {
                anchor = null
            }
        }
    }
}
