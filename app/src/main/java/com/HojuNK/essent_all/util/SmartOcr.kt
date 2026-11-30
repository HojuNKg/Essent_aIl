package com.HojuNK.essent_all.util

import java.lang.Character.UnicodeScript as S

/**
 * Чистая логика выбора текста строки из результатов нескольких OCR-движков.
 * Без Android-зависимостей, поэтому проверяется обычными unit-тестами.
 *
 * Идея: Tesseract (rus+eng) единственный движок, который САМ решает «кириллица или латиница»,
 * поэтому он арбитр для этих двух письменностей. Остальные движки (ML Kit Chinese/Japanese/
 * Korean/Devanagari) нужны только для «чужих» письменностей, и их слова принимаются
 * лишь в зонах, где такая письменность подтверждена уверенностью и (по возможности) вторым движком.
 */
object OcrTuning {
    const val FOREIGN_MIN_CONF = 0.50f      // минимум уверенности ML Kit для слова чужой письменности
    const val FOREIGN_MIN_SHARE = 0.60f     // доля букв чужой письменности в слове
    const val TESS_VETO_CONF = 0.80f        // Tesseract уверенно видит кириллицу/латиницу в этом месте
    const val TESS_VETO_STRONG = 0.92f      // вето, которое не снимает даже подтверждение вторым движком
    const val LOW_CONF = 0.60f              // слово Tesseract считается сомнительным
    const val LATIN_RESCUE_CONF = 0.80f     // ML Kit Latin может заменить сомнительное слово Tesseract
    const val LATIN_WHOLE_MARGIN = 0.10f    // насколько ML Kit Latin должен быть увереннее Tesseract в целом
}

data class OcrWord(
    val text: String,
    val left: Int, val top: Int, val right: Int, val bottom: Int,
    val conf: Float
) {
    val cx get() = (left + right) / 2f
    val cy get() = (top + bottom) / 2f
    val width get() = (right - left).coerceAtLeast(1)
    val height get() = (bottom - top).coerceAtLeast(1)
}

class EngineOutput(
    val id: String,
    val scripts: Set<S>,
    val words: List<OcrWord>,
    val error: String? = null
) {
    val ok get() = error == null && words.isNotEmpty()
    fun meanConf(): Float = meanConf(words)
}

data class Decision(
    val text: String,
    val sources: List<String>,
    val confidence: Float,
    val note: String = ""
)

fun meanConf(words: List<OcrWord>): Float {
    var weight = 0f
    var sum = 0f
    for (w in words) {
        val n = w.text.count { it.isLetterOrDigit() }.coerceAtLeast(1)
        sum += w.conf * n
        weight += n
    }
    return if (weight == 0f) 0f else sum / weight
}

object ScriptUtil {
    val FOREIGN: Set<S> = setOf(S.HAN, S.HIRAGANA, S.KATAKANA, S.HANGUL, S.DEVANAGARI, S.ARABIC, S.THAI)
    val UNIQUE: Set<S> = setOf(S.HIRAGANA, S.KATAKANA, S.HANGUL, S.DEVANAGARI, S.ARABIC, S.THAI)
    private val CL = setOf(S.CYRILLIC, S.LATIN)

    fun counts(t: String): Map<S, Int> {
        val m = HashMap<S, Int>()
        var i = 0
        while (i < t.length) {
            val cp = t.codePointAt(i)
            i += Character.charCount(cp)
            if (Character.isLetter(cp)) m.merge(S.of(cp), 1, Int::plus)
        }
        return m
    }

    fun letterCount(t: String) = counts(t).values.sum()

    fun share(t: String, set: Set<S>): Float {
        val c = counts(t)
        val total = c.values.sum()
        if (total == 0) return 0f
        return c.filterKeys { it in set }.values.sum().toFloat() / total
    }

    fun isCyrLat(t: String) = letterCount(t) >= 2 && share(t, CL) >= 0.8f

    fun isCjk(cp: Int): Boolean {
        val s = S.of(cp)
        if (s == S.HAN || s == S.HIRAGANA || s == S.KATAKANA) return true
        val b = Character.UnicodeBlock.of(cp)
        return b == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION ||
                b == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
    }

    /** Склейка токенов: между CJK-символами пробел не нужен, в остальных случаях нужен. */
    fun join(tokens: List<String>): String {
        val sb = StringBuilder()
        for (t in tokens) {
            if (t.isEmpty()) continue
            if (sb.isNotEmpty()) {
                val prev = sb.codePointBefore(sb.length)
                val next = t.codePointAt(0)
                if (!(isCjk(prev) && isCjk(next))) sb.append(' ')
            }
            sb.append(t)
        }
        return sb.toString()
    }
}

object SmartOcr {

    private fun overlapX(a: OcrWord, b: OcrWord): Float {
        val inter = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0)
        return inter.toFloat() / minOf(a.width, b.width)
    }

    /** Доля символов более короткой строки, которые есть в более длинной (для сверки иероглифов). */
    private fun glyphOverlap(a: String, b: String): Float {
        val sa = a.filter { it.isLetter() }.toSet()
        val sb = b.filter { it.isLetter() }.toSet()
        if (sa.isEmpty() || sb.isEmpty()) return 0f
        val small = if (sa.size <= sb.size) sa else sb
        val big = if (sa.size <= sb.size) sb else sa
        return small.count { it in big }.toFloat() / small.size
    }

    private class Cand(val e: EngineOutput, val w: OcrWord, var support: Int = 0)

    private class Zone(
        val engine: EngineOutput,
        val words: List<OcrWord>,
        val left: Int, val top: Int, val right: Int, val bottom: Int
    ) {
        fun covers(w: OcrWord) = w.cx >= left && w.cx <= right
        val text get() = ScriptUtil.join(words.sortedBy { it.left }.map { it.text })
        val conf get() = meanConf(words)
    }

    private class Piece(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int,
                        val conf: Float, val src: String) {
        val cy get() = (top + bottom) / 2f
    }

    fun arbitrate(tess: EngineOutput?, latin: EngineOutput?, specialists: List<EngineOutput>): Decision {
        val tessWords = if (tess?.ok == true) tess.words else emptyList()
        val zones = foreignZones(tessWords, specialists)

        val tessKept = tessWords.filter { w -> zones.none { it.covers(w) } }
        val latinKept = (if (latin?.ok == true) latin.words else emptyList()).filter { w -> zones.none { it.covers(w) } }

        val pieces = ArrayList<Piece>()
        val notes = ArrayList<String>()

        // База для обычного текста: Tesseract, кроме случая «чистая латиница, и ML Kit Latin заметно увереннее»
        val tessCyr = ScriptUtil.share(tessKept.joinToString(" ") { it.text }, setOf(S.CYRILLIC))
        val latinOnly = latinKept.isNotEmpty() &&
                ScriptUtil.share(latinKept.joinToString(" ") { it.text }, setOf(S.LATIN)) >= 0.9f
        val useLatinBase = tessCyr < 0.2f && latinOnly &&
                (tessKept.isEmpty() || meanConf(latinKept) > meanConf(tessKept) + OcrTuning.LATIN_WHOLE_MARGIN)

        if (useLatinBase) {
            latinKept.forEach { pieces += Piece(it.text, it.left, it.top, it.right, it.bottom, it.conf, latin!!.id) }
            notes += "latin-base"
        } else {
            val lineIsCyr = tessCyr >= 0.3f
            for (w in tessKept) {
                var text = w.text
                var conf = w.conf
                var src = tess!!.id
                // точечная замена сомнительного слова Tesseract: только если вокруг нет кириллицы
                if (w.conf < OcrTuning.LOW_CONF && !lineIsCyr && ScriptUtil.share(w.text, setOf(S.CYRILLIC)) == 0f) {
                    val alt = latinKept
                        .filter { overlapX(it, w) >= 0.6f && it.conf >= OcrTuning.LATIN_RESCUE_CONF &&
                                ScriptUtil.share(it.text, setOf(S.LATIN)) >= 0.99f }
                        .maxByOrNull { it.conf }
                    if (alt != null) { text = alt.text; conf = alt.conf; src = latin!!.id; notes += "rescued:${w.text}->${alt.text}" }
                }
                pieces += Piece(text, w.left, w.top, w.right, w.bottom, conf, src)
            }
        }

        for (z in zones) pieces += Piece(z.text, z.left, z.top, z.right, z.bottom, z.conf, z.engine.id)

        if (pieces.isEmpty()) return Decision("", emptyList(), 0f, "empty")

        val ordered = order(pieces)
        val lines = ArrayList<String>()
        var row = ArrayList<Piece>()
        var rowBottom = Int.MIN_VALUE
        var rowTop = Int.MAX_VALUE
        for (p in ordered) {
            if (row.isNotEmpty() && !(p.cy <= rowBottom && p.cy >= rowTop)) {
                lines += ScriptUtil.join(row.map { it.text }); row = ArrayList(); rowBottom = Int.MIN_VALUE; rowTop = Int.MAX_VALUE
            }
            row += p; rowBottom = maxOf(rowBottom, p.bottom); rowTop = minOf(rowTop, p.top)
        }
        if (row.isNotEmpty()) lines += ScriptUtil.join(row.map { it.text })

        val used = pieces.map { it.src }.distinct()
        val conf = (pieces.map { it.conf }.average()).toFloat()
        if (zones.isNotEmpty()) notes += "zones=${zones.size}"
        return Decision(lines.joinToString("\n"), used, conf, notes.joinToString(";"))
    }

    private fun order(pieces: List<Piece>): List<Piece> {
        val sorted = pieces.sortedBy { it.cy }
        val rows = ArrayList<MutableList<Piece>>()
        for (p in sorted) {
            val r = rows.lastOrNull()
            if (r != null && p.cy <= r.maxOf { it.bottom } && p.cy >= r.minOf { it.top }) r += p
            else rows += mutableListOf(p)
        }
        return rows.flatMap { r -> r.sortedBy { it.left } }
    }

    // ---- зоны чужих письменностей ----

    private fun foreignZones(tessWords: List<OcrWord>, specialists: List<EngineOutput>): List<Zone> {
        val cands = ArrayList<Cand>()
        for (e in specialists) {
            if (!e.ok) continue
            val fscripts = e.scripts intersect ScriptUtil.FOREIGN
            if (fscripts.isEmpty()) continue
            for (w in e.words) {
                if (w.conf < OcrTuning.FOREIGN_MIN_CONF) continue
                if (ScriptUtil.share(w.text, fscripts) < OcrTuning.FOREIGN_MIN_SHARE) continue
                cands += Cand(e, w)
            }
        }
        // подтверждение вторым, независимым движком (тот же участок, те же иероглифы)
        for (c in cands) {
            c.support = cands.count { o ->
                o.e !== c.e && overlapX(o.w, c.w) >= 0.5f && glyphOverlap(o.w.text, c.w.text) >= 0.5f
            }
        }
        // вето Tesseract: он уверенно читает здесь кириллицу или латиницу
        val accepted = cands.filter { c ->
            val tessConf = tessWords
                .filter { overlapX(it, c.w) >= 0.5f && ScriptUtil.isCyrLat(it.text) }
                .maxOfOrNull { it.conf } ?: 0f
            when {
                tessConf >= OcrTuning.TESS_VETO_STRONG -> false
                tessConf >= OcrTuning.TESS_VETO_CONF -> c.support >= 1
                else -> true
            }
        }.sortedBy { it.w.left }
        if (accepted.isEmpty()) return emptyList()

        // группируем соседние слова в «пробеги»
        val runs = ArrayList<MutableList<Cand>>()
        for (c in accepted) {
            val last = runs.lastOrNull()
            val gapLimit = (c.w.height * 1.2f).toInt()
            if (last != null && c.w.left - last.maxOf { it.w.right } <= gapLimit) last += c else runs += mutableListOf(c)
        }

        val zones = ArrayList<Zone>()
        for (run in runs) {
            // выбираем один движок на пробег: максимум суммы conf × число букв, ×3 если есть уникальные буквы
            val byEngine = run.groupBy { it.e }
            val best = byEngine.maxByOrNull { (e, cs) ->
                val letters = cs.sumOf { ScriptUtil.letterCount(it.w.text) }
                val score = cs.sumOf { (it.w.conf * ScriptUtil.letterCount(it.w.text)).toDouble() }
                val uniq = ScriptUtil.share(cs.joinToString("") { it.w.text }, ScriptUtil.UNIQUE) >= 0.2f
                (if (uniq && letters > 0) score * 3 else score)
            }!!
            val engine = best.key
            val left = best.value.minOf { it.w.left }
            val right = best.value.maxOf { it.w.right }
            val inside = engine.words.filter { it.cx >= left && it.cx <= right }
            zones += Zone(engine, inside, left, inside.minOf { it.top }, right, inside.maxOf { it.bottom })
        }
        return zones
    }
}
