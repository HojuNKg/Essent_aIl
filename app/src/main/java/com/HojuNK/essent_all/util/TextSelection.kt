package com.HojuNK.essent_all.util

import java.text.BreakIterator
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Выделение текста по символам поверх распознанных блоков. Чистая логика без Android (тестируется на JVM).
 *
 * Идея: у блока известны только текст и общая рамка. Положение каждой буквы вычисляется так:
 *  1. по самому скриншоту находятся строки текста и слова внутри блока (проекция «чернил» на оси);
 *  2. текст блока делится по этим строкам (перенос слов подбирается так, чтобы число строк совпало);
 *  3. внутри слова/строки буквы раскладываются пропорционально их ширине (measure).
 * Так подсветка совпадает с глифами на картинке для любого выравнивания и шрифта.
 */

typealias Measure = (String) -> Float

data class Box(val l: Float, val t: Float, val r: Float, val b: Float) {
    val w get() = r - l
    val h get() = b - t
    val cx get() = (l + r) / 2f
    val cy get() = (t + b) / 2f
}

/** Строка текста, найденная на картинке (координаты в пикселях скриншота). */
data class InkLine(val top: Int, val bottom: Int, val left: Int, val right: Int, val words: List<IntRange>)

data class CharBox(val box: Box, val line: Int)

class BlockLayout(val text: String, val chars: List<CharBox>, val lines: List<Box>, val bounds: Box)

data class CaretPos(val x: Float, val top: Float, val bottom: Float)

data class Caret(val block: Int, val offset: Int) : Comparable<Caret> {
    override fun compareTo(other: Caret): Int =
        if (block != other.block) block.compareTo(other.block) else offset.compareTo(other.offset)

    /** Если текст блока изменился (уточнение OCR), сдвигаем каретку пропорционально. */
    fun remap(blockIdx: Int, oldLen: Int, newLen: Int): Caret =
        if (block != blockIdx) this
        else Caret(block, if (oldLen <= 0) 0 else (offset.toLong() * newLen / oldLen).toInt().coerceIn(0, newLen))
}

// ---------------------------------------------------------------------------------------------
// Поиск строк и слов на картинке
// ---------------------------------------------------------------------------------------------

object InkAnalyzer {

    /** @param px ARGB-пиксели области w×h, ox/oy смещение области в координатах скриншота. */
    fun analyze(px: IntArray, w: Int, h: Int, ox: Int, oy: Int): List<InkLine> {
        if (w < 6 || h < 6 || px.size < w * h) return emptyList()

        // Фон = самый частый цвет по рамке области
        val hist = HashMap<Int, Int>()
        fun ring(x: Int, y: Int) {
            val p = px[y * w + x]
            val key = (((p shr 16) and 0xFF) shr 3 shl 10) or (((p shr 8) and 0xFF) shr 3 shl 5) or ((p and 0xFF) shr 3)
            hist.merge(key, 1, Int::plus)
        }
        for (x in 0 until w) { ring(x, 0); ring(x, 1); ring(x, h - 1); ring(x, h - 2) }
        for (y in 2 until h - 2) { ring(0, y); ring(1, y); ring(w - 1, y); ring(w - 2, y) }
        val bgKey = hist.maxByOrNull { it.value }!!.key
        val br = ((bgKey shr 10) and 31) * 8 + 4
        val bg = ((bgKey shr 5) and 31) * 8 + 4
        val bb = (bgKey and 31) * 8 + 4

        val ink = BooleanArray(w * h)
        var inkCount = 0
        for (i in 0 until w * h) {
            val p = px[i]
            val d = abs(((p shr 16) and 0xFF) - br) + abs(((p shr 8) and 0xFF) - bg) + abs((p and 0xFF) - bb)
            if (d >= 80) { ink[i] = true; inkCount++ }
        }
        // Слишком много «чернил»: фон-картинка, строки не найти
        if (inkCount == 0 || inkCount > 0.55 * w * h) return emptyList()

        val rowInk = BooleanArray(h) { y ->
            var c = 0
            for (x in 0 until w) if (ink[y * w + x]) c++
            c >= 1
        }
        val runs = ArrayList<IntArray>()
        var y = 0
        while (y < h) {
            if (rowInk[y]) {
                var e = y
                while (e + 1 < h && rowInk[e + 1]) e++
                runs += intArrayOf(y, e)
                y = e + 1
            } else y++
        }
        if (runs.isEmpty()) return emptyList()

        val maxH = runs.maxOf { it[1] - it[0] + 1 }
        val small = 0.35 * maxH
        val gapLimit = max(2, (0.25 * maxH).toInt())
        // Точки над «ё», подчёркивания и т.п. приклеиваем к соседней строке
        val merged = ArrayList<IntArray>()
        for (r in runs) {
            val last = merged.lastOrNull()
            val rh = r[1] - r[0] + 1
            if (last != null && (rh < small || (last[1] - last[0] + 1) < small) && r[0] - last[1] - 1 <= gapLimit) last[1] = r[1]
            else merged += r.copyOf()
        }
        val lines = if (merged.size > 1) merged.filter { it[1] - it[0] + 1 >= small } else merged

        val out = ArrayList<InkLine>()
        for (run in lines) {
            val lineH = run[1] - run[0] + 1
            val col = BooleanArray(w)
            for (yy in run[0]..run[1]) for (x in 0 until w) if (ink[yy * w + x]) col[x] = true
            val first = col.indexOfFirst { it }
            val last = col.indexOfLast { it }
            if (first < 0) continue
            val gapMin = max(2, (0.22 * lineH).roundToInt())
            val words = ArrayList<IntRange>()
            var start = first
            var gap = 0
            for (x in first..last) {
                if (col[x]) {
                    if (gap >= gapMin) { words += (start + ox)..(x - gap - 1 + ox); start = x }
                    gap = 0
                } else gap++
            }
            words += (start + ox)..(last + ox)
            out += InkLine(run[0] + oy, run[1] + oy, first + ox, last + ox, words)
        }
        return out
    }
}

// ---------------------------------------------------------------------------------------------
// Раскладка символов блока
// ---------------------------------------------------------------------------------------------

object BlockLayouter {

    private fun isCjk(c: Char): Boolean {
        val s = Character.UnicodeScript.of(c.code)
        return s == Character.UnicodeScript.HAN || s == Character.UnicodeScript.HIRAGANA || s == Character.UnicodeScript.KATAKANA
    }

    fun layout(text: String, rect: Box, ink: List<InkLine>, measure: Measure): BlockLayout {
        val lines = if (ink.isEmpty())
            listOf(InkLine(rect.t.toInt(), rect.b.toInt(), rect.l.toInt(), max(rect.l.toInt() + 1, rect.r.toInt() - 1), emptyList()))
        else ink
        val lineBoxes = lines.map { Box(it.left.toFloat(), it.top.toFloat(), (it.right + 1).toFloat(), (it.bottom + 1).toFloat()) }
        if (text.isEmpty()) return BlockLayout(text, emptyList(), lineBoxes, rect)

        val starts = lineStarts(text, lines, measure)
        val chars = arrayOfNulls<CharBox>(text.length)
        for (li in lines.indices) {
            val from = starts[li]
            val to = if (li + 1 < starts.size) starts[li + 1] else text.length   // [from, to)
            placeLine(text, from, to, li, lines[li], measure, chars)
        }
        return BlockLayout(text, chars.map { it!! }, lineBoxes, rect)
    }

    /** Начала строк: перенос по словам подбирается так, чтобы строк было ровно столько, сколько нашли на картинке. */
    private fun lineStarts(text: String, lines: List<InkLine>, measure: Measure): List<Int> {
        val L = lines.size
        val hasBreaks = text.contains('\n')
        if (L == 1 && !hasBreaks) return listOf(0)

        val widths = lines.map { (it.right - it.left + 1).toFloat() }
        val W = widths.max()
        val s0 = lines.map { (it.bottom - it.top + 1).toFloat() }.sorted()[L / 2].coerceAtLeast(6f)

        var best: List<Int>? = null
        var bestCost = Double.MAX_VALUE
        var s = 6f
        while (s <= 140f) {
            val st = wrap(text, W, s, measure)
            if (st.size == L) {
                val cost = abs(ln((s / s0).toDouble()))
                if (cost < bestCost) { bestCost = cost; best = st }
            }
            s *= 1.06f
        }
        if (best != null) return best

        // Запасной вариант: раздаём символы по строкам пропорционально ширине строк
        val clean = text.map { if (it == '\n') ' ' else it }.joinToString("")
        val total = measure(clean).coerceAtLeast(1e-3f)
        val scale = widths.sum() / total
        val out = ArrayList<Int>()
        out += 0
        var acc = 0f
        var cap = widths[0]
        var li = 0
        for (i in clean.indices) {
            acc = measure(clean.substring(0, i + 1)) * scale
            if (acc > cap && li + 1 < L) { out += i; li++; cap += widths[li] }
        }
        while (out.size < L) out += text.length
        return out
    }

    /** Жадный перенос; абзацы по '\n'; пустые абзацы строк не создают. */
    private fun wrap(text: String, width: Float, s: Float, measure: Measure): List<Int> {
        val starts = ArrayList<Int>()
        val n = text.length
        var i = 0
        while (i < n) {
            val pe = text.indexOf('\n', i).let { if (it < 0) n else it }
            if (text.substring(i, pe).isNotBlank()) {
                var lineStart = i
                starts += i
                var pos = i
                while (pos < pe) {
                    var j = pos
                    if (isCjk(text[pos])) j = pos + 1
                    else {
                        while (j < pe && text[j] != ' ' && !isCjk(text[j])) j++
                        while (j < pe && text[j] == ' ') j++
                    }
                    var te = j
                    while (te > lineStart && text[te - 1] == ' ') te--
                    if (lineStart < pos && measure(text.substring(lineStart, te)) * s > width) {
                        starts += pos
                        lineStart = pos
                    }
                    pos = j
                }
            }
            i = pe + 1
        }
        if (starts.isEmpty()) starts += 0
        starts[0] = 0
        return starts
    }

    private fun placeLine(text: String, from: Int, to: Int, li: Int, ink: InkLine, measure: Measure, out: Array<CharBox?>) {
        val top = ink.top.toFloat()
        val bottom = (ink.bottom + 1).toFloat()
        var effEnd = to
        while (effEnd > from && (text[effEnd - 1] == ' ' || text[effEnd - 1] == '\n')) effEnd--

        fun put(i: Int, l: Float, r: Float) { out[i] = CharBox(Box(l, top, max(l, r), bottom), li) }
        val lineL = ink.left.toFloat()
        val lineR = (ink.right + 1).toFloat()
        if (effEnd <= from) { for (i in from until to) put(i, lineL, lineL); return }

        // токены (слова между пробелами) строки
        val tokens = ArrayList<IntRange>()
        var i = from
        while (i < effEnd) {
            if (text[i] == ' ') { i++; continue }
            var e = i
            while (e < effEnd && text[e] != ' ') e++
            tokens += i until e
            i = e
        }

        if (ink.words.size == tokens.size && tokens.isNotEmpty()) {
            // слова на картинке и в тексте совпали по числу: каждое слово по своему отрезку
            for ((k, tr) in tokens.withIndex()) {
                val seg = ink.words[k]
                val sl = seg.first.toFloat()
                val sw = (seg.last + 1 - seg.first).toFloat()
                val tok = text.substring(tr.first, tr.last + 1)
                val tw = measure(tok).coerceAtLeast(1e-3f)
                for (p in tr) {
                    val l = sl + sw * measure(text.substring(tr.first, p)) / tw
                    val r = sl + sw * measure(text.substring(tr.first, p + 1)) / tw
                    put(p, l, r)
                }
                // пробелы между этим словом и следующим
                if (k + 1 < tokens.size) {
                    val gapL = (seg.last + 1).toFloat()
                    val gapR = ink.words[k + 1].first.toFloat()
                    val nsp = tokens[k + 1].first - (tr.last + 1)
                    for (q in 0 until nsp) put(tr.last + 1 + q, gapL + (gapR - gapL) * q / nsp, gapL + (gapR - gapL) * (q + 1) / nsp)
                }
            }
            for (p in from until tokens.first().first) put(p, lineL, lineL)
            for (p in (tokens.last().last + 1) until to) put(p, lineR, lineR)
        } else {
            val seg = text.substring(from, effEnd)
            val tw = measure(seg).coerceAtLeast(1e-3f)
            for (p in from until effEnd) {
                val l = lineL + (lineR - lineL) * measure(text.substring(from, p)) / tw
                val r = lineL + (lineR - lineL) * measure(text.substring(from, p + 1)) / tw
                put(p, l, r)
            }
            for (p in effEnd until to) put(p, lineR, lineR)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Модель выделения
// ---------------------------------------------------------------------------------------------

class SelectionLayout(
    val blocks: List<BlockLayout>,
    /** itemIndex[i] = индекс исходного элемента для i-го блока в порядке чтения */
    val itemIndex: List<Int>,
    private val rowOf: List<Int>
) {
    companion object {
        fun build(texts: List<String>, boxes: List<Box>, inks: List<List<InkLine>>, measure: Measure): SelectionLayout {
            val (order, rows) = readingOrder(boxes)
            val blocks = order.map { BlockLayouter.layout(texts[it], boxes[it], inks[it], measure) }
            return SelectionLayout(blocks, order, rows)
        }

        /** Порядок чтения: строки сверху вниз, внутри строки слева направо. Детерминированно (без нетранзитивных сравнений). */
        fun readingOrder(boxes: List<Box>): Pair<List<Int>, List<Int>> {
            val idx = boxes.indices.sortedWith(compareBy({ boxes[it].cy }, { boxes[it].l }))
            val rows = ArrayList<MutableList<Int>>()
            for (i in idx) {
                val r = rows.lastOrNull()
                if (r != null) {
                    val a = boxes[r.first()]
                    if (boxes[i].cy - a.cy <= 0.5f * a.h) { r += i; continue }
                }
                rows += mutableListOf(i)
            }
            val order = ArrayList<Int>()
            val rowIds = ArrayList<Int>()
            rows.forEachIndexed { ri, r -> r.sortedBy { boxes[it].l }.forEach { order += it; rowIds += ri } }
            return order to rowIds
        }
    }

    fun modelIndexOfItem(item: Int) = itemIndex.indexOf(item)
    fun first() = Caret(0, 0)
    fun last() = Caret(blocks.size - 1, blocks.last().text.length)

    fun caretPos(c: Caret): CaretPos {
        val b = blocks[c.block]
        if (b.chars.isEmpty()) return CaretPos(b.bounds.l, b.bounds.t, b.bounds.b)
        val ch = if (c.offset < b.chars.size) b.chars[c.offset] else b.chars.last()
        val x = if (c.offset < b.chars.size) ch.box.l else ch.box.r
        val line = b.lines[ch.line]
        return CaretPos(x, line.t, line.b)
    }

    private fun dist(b: Box, x: Float, y: Float): Float {
        val dx = max(max(b.l - x, 0f), x - b.r)
        val dy = max(max(b.t - y, 0f), y - b.b)
        return dx * dx + dy * dy
    }

    private fun nearestBlock(x: Float, y: Float): Int {
        var best = -1
        var bd = Float.MAX_VALUE
        for ((i, b) in blocks.withIndex()) {
            if (b.chars.isEmpty()) continue
            val d = dist(b.bounds, x, y)
            if (d < bd) { bd = d; best = i }
        }
        return best
    }

    private fun lineAt(b: BlockLayout, y: Float): Int {
        var best = 0
        var bd = Float.MAX_VALUE
        for ((i, l) in b.lines.withIndex()) {
            val d = if (y < l.t) l.t - y else if (y > l.b) y - l.b else 0f
            if (d < bd) { bd = d; best = i }
        }
        return best
    }

    private fun snap(text: String, off: Int) =
        if (off in 1 until text.length && Character.isLowSurrogate(text[off]) && Character.isHighSurrogate(text[off - 1])) off - 1 else off

    /** Ближайшая граница между символами к точке (x, y). */
    fun hit(x: Float, y: Float): Caret? {
        val bi = nearestBlock(x, y)
        if (bi < 0) return null
        val b = blocks[bi]
        val li = lineAt(b, y)
        var off = -1
        var lastInLine = -1
        for ((i, c) in b.chars.withIndex()) {
            if (c.line != li) continue
            lastInLine = i
            if (c.box.w > 0f && c.box.cx > x) { off = i; break }
        }
        if (off < 0) off = lastInLine + 1
        return Caret(bi, snap(b.text, off))
    }

    /** Слово под точкой: пара кареток (начало, конец). */
    fun wordAt(x: Float, y: Float): Pair<Caret, Caret>? {
        val bi = nearestBlock(x, y)
        if (bi < 0) return null
        val b = blocks[bi]
        val li = lineAt(b, y)
        var idx = -1
        var bd = Float.MAX_VALUE
        for ((i, c) in b.chars.withIndex()) {
            if (c.line != li || c.box.w <= 0f) continue
            val d = if (x < c.box.l) c.box.l - x else if (x > c.box.r) x - c.box.r else 0f
            if (d < bd) { bd = d; idx = i }
        }
        if (idx < 0) return null
        val bi2 = BreakIterator.getWordInstance(Locale.getDefault())
        bi2.setText(b.text)
        var end = bi2.following(idx)
        if (end == BreakIterator.DONE) end = b.text.length
        var start = bi2.preceding(end - 1).let { if (it == BreakIterator.DONE) 0 else it }
        if (start > idx) start = idx
        if (b.text.substring(start, end).isBlank()) { start = idx; end = idx + 1 }
        return Caret(bi, snap(b.text, start)) to Caret(bi, min(b.text.length, end))
    }

    private fun sep(a: Int, b: Int) = if (rowOf[a] == rowOf[b]) " " else "\n"

    fun text(a: Caret, b: Caret): String {
        val (s, e) = if (a <= b) a to b else b to a
        val sb = StringBuilder()
        for (bi in s.block..e.block) {
            val t = blocks[bi].text
            val from = if (bi == s.block) s.offset else 0
            val to = if (bi == e.block) e.offset else t.length
            val piece = if (from < to) t.substring(from, to) else ""
            if (piece.isEmpty() && bi != s.block && bi != e.block) continue
            if (sb.isNotEmpty() && piece.isNotEmpty()) sb.append(sep(bi - 1, bi))
            sb.append(piece)
        }
        return sb.toString()
    }

    /** Прямоугольники подсветки: по одному на строку каждого затронутого блока. */
    fun highlight(a: Caret, b: Caret): List<Box> {
        val (s, e) = if (a <= b) a to b else b to a
        val out = ArrayList<Box>()
        for (bi in s.block..e.block) {
            val bl = blocks[bi]
            val from = if (bi == s.block) s.offset else 0
            val to = if (bi == e.block) e.offset else bl.text.length
            val perLine = LinkedHashMap<Int, FloatArray>()
            for (i in from until min(to, bl.chars.size)) {
                val c = bl.chars[i]
                if (c.box.w <= 0f) continue
                val v = perLine.getOrPut(c.line) { floatArrayOf(c.box.l, c.box.r) }
                v[0] = min(v[0], c.box.l); v[1] = max(v[1], c.box.r)
            }
            for ((li, v) in perLine) out += Box(v[0], bl.lines[li].t, v[1], bl.lines[li].b)
        }
        return out
    }
}
