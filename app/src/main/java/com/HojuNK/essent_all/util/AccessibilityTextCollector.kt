package com.HojuNK.essent_all.util

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo

class TNode(
    val text: String?,
    val rect: Rect,
    val visible: Boolean,
    val parent: Int
)

fun getRealScreenSize(context: Context): Pair<Int, Int> {
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val bounds = wm.currentWindowMetrics.bounds
        bounds.width() to bounds.height()
    } else {
        val dm = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        dm.widthPixels to dm.heightPixels
    }
}

/**
 * Снимок текста экрана, прочитанный из дерева доступности (то же, что читает TalkBack).
 * Берётся в момент скриншота, ДО показа оверлея, и хранится вместе со скриншотом.
 */
class A11ySnapshot(
    val items: List<ScreenTextItem>,
    /** Доля площади экрана, занятая «немыми» узлами (картинки, WebView, Surface): там текст дерево не покажет. */
    val opaqueShare: Float,
    val nodes: List<TNode> = emptyList()
)

object AccessibilityTextCollector {

    private val OPAQUE_CLASSES = setOf(
        "android.widget.ImageView",
        "android.view.SurfaceView",
        "android.view.TextureView",
        "android.webkit.WebView"
    )
    private const val MAX_NODES = 6000
    private const val MAX_DEPTH = 80

    /**
     * @param bmpW, bmpH размеры скриншота: рамки узлов пересчитываются в его пиксели,
     *                   потому что оверлей рисует рамки по координатам битмапа.
     */
    fun collect(service: AccessibilityService, bmpW: Int, bmpH: Int): A11ySnapshot {
        val (realW, realH) = getRealScreenSize(service)
        val screenW = realW.coerceAtLeast(1)
        val screenH = realH.coerceAtLeast(1)
        val screenRect = Rect(0, 0, screenW, screenH)
        val sx = bmpW.toFloat() / screenW
        val sy = bmpH.toFloat() / screenH

        val nodes = ArrayList<TNode>()
        val items = ArrayList<ScreenTextItem>()
        val visitedHolder = IntArray(1)
        val opaqueAreaHolder = LongArray(1)

        val root = service.rootInActiveWindow
        if (root != null) {
            walk(root, 0, -1, screenRect, sx, sy, nodes, items, visitedHolder, opaqueAreaHolder)
        }

        val dedupedItems = dedupe(items)
            .sortedWith(compareBy({ it.boundingBox.top }, { it.boundingBox.left }))
            .mapIndexed { i, it -> it.copy(id = "a11y_$i") }

        val share = (opaqueAreaHolder[0].toFloat() / (screenW.toLong() * screenH).toFloat()).coerceIn(0f, 1f)
        return A11ySnapshot(dedupedItems, share, nodes)
    }

    private fun walk(
        n: AccessibilityNodeInfo,
        depth: Int,
        parentIdx: Int,
        screenRect: Rect,
        sx: Float,
        sy: Float,
        nodes: MutableList<TNode>,
        items: MutableList<ScreenTextItem>,
        visitedHolder: IntArray,
        opaqueAreaHolder: LongArray
    ) {
        if (depth > MAX_DEPTH || visitedHolder[0]++ > MAX_NODES) return
        if (n.isPassword) return // пароли не читаем никогда

        val text = n.text?.toString()?.trim()
        val r = Rect()
        n.getBoundsInScreen(r)
        val visible = n.isVisibleToUser

        val nodeIdx = nodes.size
        nodes += TNode(text, r, visible, parentIdx)

        val visiblePart = Rect(r)
        val onScreen = visiblePart.intersect(screenRect) && visiblePart.width() > 2 && visiblePart.height() > 2

        if (onScreen) {
            if (!text.isNullOrEmpty()) {
                // Рамка = видимая часть узла. Текст целиком, даже если на экране он обрезан многоточием.
                val box = Rect(
                    (visiblePart.left * sx).toInt(), (visiblePart.top * sy).toInt(),
                    (visiblePart.right * sx).toInt(), (visiblePart.bottom * sy).toInt()
                )
                items += ScreenTextItem(
                    id = "a11y_tmp_$nodeIdx",
                    text = text,
                    boundingBox = box,
                    engineTag = "a11y",
                    refined = true,
                    nodeIndex = nodeIdx
                )
            } else if (n.childCount == 0 && n.className?.toString() in OPAQUE_CLASSES) {
                opaqueAreaHolder[0] += visiblePart.width().toLong() * visiblePart.height()
            }
        }

        for (i in 0 until n.childCount) {
            val c = n.getChild(i) ?: continue
            walk(c, depth + 1, nodeIdx, screenRect, sx, sy, nodes, items, visitedHolder, opaqueAreaHolder)
        }
    }

    /** Одинаковый текст в одинаковой (или вложенной) рамке: оставляем один. */
    private fun dedupe(items: List<ScreenTextItem>): List<ScreenTextItem> {
        val out = ArrayList<ScreenTextItem>()
        for (c in items.sortedByDescending { it.boundingBox.width().toLong() * it.boundingBox.height() }) {
            val dup = out.any { k -> k.text == c.text && Rect(k.boundingBox).contains(c.boundingBox) }
            if (!dup) out += c
        }
        return out
    }

    /**
     * Нужен ли OCR «про запас»: дерево почти пустое (игра, Canvas, Flutter без semantics)
     * или на экране много картинок/WebView, где текст может быть нарисован пикселями.
     */
    fun needsOcr(s: A11ySnapshot): Boolean = s.items.size < 4 || s.opaqueShare > 0.08f

    /** Строки OCR, которых нет в дереве (по пересечению), добавляются к точному тексту из дерева. */
    fun mergeWithOcr(tree: List<ScreenTextItem>, ocrLines: List<ScreenTextItem>): List<ScreenTextItem> {
        val extra = ocrLines.filter { o ->
            val area = (o.boundingBox.width().toLong() * o.boundingBox.height()).coerceAtLeast(1)
            tree.none { a ->
                val inter = Rect()
                inter.setIntersect(a.boundingBox, o.boundingBox) &&
                        inter.width().toLong() * inter.height() >= 0.5 * area
            }
        }
        return (tree + extra).sortedWith(compareBy({ it.boundingBox.top }, { it.boundingBox.left }))
    }
}

fun isDescendant(nodes: List<TNode>, child: Int, root: Int): Boolean {
    var cur = child
    while (cur >= 0) {
        if (cur == root) return true
        cur = nodes[cur].parent
    }
    return false
}

fun blockText(nodes: List<TNode>, start: Int, levelsUp: Int): String {
    if (nodes.isEmpty() || start !in nodes.indices) return ""
    var root = start
    repeat(levelsUp) {
        if (nodes[root].parent >= 0) {
            root = nodes[root].parent
        }
    }
    return nodes.indices
        .filter { isDescendant(nodes, it, root) && !nodes[it].text.isNullOrBlank() }
        .joinToString("\n") { nodes[it].text!! }
}
