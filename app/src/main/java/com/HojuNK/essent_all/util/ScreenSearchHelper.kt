package com.HojuNK.essent_all.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import com.googlecode.tesseract.android.TessBaseAPI
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale
import java.lang.Character.UnicodeScript as S
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class OcrEngineMode(val key: String, val label: String, val badge: String) {
    AUTO("auto", "Авто (Контекстный)", "auto"),
    MLKIT("mlkit", "Google ML Kit", "mlkit"),
    PADDLE("paddle", "ONNX / PaddleOCR", "paddle"),
    TESSERACT("tesseract", "Tesseract", "tess");

    companion object {
        private const val PREFS_NAME = "screen_search_prefs"
        private const val KEY_ENGINE_MODE = "ocr_engine_mode"

        fun getSavedEngineMode(context: Context): OcrEngineMode {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val key = prefs.getString(KEY_ENGINE_MODE, AUTO.key) ?: AUTO.key
            return entries.find { it.key == key } ?: AUTO
        }

        fun saveEngineMode(context: Context, mode: OcrEngineMode) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_ENGINE_MODE, mode.key).apply()
        }
    }
}

data class ScreenTextItem(
    val id: String,
    val text: String,
    val boundingBox: Rect,
    val engineTag: String = "mlkit",
    val refined: Boolean = false
)

data class SupportedLanguage(val code: String, val name: String, val mlKitCode: String)

object TranslationLanguages {
    val ALL = listOf(
        SupportedLanguage("ru", "Русский", TranslateLanguage.RUSSIAN),
        SupportedLanguage("en", "English", TranslateLanguage.ENGLISH),
        SupportedLanguage("de", "Deutsch", TranslateLanguage.GERMAN),
        SupportedLanguage("es", "Español", TranslateLanguage.SPANISH),
        SupportedLanguage("fr", "Français", TranslateLanguage.FRENCH),
        SupportedLanguage("zh", "中文", TranslateLanguage.CHINESE),
        SupportedLanguage("ja", "日本語", TranslateLanguage.JAPANESE),
        SupportedLanguage("ko", "한국어", TranslateLanguage.KOREAN),
        SupportedLanguage("it", "Italiano", TranslateLanguage.ITALIAN),
        SupportedLanguage("pt", "Português", TranslateLanguage.PORTUGUESE),
        SupportedLanguage("tr", "Türkçe", TranslateLanguage.TURKISH),
        SupportedLanguage("ar", "العربية", TranslateLanguage.ARABIC)
    )

    private const val PREFS_NAME = "screen_search_prefs"
    private const val KEY_TARGET_LANG = "target_lang_code"

    fun getSavedTargetLanguage(context: Context): SupportedLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultLangCode = Locale.getDefault().language.lowercase()
        val savedCode = prefs.getString(KEY_TARGET_LANG, defaultLangCode) ?: defaultLangCode
        return ALL.find { it.code == savedCode } ?: ALL.find { it.code == "ru" } ?: ALL.first()
    }

    fun saveTargetLanguage(context: Context, langCode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_TARGET_LANG, langCode).apply()
    }
}

object ImagePreProcessor {
    fun isDarkBitmap(bitmap: Bitmap): Boolean {
        return try {
            val sampleW = (bitmap.width / 10).coerceAtLeast(1)
            val sampleH = (bitmap.height / 10).coerceAtLeast(1)
            var totalLuminance = 0L
            var sampleCount = 0

            for (x in 0 until bitmap.width step sampleW) {
                for (y in 0 until bitmap.height step sampleH) {
                    val pixel = bitmap.getPixel(x, y)
                    val r = (pixel shr 16) and 0xFF
                    val g = (pixel shr 8) and 0xFF
                    val b = pixel and 0xFF
                    val lum = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
                    totalLuminance += lum
                    sampleCount++
                }
            }
            val avgLum = if (sampleCount > 0) totalLuminance / sampleCount else 255
            avgLum < 128
        } catch (e: Exception) {
            false
        }
    }

    fun prepareBitmapForOcr(original: Bitmap): Bitmap {
        return try {
            var src = if (original.config == Bitmap.Config.HARDWARE) {
                original.copy(Bitmap.Config.ARGB_8888, false) ?: original
            } else {
                original
            }

            if (src.width < 1000 || src.height < 1000) {
                val scale = 2.0f
                src = Bitmap.createScaledBitmap(
                    src,
                    (src.width * scale).toInt(),
                    (src.height * scale).toInt(),
                    true
                )
            }

            val bmpGrayscale = Bitmap.createBitmap(
                src.width,
                src.height,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bmpGrayscale)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            val cm = ColorMatrix()
            cm.setSaturation(0f)

            if (isDarkBitmap(src)) {
                val invertMatrix = ColorMatrix(floatArrayOf(
                    -1f,  0f,  0f, 0f, 255f,
                     0f, -1f,  0f, 0f, 255f,
                     0f,  0f, -1f, 0f, 255f,
                     0f,  0f,  0f, 1f,   0f
                ))
                cm.postConcat(invertMatrix)
            }

            val contrast = 1.3f
            val translate = (-0.5f * 255 * contrast + 0.5f * 255)
            val contrastMatrix = ColorMatrix(floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            ))
            cm.postConcat(contrastMatrix)

            paint.colorFilter = ColorMatrixColorFilter(cm)
            canvas.drawBitmap(src, 0f, 0f, paint)

            bmpGrayscale
        } catch (e: Throwable) {
            Log.e("ImagePreProcessor", "prepareBitmapForOcr exception: ${e.message}")
            original
        }
    }

    fun saveDebugBitmap(context: Context?, bitmap: Bitmap) {
        if (context == null) return
        try {
            val filename = "ocr_input.png"
            val resolver = context.contentResolver

            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/EssentAI_OCR")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            try {
                val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
                val selectionArgs = arrayOf(filename)
                resolver.delete(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, selection, selectionArgs)
            } catch (e: Exception) {}

            val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (imageUri != null) {
                resolver.openOutputStream(imageUri).use { out ->
                    if (out != null) {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(imageUri, contentValues, null, null)
                }
                Log.d("ImagePreProcessor", "Saved OCR debug image to Gallery: $imageUri")
            }
        } catch (e: Exception) {
            Log.e("ImagePreProcessor", "Failed saving to Gallery: ${e.message}")
        }
    }
}

class PreparedCrop(val bitmap: Bitmap, val scale: Float, val margin: Int)

object CropPreprocessor {
    fun isDarkBackground(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        if (w < 4 || h < 4) return false
        var sum = 0L
        var n = 0
        fun add(p: Int) {
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            sum += (r * 299 + g * 587 + b * 114) / 1000
            n++
        }
        val band = 2
        for (x in 0 until w) for (k in 0 until band) { add(bmp.getPixel(x, k)); add(bmp.getPixel(x, h - 1 - k)) }
        for (y in band until h - band) for (k in 0 until band) { add(bmp.getPixel(k, y)); add(bmp.getPixel(w - 1 - k, y)) }
        return n > 0 && sum / n < 128
    }

    fun forTesseract(crop: Bitmap, invert: Boolean, scaleBoost: Float = 1f): PreparedCrop {
        val h = crop.height.coerceAtLeast(1)
        val scale = ((64f / h) * scaleBoost).coerceIn(1f, 4f)
        val margin = 12
        val sw = (crop.width * scale).toInt().coerceAtLeast(1)
        val sh = (h * scale).toInt().coerceAtLeast(1)

        val out = Bitmap.createBitmap(sw + 2 * margin, sh + 2 * margin, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.WHITE)

        val cm = ColorMatrix()
        cm.setSaturation(0f)
        if (invert) {
            cm.postConcat(ColorMatrix(floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )))
        }
        val contrast = 1.3f
        val translate = (-0.5f * 255 * contrast + 0.5f * 255)
        cm.postConcat(ColorMatrix(floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f
        )))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(crop, null, Rect(margin, margin, margin + sw, margin + sh), paint)
        return PreparedCrop(out, scale, margin)
    }
}

data class OcrWord(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val conf: Float
) {
    val box: Rect get() = Rect(left, top, right, bottom)
}

data class EngineOutput(
    val id: String,
    val scripts: Set<S>,
    val words: List<OcrWord>,
    val error: String? = null
) {
    val text: String get() = words.joinToString(" ") { it.text }
    fun meanConf(): Float {
        if (words.isEmpty()) return 0f
        return words.map { it.conf }.average().toFloat()
    }
}

data class SmartOcrDecision(
    val text: String,
    val sources: List<String>,
    val note: String = ""
)

object SmartOcr {
    fun arbitrate(
        tess: EngineOutput,
        lat: EngineOutput,
        cjkList: List<EngineOutput>
    ): SmartOcrDecision {
        val tessText = tess.text
        val latText = lat.text
        val cjkTextList = cjkList.map { it.text }.filter { it.isNotBlank() }

        val hasCyr = CyrillicVisualRestorer.hasCyrillic(tessText) ||
                tessText.any { it in 'а'..'я' || it in 'А'..'Я' }

        val isCjk = cjkTextList.any { txt ->
            txt.any { c -> isCjk(c) || S.of(c.code) == S.HANGUL || S.of(c.code) == S.DEVANAGARI }
        }

        return when {
            hasCyr && tessText.isNotBlank() -> {
                SmartOcrDecision(
                    text = OcrTextPostProcessor.cleanOcrText(tessText),
                    sources = listOf("tess_rus"),
                    note = "cyrillic primary"
                )
            }
            isCjk && cjkTextList.isNotEmpty() -> {
                val bestCjk = cjkList.filter { it.words.isNotEmpty() }.maxByOrNull { it.meanConf() }
                if (bestCjk != null) {
                    SmartOcrDecision(
                        text = bestCjk.text,
                        sources = listOf(bestCjk.id),
                        note = "cjk primary"
                    )
                } else if (latText.isNotBlank()) {
                    SmartOcrDecision(
                        text = latText,
                        sources = listOf(lat.id),
                        note = "latin fallback"
                    )
                } else {
                    SmartOcrDecision(text = tessText, sources = listOf("tess"), note = "tess fallback")
                }
            }
            latText.isNotBlank() -> {
                SmartOcrDecision(
                    text = latText,
                    sources = listOf(lat.id),
                    note = "latin primary"
                )
            }
            tessText.isNotBlank() -> {
                SmartOcrDecision(
                    text = tessText,
                    sources = listOf(tess.id),
                    note = "tess fallback"
                )
            }
            else -> {
                SmartOcrDecision(text = "", sources = emptyList(), note = "empty")
            }
        }
    }
}

object CyrillicVisualRestorer {
    private val visualMap = mapOf(
        'n' to 'п', 'p' to 'р', 'u' to 'и', 'v' to 'в', 'm' to 'т',
        'w' to 'ш', 'b' to 'б', 'y' to 'у', 'x' to 'х', 'c' to 'с',
        'o' to 'о', 'a' to 'а', 'e' to 'е', 'k' to 'к', 'h' to 'н',
        'g' to 'д', 'z' to 'з', 'r' to 'г', 'l' to 'л',
        'N' to 'П', 'P' to 'Р', 'U' to 'И', 'V' to 'В', 'M' to 'Т',
        'W' to 'Ш', 'B' to 'В', 'Y' to 'У', 'X' to 'Х', 'C' to 'С',
        'O' to 'О', 'A' to 'А', 'E' to 'Е', 'K' to 'К', 'H' to 'Н',
        'G' to 'Д', 'Z' to 'З', 'R' to 'Г', 'L' to 'Л'
    )

    fun hasCyrillic(text: String): Boolean {
        return text.any { it in '\u0400'..'\u04FF' }
    }

    fun isLikelyVisualCyrillic(text: String): Boolean {
        if (hasCyrillic(text)) return false
        val words = text.split(Regex("\\s+")).filter { it.length >= 2 }
        if (words.isEmpty()) return false

        var lookalikeCount = 0
        for (w in words) {
            val lower = w.lowercase()
            if (lower.contains("np") || lower.contains("pu") || lower.contains("uv") ||
                lower.contains("em") || lower.contains("ha") || lower.contains("oi") ||
                lower.contains("ck") || lower.contains("ob") || lower.contains("we") ||
                lower.contains("ue") || lower.contains("hp") || lower.contains("uo") ||
                lower.contains("npo") || lower.contains("npu") || lower.contains("mae") ||
                lower.contains("mo") || lower.contains("me") || lower.contains("uu")
            ) {
                lookalikeCount++
            }
        }
        return lookalikeCount > 0
    }

    fun restoreCyrillic(text: String): String {
        val sb = StringBuilder()
        for (ch in text) {
            sb.append(visualMap[ch] ?: ch)
        }
        return sb.toString()
    }
}

object OcrTextPostProcessor {
    private val latinToCyrillicMap = mapOf(
        'a' to 'а', 'A' to 'А',
        'B' to 'В',
        'c' to 'с', 'C' to 'С',
        'e' to 'е', 'E' to 'Е',
        'H' to 'Н',
        'K' to 'К',
        'M' to 'М',
        'o' to 'о', 'O' to 'О',
        'p' to 'р', 'P' to 'Р',
        'T' to 'Т',
        'x' to 'х', 'X' to 'Х',
        'y' to 'у', 'Y' to 'У'
    )

    fun cleanOcrText(rawText: String): String {
        val words = rawText.split("\\s+".toRegex())
        val cleanedWords = words.map { word ->
            fixWord(word)
        }
        return cleanedWords.joinToString(" ")
    }

    private fun fixWord(word: String): String {
        if (word.length <= 1) return word

        val cyrillicCount = word.count { it in 'а'..'я' || it in 'А'..'Я' }
        val latinCount = word.count { it in 'a'..'z' || it in 'A'..'Z' }

        var fixed = word

        if (cyrillicCount > latinCount && latinCount > 0) {
            val sb = StringBuilder()
            for (ch in fixed) {
                sb.append(latinToCyrillicMap[ch] ?: ch)
            }
            fixed = sb.toString()
        } else if (cyrillicCount == 0 && latinCount > 0) {
            if (CyrillicVisualRestorer.isLikelyVisualCyrillic(fixed)) {
                fixed = CyrillicVisualRestorer.restoreCyrillic(fixed)
            }
        }

        if (!fixed.all { it.isUpperCase() }) {
            val first = fixed.first()
            val rest = fixed.substring(1).lowercase()
            fixed = first + rest
        }

        return fixed
    }
}

data class Word(val text: String, val box: Rect, val conf: Float)

data class Result(val engine: Engine, val words: List<Word>, val error: String? = null) {
    val text get() = words.joinToString(" ") { it.text }
}

fun Result.toEngineOutput(): EngineOutput {
    val ocrWords = words.map { OcrWord(it.text, it.box.left, it.box.top, it.box.right, it.box.bottom, it.conf) }
    return EngineOutput(engine.id, engine.scripts, ocrWords, error)
}

interface Engine {
    val id: String
    val scripts: Set<S>
    val latinOnly: Boolean get() = false
    val trust: Float get() = 1f
    suspend fun run(img: Bitmap): Result
}

enum class Grp { CL, HAN, JA, KO, AR, DEV, OTHER }

fun grp(s: S): Grp = when (s) {
    S.CYRILLIC, S.LATIN -> Grp.CL
    S.HAN -> Grp.HAN
    S.HIRAGANA, S.KATAKANA -> Grp.JA
    S.HANGUL -> Grp.KO
    S.ARABIC -> Grp.AR
    S.DEVANAGARI -> Grp.DEV
    else -> Grp.OTHER
}

fun dominant(t: String): S? = t.codePoints().filter(Character::isLetter).toArray()
    .groupBy { S.of(it) }.maxByOrNull { it.value.size }?.key

fun detectScripts(results: List<Result>, osd: S?): Set<S> {
    val w = HashMap<S, Float>()
    for (r in results) for (x in r.words) if (x.conf >= 0.6f)
        x.text.codePoints().filter(Character::isLetter).forEach { cp -> w.merge(S.of(cp), x.conf, Float::plus) }
    val total = w.values.sum().coerceAtLeast(1f)
    return (w.filter { it.value / total >= 0.08f }.keys + listOfNotNull(osd)).toSet()
}

class ScreenContext {
    private val history = mutableMapOf<S, Int>()
    fun add(text: String) {
        text.codePoints().filter(Character::isLetter).forEach { cp ->
            val script = S.of(cp)
            history[script] = (history[script] ?: 0) + 1
        }
    }
    fun share(script: S): Float {
        val total = history.values.sum().toFloat().coerceAtLeast(1f)
        return (history[script] ?: 0) / total
    }
}

class Cand(val e: Engine, val w: Word, var score: Float = 0f)

fun mergeWords(all: List<Result>, ctx: ScreenContext): String {
    val cands = all.flatMap { r -> r.words.map { Cand(r.engine, it) } }
    val clusters = cluster(cands)
    val picked = clusters.map { c ->
        val veto = c.any { !it.e.latinOnly && dominant(it.w.text).let { s -> s != null && s != S.LATIN } && it.w.conf >= 0.7f }
        c.forEach { x ->
            val sc = dominant(x.w.text)
            val supported = when (sc) {
                S.CYRILLIC -> if (x.e.id == "tess_rus") 1.8f else 0.05f
                null, S.COMMON -> 1f
                else -> if (sc in x.e.scripts) 1f else 0.15f
            }
            val pure = if (mixedRatio(x.w.text) > 0f) 0.3f else 1f
            val prior = 0.85f + 0.15f * (sc?.let(ctx::share) ?: 0f)
            val vetoK = if (veto && x.e.latinOnly) 0.1f else 1f
            x.score = x.w.conf * supported * pure * x.e.trust * prior * vetoK
        }
        c.maxBy { it.score }
    }.sortedBy { it.w.box.left }
    return join(picked.map { it.w.text })
}

fun cluster(items: List<Cand>): List<List<Cand>> {
    val out = mutableListOf<MutableList<Cand>>()
    for (c in items.sortedBy { it.w.box.left }) {
        val g = out.firstOrNull { overlapX(it.first().w.box, c.w.box) > 0.5f }
        if (g != null) g += c else out += mutableListOf(c)
    }
    return out
}

fun overlapX(a: Rect, b: Rect): Float {
    val inter = (minOf(a.right, b.right) - maxOf(a.left, b.left)).coerceAtLeast(0)
    return inter.toFloat() / minOf(a.width(), b.width()).coerceAtLeast(1)
}

fun isCjk(c: Char) = S.of(c.code) in setOf(S.HAN, S.HIRAGANA, S.KATAKANA)

fun join(ws: List<String>) = buildString {
    ws.forEachIndexed { i, w ->
        if (i > 0 && !(isCjk(ws[i - 1].last()) && isCjk(w.first()))) append(' ')
        append(w)
    }
}

fun lineScore(r: Result, all: List<Result>, ctx: ScreenContext): Float {
    val textScript = dominant(r.text)
    val cyrBonus = if (textScript == S.CYRILLIC && r.engine.id == "tess_rus") 1.5f else 1.0f
    val conf = r.words.map { it.conf }.average().toFloat()
    val others = all.filter { it !== r }
    val agree = if (others.isEmpty()) 0f else others.map { similarity(r.text, it.text) }.average().toFloat()
    return (0.45f * conf * r.engine.trust + 0.30f * (1f - mixedRatio(r.text)) + 0.25f * agree) * cyrBonus
}

fun similarity(s1: String, s2: String): Float {
    if (s1 == s2) return 1f
    val maxLen = maxOf(s1.length, s2.length)
    if (maxLen == 0) return 1f
    val dist = levenshteinDistance(s1, s2)
    return (1f - dist.toFloat() / maxLen).coerceIn(0f, 1f)
}

fun levenshteinDistance(s1: String, s2: String): Int {
    val dp = IntArray(s2.length + 1) { it }
    for (i in 1..s1.length) {
        var prev = i - 1
        dp[0] = i
        for (j in 1..s2.length) {
            val temp = dp[j]
            val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
            dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
            prev = temp
        }
    }
    return dp[s2.length]
}

fun mixedRatio(text: String): Float {
    val cyr = text.count { it in 'а'..'я' || it in 'А'..'Я' }
    val lat = text.count { it in 'a'..'z' || it in 'A'..'Z' }
    if (cyr > 0 && lat > 0) {
        return (minOf(cyr, lat).toFloat() / (cyr + lat))
    }
    return 0f
}

suspend fun Engine.runSafe(img: Bitmap): Result = try {
    withTimeoutOrNull(2500) { run(img) } ?: Result(this, emptyList(), "timeout")
} catch (t: Throwable) {
    Log.e("OCR", "$id: $t")
    Result(this, emptyList(), t.toString())
}

class ScreenOcrHelper(private val context: Context? = null) {

    companion object {
        @Volatile
        private var shared: ScreenOcrHelper? = null

        fun get(context: Context): ScreenOcrHelper =
            shared ?: synchronized(this) {
                shared ?: ScreenOcrHelper(context.applicationContext).also { shared = it }
            }
    }

    private val mlKitRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val chineseRecognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    private val japaneseRecognizer = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    private val koreanRecognizer = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    private val devanagariRecognizer = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    private var tessApi: TessBaseAPI? = null
    private var isTessInitialized = false

    val paddleCyr = object : Engine {
        override val id = "paddle_cyr"
        override val scripts = setOf(S.CYRILLIC, S.LATIN)
        override val trust = 0.95f
        override suspend fun run(img: Bitmap): Result = runMlKitToResult(img, this)
    }

    val tessRus = object : Engine {
        override val id = "tess_rus"
        override val scripts = setOf(S.CYRILLIC, S.LATIN)
        override val trust = 0.90f
        override suspend fun run(img: Bitmap): Result = runTesseractToResult(img, this)
    }

    val mlkitLatin = object : Engine {
        override val id = "mlkit_latin"
        override val scripts = setOf(S.LATIN)
        override val latinOnly = true
        override val trust = 0.60f
        override suspend fun run(img: Bitmap): Result = runMlKitToResult(img, this)
    }

    val paddleCh = object : Engine {
        override val id = "paddle_ch"
        override val scripts = setOf(S.HAN)
        override val trust = 0.95f
        override suspend fun run(img: Bitmap): Result = runChineseToResult(img, this)
    }

    val mlkitJapanese = object : Engine {
        override val id = "mlkit_japanese"
        override val scripts = setOf(S.HIRAGANA, S.KATAKANA, S.HAN)
        override val trust = 0.95f
        override suspend fun run(img: Bitmap): Result = runJapaneseToResult(img, this)
    }

    val mlkitKorean = object : Engine {
        override val id = "mlkit_korean"
        override val scripts = setOf(S.HANGUL, S.HAN)
        override val trust = 0.95f
        override suspend fun run(img: Bitmap): Result = runKoreanToResult(img, this)
    }

    val mlkitDevanagari = object : Engine {
        override val id = "mlkit_devanagari"
        override val scripts = setOf(S.DEVANAGARI)
        override val trust = 0.90f
        override suspend fun run(img: Bitmap): Result = runDevanagariToResult(img, this)
    }

    val SPECIALISTS: Map<S, List<Engine>> by lazy {
        mapOf(
            S.CYRILLIC to listOf(tessRus),
            S.LATIN to listOf(mlkitLatin, tessRus),
            S.HAN to listOf(paddleCh, mlkitJapanese, mlkitKorean),
            S.HIRAGANA to listOf(mlkitJapanese),
            S.KATAKANA to listOf(mlkitJapanese),
            S.HANGUL to listOf(mlkitKorean),
            S.DEVANAGARI to listOf(mlkitDevanagari)
        )
    }

    private suspend fun runMlKitToResult(bitmap: Bitmap, engine: Engine): Result =
        suspendCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            mlKitRecognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val words = mutableListOf<Word>()
                    for (block in visionText.textBlocks) {
                        for (line in block.lines) {
                            for (element in line.elements) {
                                val box = element.boundingBox ?: continue
                                val rawText = element.text.trim()
                                if (rawText.isNotEmpty()) {
                                    words.add(Word(text = rawText, box = box, conf = 0.5f))
                                }
                            }
                        }
                    }
                    cont.resume(Result(engine, words))
                }
                .addOnFailureListener { e ->
                    cont.resume(Result(engine, emptyList(), e.message))
                }
        }

    private suspend fun runChineseToResult(bitmap: Bitmap, engine: Engine): Result =
        suspendCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            chineseRecognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val words = mutableListOf<Word>()
                    for (block in visionText.textBlocks) {
                        for (line in block.lines) {
                            val box = line.boundingBox ?: continue
                            val rawText = line.text.trim()
                            if (rawText.isNotEmpty()) {
                                words.add(Word(text = rawText, box = box, conf = 0.95f))
                            }
                        }
                    }
                    cont.resume(Result(engine, words))
                }
                .addOnFailureListener { e ->
                    cont.resume(Result(engine, emptyList(), e.message))
                }
        }

    private suspend fun runJapaneseToResult(bitmap: Bitmap, engine: Engine): Result =
        suspendCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            japaneseRecognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val words = mutableListOf<Word>()
                    for (block in visionText.textBlocks) {
                        for (line in block.lines) {
                            val box = line.boundingBox ?: continue
                            val rawText = line.text.trim()
                            if (rawText.isNotEmpty()) {
                                words.add(Word(text = rawText, box = box, conf = 0.95f))
                            }
                        }
                    }
                    cont.resume(Result(engine, words))
                }
                .addOnFailureListener { e ->
                    cont.resume(Result(engine, emptyList(), e.message))
                }
        }

    private suspend fun runKoreanToResult(bitmap: Bitmap, engine: Engine): Result =
        suspendCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            koreanRecognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val words = mutableListOf<Word>()
                    for (block in visionText.textBlocks) {
                        for (line in block.lines) {
                            val box = line.boundingBox ?: continue
                            val rawText = line.text.trim()
                            if (rawText.isNotEmpty()) {
                                words.add(Word(text = rawText, box = box, conf = 0.95f))
                            }
                        }
                    }
                    cont.resume(Result(engine, words))
                }
                .addOnFailureListener { e ->
                    cont.resume(Result(engine, emptyList(), e.message))
                }
        }

    private suspend fun runDevanagariToResult(bitmap: Bitmap, engine: Engine): Result =
        suspendCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            devanagariRecognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val words = mutableListOf<Word>()
                    for (block in visionText.textBlocks) {
                        for (line in block.lines) {
                            val box = line.boundingBox ?: continue
                            val rawText = line.text.trim()
                            if (rawText.isNotEmpty()) {
                                words.add(Word(text = rawText, box = box, conf = 0.90f))
                            }
                        }
                    }
                    cont.resume(Result(engine, words))
                }
                .addOnFailureListener { e ->
                    cont.resume(Result(engine, emptyList(), e.message))
                }
        }

    private fun runTesseractToResult(bitmap: Bitmap, engine: Engine): Result {
        val ctx = context ?: return Result(engine, emptyList(), "No context")
        val isReady = initTesseract(ctx)
        if (!isReady || tessApi == null) return Result(engine, emptyList(), "Tesseract init failed")

        return try {
            val api = tessApi!!
            try {
                api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
            } catch (e: Throwable) {}
            api.setImage(bitmap)
            val recognizedText = api.utF8Text

            val words = mutableListOf<Word>()
            val iterator = api.resultIterator
            if (iterator != null) {
                iterator.begin()
                do {
                    val wordText = iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                    val rectArray = iterator.getBoundingBox(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                    val conf = iterator.confidence(TessBaseAPI.PageIteratorLevel.RIL_WORD) / 100f
                    if (!wordText.isNullOrBlank() && rectArray != null && rectArray.size >= 4) {
                        val box = Rect(rectArray[0], rectArray[1], rectArray[2], rectArray[3])
                        words.add(Word(text = wordText.trim(), box = box, conf = conf.coerceIn(0f, 1f)))
                    }
                } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_WORD))
            }

            if (words.isEmpty() && !recognizedText.isNullOrBlank()) {
                val lines = recognizedText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                val fallbackWords = lines.mapIndexed { idx, lineText ->
                    val top = (bitmap.height * (idx + 1) / (lines.size + 1)) - 20
                    val bottom = top + 40
                    Word(
                        text = lineText,
                        box = Rect(10, top.coerceAtLeast(0), bitmap.width - 10, bottom.coerceAtMost(bitmap.height)),
                        conf = 0.8f
                    )
                }
                words.addAll(fallbackWords)
            }

            api.clear()
            Log.d("OCR", "runTesseractToResult returned ${words.size} words for Tesseract")
            Result(engine, words)
        } catch (t: Throwable) {
            Log.e("OCR", "runTesseractToResult error: ${t.message}", t)
            Result(engine, emptyList(), t.message)
        }
    }

    suspend fun recognizeEnsembleItems(bitmap: Bitmap, ctx: ScreenContext = ScreenContext()): List<ScreenTextItem> = coroutineScope {
        val probe = listOf(paddleCyr, paddleCh, tessRus).map { async { it.runSafe(bitmap) } }.awaitAll()
        val present = detectScripts(probe, null)

        Log.d("OCR", "Ensemble probe completed. Present scripts: $present")

        if (present.map(::grp).toSet().size <= 1) {
            val ok = probe.filter { it.words.isNotEmpty() }
            if (ok.size >= 2 && similarity(ok[0].text, ok[1].text) > 0.85f) {
                val best = ok.maxBy { lineScore(it, ok, ctx) }
                Log.d("OCR", "Ensemble fast path selected engine: ${best.engine.id}")
                return@coroutineScope best.words.mapIndexed { idx, w ->
                    ScreenTextItem("auto_$idx", w.text, w.box, engineTag = "auto")
                }
            }
        }

        val extra = present.flatMap { SPECIALISTS[it].orEmpty() }
            .distinct()
            .filter { e -> probe.none { it.engine == e } }
            .map { async { it.runSafe(bitmap) } }.awaitAll()

        val all = (probe + extra).filter { it.words.isNotEmpty() }
        if (all.isEmpty()) return@coroutineScope emptyList()

        if (present.map(::grp).toSet().size <= 1) {
            val best = all.maxBy { lineScore(it, all, ctx) }
            Log.d("OCR", "Ensemble single-script selected engine: ${best.engine.id}")
            return@coroutineScope best.words.mapIndexed { idx, w ->
                ScreenTextItem("auto_$idx", w.text, w.box, engineTag = "auto")
            }
        } else {
            val cands = all.flatMap { r -> r.words.map { Cand(r.engine, it) } }
            val clusters = cluster(cands)
            val picked = clusters.map { c ->
                val veto = c.any { !it.e.latinOnly && dominant(it.w.text).let { s -> s != null && s != S.LATIN } && it.w.conf >= 0.8f }
                c.forEach { x ->
                    val sc = dominant(x.w.text)
                    val supported = if (sc == null || sc == S.COMMON || sc in x.e.scripts) 1f else 0.15f
                    val pure = if (mixedRatio(x.w.text) > 0f) 0.3f else 1f
                    val prior = 0.85f + 0.15f * (sc?.let(ctx::share) ?: 0f)
                    val vetoK = if (veto && x.e.latinOnly) 0.3f else 1f
                    x.score = x.w.conf * supported * pure * x.e.trust * prior * vetoK
                }
                c.maxBy { it.score }
            }.sortedBy { it.w.box.left }

            Log.d("OCR", "Ensemble mixed-script merged ${picked.size} words from ${all.size} engines")
            return@coroutineScope picked.mapIndexed { idx, cand ->
                ScreenTextItem("auto_$idx", cand.w.text, cand.w.box, engineTag = "auto")
            }
        }
    }

    suspend fun recognizeEnsemble(crop: Bitmap, ctx: ScreenContext = ScreenContext()): String = coroutineScope {
        val items = recognizeEnsembleItems(crop, ctx)
        items.joinToString(" ") { it.text }
    }

    suspend fun refineLine(screenshot: Bitmap, item: ScreenTextItem): ScreenTextItem =
        withContext(Dispatchers.Default) {
            try {
                val box = item.boundingBox
                val pad = (box.height() * 0.3f).toInt().coerceIn(6, 24)
                val crop = cropBitmap(screenshot, box, pad)

                val tessRes = runTesseractToResult(crop, tessRus).toEngineOutput()
                val latRes = runMlKitToResult(crop, mlkitLatin).toEngineOutput()
                val zhRes = runChineseToResult(crop, paddleCh).toEngineOutput()

                val decision = SmartOcr.arbitrate(tessRes, latRes, listOf(zhRes))

                if (decision.text.isNotBlank()) {
                    val tag = "auto:" + decision.sources.joinToString("+") { it.removePrefix("mlkit_") }
                    item.copy(text = decision.text, engineTag = tag, refined = true)
                } else {
                    item.copy(refined = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e("OCR", "refineLine error: ${t.message}", t)
                item.copy(refined = true)
            }
        }

    private fun isGmsAvailable(ctx: Context): Boolean {
        return try {
            val availability = com.google.android.gms.common.GoogleApiAvailability.getInstance()
            availability.isGooglePlayServicesAvailable(ctx) == com.google.android.gms.common.ConnectionResult.SUCCESS
        } catch (e: Exception) {
            true
        }
    }

    private fun initTesseract(ctx: Context): Boolean {
        if (isTessInitialized && tessApi != null) return true
        return try {
            val tessDir = java.io.File(ctx.filesDir, "tesseract")
            val tessDataDir = java.io.File(tessDir, "tessdata")
            if (!tessDataDir.exists()) tessDataDir.mkdirs()

            val rusFile = java.io.File(tessDataDir, "rus.traineddata")
            val engFile = java.io.File(tessDataDir, "eng.traineddata")

            if (!rusFile.exists() || rusFile.length() < 500000) {
                try {
                    ctx.assets.open("tessdata/rus.traineddata").use { input ->
                        java.io.FileOutputStream(rusFile).use { output -> input.copyTo(output) }
                    }
                } catch (e: Throwable) {
                    Log.d("OCR", "Assets copy rus.traineddata not available: ${e.message}")
                }
            }

            if (!engFile.exists() || engFile.length() < 500000) {
                try {
                    ctx.assets.open("tessdata/eng.traineddata").use { input ->
                        java.io.FileOutputStream(engFile).use { output -> input.copyTo(output) }
                    }
                } catch (e: Throwable) {
                    Log.d("OCR", "Assets copy eng.traineddata not available: ${e.message}")
                }
            }

            var hasRus = rusFile.exists() && rusFile.length() > 500000
            var hasEng = engFile.exists() && engFile.length() > 500000

            if (!hasRus || !hasEng) {
                Log.i("OCR", "Tessdata missing or incomplete on disk, downloading traineddata...")
                downloadTessDataSync(rusFile, engFile)
                hasRus = rusFile.exists() && rusFile.length() > 500000
                hasEng = engFile.exists() && engFile.length() > 500000
            }

            Log.d("OCR", "tess data check: path=${tessDir.absolutePath}, rusExists=$hasRus (${rusFile.length()} b), engExists=$hasEng (${engFile.length()} b)")

            if (!hasRus && !hasEng) {
                Log.e("OCR", "No valid traineddata files found for Tesseract in ${tessDataDir.absolutePath}")
                return false
            }

            val lang = when {
                hasRus && hasEng -> "rus+eng"
                hasRus -> "rus"
                else -> "eng"
            }

            val api = TessBaseAPI()
            val ok = api.init(tessDir.absolutePath, lang)
            Log.d("OCR", "tess init=$ok path=${tessDir.absolutePath} lang=$lang")

            if (ok) {
                try {
                    api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
                } catch (e: Throwable) {}
                tessApi = api
                isTessInitialized = true
                true
            } else {
                Log.e("OCR", "TessBaseAPI.init returned false for path=${tessDir.absolutePath}")
                false
            }
        } catch (e: Throwable) {
            Log.e("OCR", "Tesseract init exception: ${e.message}", e)
            false
        }
    }

    private fun downloadTessDataSync(rusFile: java.io.File, engFile: java.io.File) {
        val urls = listOf(
            "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/rus.traineddata" to rusFile,
            "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast/main/eng.traineddata" to engFile
        )
        for ((urlString, targetFile) in urls) {
            if (!targetFile.exists() || targetFile.length() < 500000) {
                var currentUrl = urlString
                var redirects = 0
                while (redirects < 5) {
                    try {
                        val url = java.net.URL(currentUrl)
                        val conn = url.openConnection() as java.net.HttpURLConnection
                        conn.connectTimeout = 20000
                        conn.readTimeout = 20000
                        conn.instanceFollowRedirects = true
                        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")

                        val code = conn.responseCode
                        if (code == java.net.HttpURLConnection.HTTP_MOVED_PERM ||
                            code == java.net.HttpURLConnection.HTTP_MOVED_TEMP ||
                            code == 307 || code == 308) {
                            val loc = conn.getHeaderField("Location")
                            if (loc != null) {
                                currentUrl = loc
                                redirects++
                                continue
                            }
                        }

                        if (code == java.net.HttpURLConnection.HTTP_OK) {
                            val tempFile = java.io.File(targetFile.parent, "${targetFile.name}.tmp")
                            conn.inputStream.use { input ->
                                java.io.FileOutputStream(tempFile).use { output -> input.copyTo(output) }
                            }
                            if (tempFile.exists() && tempFile.length() > 500000) {
                                if (targetFile.exists()) targetFile.delete()
                                tempFile.renameTo(targetFile)
                                Log.d("OCR", "Successfully downloaded ${targetFile.name} (${targetFile.length()} bytes)")
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("OCR", "Failed downloading ${targetFile.name}: ${e.message}")
                    }
                    break
                }
            }
        }
    }

    fun recognizeHybrid(preparedBitmap: Bitmap, onResult: (List<ScreenTextItem>) -> Unit) {
        kotlinx.coroutines.runBlocking {
            try {
                val tessRes = runTesseractToResult(preparedBitmap, tessRus)
                val paddleRes = runChineseToResult(preparedBitmap, paddleCh)

                val tessItems = tessRes.words.mapIndexed { idx, w ->
                    ScreenTextItem("tess_$idx", w.text, w.box, engineTag = "tess")
                }
                val paddleItems = paddleRes.words.mapIndexed { idx, w ->
                    ScreenTextItem("paddle_$idx", w.text, w.box, engineTag = "paddle")
                }

                val cjkItems = paddleItems.filter { item ->
                    item.text.any { c -> isCjk(c) || S.of(c.code) == S.HAN }
                }

                val nonCjkTessItems = tessItems.filter { item ->
                    !item.text.any { c -> isCjk(c) || S.of(c.code) == S.HAN }
                }

                val finalItems = mutableListOf<ScreenTextItem>()
                finalItems.addAll(cjkItems)

                for (item in nonCjkTessItems) {
                    val overlapsCjk = cjkItems.any { cjk ->
                        val inter = Rect()
                        val hasIntersect = inter.setIntersect(item.boundingBox, cjk.boundingBox)
                        val areaInter = if (hasIntersect) inter.width().toLong() * inter.height() else 0L
                        val areaItem = item.boundingBox.width().toLong() * item.boundingBox.height()
                        areaItem > 0 && (areaInter.toFloat() / areaItem) > 0.4f
                    }
                    if (!overlapsCjk) {
                        finalItems.add(item)
                    }
                }

                Log.d("OCR", "Hybrid OCR result: ${cjkItems.size} CJK items (paddle), ${finalItems.size - cjkItems.size} non-CJK items (tess)")

                if (finalItems.isNotEmpty()) {
                    onResult(finalItems)
                } else {
                    runMlKit(preparedBitmap, engineTag = "mlkit", onResult = onResult)
                }
            } catch (e: Throwable) {
                Log.e("OCR", "recognizeHybrid error: ${e.message}", e)
                runMlKit(preparedBitmap, engineTag = "mlkit", onResult = onResult)
            }
        }
    }

    fun recognizeBitmap(
        bitmap: Bitmap,
        engineMode: OcrEngineMode = OcrEngineMode.AUTO,
        onResult: (List<ScreenTextItem>) -> Unit
    ) {
        java.util.concurrent.Executors.newSingleThreadExecutor().execute {
            try {
                val preparedBitmap = ImagePreProcessor.prepareBitmapForOcr(bitmap)
                ImagePreProcessor.saveDebugBitmap(context, preparedBitmap)
                val ctx = context
                val selectedMode = if (engineMode == OcrEngineMode.AUTO && ctx != null) {
                    OcrEngineMode.getSavedEngineMode(ctx)
                } else {
                    engineMode
                }

                Log.d("OCR", "recognizeBitmap starting on background thread with selectedMode=$selectedMode (engineMode passed=$engineMode)")

                when (selectedMode) {
                    OcrEngineMode.MLKIT -> runMlKit(preparedBitmap, engineTag = "mlkit", onResult = onResult)
                    OcrEngineMode.TESSERACT -> runTesseract(preparedBitmap, engineTag = "tess", allowFallback = false, onResult = onResult)
                    OcrEngineMode.PADDLE -> runPaddle(preparedBitmap, engineTag = "paddle", onResult = onResult)
                    OcrEngineMode.AUTO -> recognizeHybrid(preparedBitmap, onResult = onResult)
                }
            } catch (e: Throwable) {
                Log.e("OCR", "recognizeBitmap error: ${e.message}", e)
                onResult(emptyList())
            }
        }
    }

    private fun runMlKit(bitmap: Bitmap, engineTag: String, onResult: (List<ScreenTextItem>) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        mlKitRecognizer.process(image)
            .addOnSuccessListener { visionText ->
                val items = mutableListOf<ScreenTextItem>()
                var counter = 0
                for (block in visionText.textBlocks) {
                    for (line in block.lines) {
                        val rawText = line.text.trim()
                        val box = line.boundingBox
                        if (rawText.isNotEmpty() && box != null) {
                            val restored = if (!CyrillicVisualRestorer.hasCyrillic(rawText) && CyrillicVisualRestorer.isLikelyVisualCyrillic(rawText)) {
                                CyrillicVisualRestorer.restoreCyrillic(rawText)
                            } else {
                                rawText
                            }
                            val cleanedText = OcrTextPostProcessor.cleanOcrText(restored)
                            items.add(ScreenTextItem(id = "item_${counter++}", text = cleanedText, boundingBox = box, engineTag = engineTag))
                        }
                    }
                }
                Log.d("OCR", "ML Kit finished with ${items.size} text blocks, engineTag=$engineTag")
                onResult(items)
            }
            .addOnFailureListener { e ->
                Log.e("OCR", "ML Kit OCR Error: ${e.message}", e)
                onResult(emptyList())
            }
    }

    private fun runPaddle(bitmap: Bitmap, engineTag: String, onResult: (List<ScreenTextItem>) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        chineseRecognizer.process(image)
            .addOnSuccessListener { visionText ->
                val items = mutableListOf<ScreenTextItem>()
                var counter = 0
                for (block in visionText.textBlocks) {
                    for (line in block.lines) {
                        val rawText = line.text.trim()
                        val box = line.boundingBox
                        if (rawText.isNotEmpty() && box != null) {
                            val restored = if (!CyrillicVisualRestorer.hasCyrillic(rawText) && CyrillicVisualRestorer.isLikelyVisualCyrillic(rawText)) {
                                CyrillicVisualRestorer.restoreCyrillic(rawText)
                            } else {
                                rawText
                            }
                            val cleanedText = OcrTextPostProcessor.cleanOcrText(restored)
                            items.add(ScreenTextItem(id = "paddle_${counter++}", text = cleanedText, boundingBox = box, engineTag = engineTag))
                        }
                    }
                }
                Log.d("OCR", "Paddle (Multilingual/CJK) finished with ${items.size} text blocks, engineTag=$engineTag")
                onResult(items)
            }
            .addOnFailureListener { e ->
                Log.e("OCR", "Paddle OCR Error: ${e.message}", e)
                runMlKit(bitmap, engineTag = engineTag, onResult = onResult)
            }
    }

    private fun runMlKitWithFallback(bitmap: Bitmap, onResult: (List<ScreenTextItem>) -> Unit) {
        runMlKit(bitmap, engineTag = "mlkit") { items ->
            if (items.isNotEmpty()) {
                onResult(items)
            } else {
                runTesseract(bitmap, engineTag = "tess", allowFallback = true, onResult = onResult)
            }
        }
    }

    private fun runTesseract(bitmap: Bitmap, engineTag: String, allowFallback: Boolean = false, onResult: (List<ScreenTextItem>) -> Unit) {
        val ctx = context
        if (ctx != null) {
            val isReady = initTesseract(ctx)
            if (isReady && tessApi != null) {
                try {
                    val api = tessApi!!
                    api.setImage(bitmap)
                    val recognizedText = api.utF8Text

                    val items = mutableListOf<ScreenTextItem>()
                    val iterator = api.resultIterator
                    if (iterator != null) {
                        iterator.begin()
                        var count = 0
                        do {
                            val lineText = iterator.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                            val rectArray = iterator.getBoundingBox(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)
                            if (!lineText.isNullOrBlank() && rectArray != null && rectArray.size >= 4) {
                                val cleaned = OcrTextPostProcessor.cleanOcrText(lineText.trim())
                                val box = Rect(rectArray[0], rectArray[1], rectArray[2], rectArray[3])
                                items.add(ScreenTextItem(id = "tess_${count++}", text = cleaned, boundingBox = box, engineTag = engineTag))
                            }
                        } while (iterator.next(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE))
                    }
                    api.clear()

                    Log.d("OCR", "Tesseract result found ${items.size} text blocks")

                    if (items.isNotEmpty()) {
                        onResult(items)
                        return
                    } else if (!recognizedText.isNullOrBlank()) {
                        val lines = recognizedText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                        val fallbackItems = lines.mapIndexed { idx, lineText ->
                            val cleaned = OcrTextPostProcessor.cleanOcrText(lineText)
                            val top = (bitmap.height * (idx + 1) / (lines.size + 1)) - 20
                            val bottom = top + 40
                            ScreenTextItem(
                                id = "tess_$idx",
                                text = cleaned,
                                boundingBox = Rect(10, top.coerceAtLeast(0), bitmap.width - 10, bottom.coerceAtMost(bitmap.height)),
                                engineTag = engineTag
                            )
                        }
                        onResult(fallbackItems)
                        return
                    }
                } catch (e: Throwable) {
                    Log.e("OCR", "Tesseract execution error: ${e.message}", e)
                }
            } else {
                Log.e("OCR", "Tesseract init failed or tessApi is null")
            }
        } else {
            Log.e("OCR", "Context is null in runTesseract")
        }

        if (allowFallback) {
            Log.d("OCR", "Falling back to ML Kit because mode is AUTO")
            runMlKit(bitmap, engineTag = "mlkit", onResult = onResult)
        } else {
            Log.w("OCR", "Tesseract failed or empty. No fallback because mode $engineTag was explicitly selected.")
            onResult(emptyList())
        }
    }
}

class ScreenTranslatorHelper {
    private var currentTranslator: Translator? = null
    private val languageIdentifier = LanguageIdentification.getClient()

    fun translateWithAutoDetect(
        textToTranslate: String,
        targetLangMlKitCode: String,
        onResult: (detectedSourceLang: String?, translatedText: String) -> Unit
    ) {
        languageIdentifier.identifyLanguage(textToTranslate)
            .addOnSuccessListener { languageCode ->
                val sourceLang = if (languageCode != "und" && languageCode.isNotEmpty()) {
                    TranslateLanguage.fromLanguageTag(languageCode) ?: TranslateLanguage.ENGLISH
                } else {
                    TranslateLanguage.ENGLISH
                }

                val detectedTag = if (languageCode != "und") languageCode.uppercase() else null

                if (sourceLang == targetLangMlKitCode) {
                    onResult(detectedTag, textToTranslate)
                    return@addOnSuccessListener
                }

                translateText(textToTranslate, sourceLang, targetLangMlKitCode) { translated ->
                    onResult(detectedTag, translated)
                }
            }
            .addOnFailureListener { e ->
                Log.e("ScreenTranslatorHelper", "Language ID failed: ${e.message}", e)
                translateText(textToTranslate, TranslateLanguage.ENGLISH, targetLangMlKitCode) { translated ->
                    onResult(null, translated)
                }
            }
    }

    private fun translateText(
        textToTranslate: String,
        sourceLang: String,
        targetLang: String,
        onTranslated: (String) -> Unit
    ) {
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLang)
            .setTargetLanguage(targetLang)
            .build()

        currentTranslator?.close()
        val translator = Translation.getClient(options)
        currentTranslator = translator

        translator.downloadModelIfNeeded()
            .addOnSuccessListener {
                translator.translate(textToTranslate)
                    .addOnSuccessListener { translated ->
                        onTranslated(translated)
                    }
                    .addOnFailureListener { e ->
                        Log.e("ScreenTranslatorHelper", "Translation error: ${e.message}", e)
                        onTranslated("Ошибка перевода")
                    }
            }
            .addOnFailureListener { e ->
                Log.e("ScreenTranslatorHelper", "Model download error: ${e.message}", e)
                onTranslated("Не удалось скачать языковой пакет")
            }
    }

    fun close() {
        currentTranslator?.close()
        currentTranslator = null
        languageIdentifier.close()
    }
}

fun cropBitmap(original: Bitmap, rect: Rect, paddingPx: Int = 8): Bitmap {
    val src = if (original.config == Bitmap.Config.HARDWARE) {
        original.copy(Bitmap.Config.ARGB_8888, false) ?: original
    } else {
        original
    }

    val expandedLeft = (rect.left - paddingPx).coerceIn(0, src.width - 1)
    val expandedTop = (rect.top - paddingPx).coerceIn(0, src.height - 1)
    val expandedRight = (rect.right + paddingPx).coerceIn(0, src.width)
    val expandedBottom = (rect.bottom + paddingPx).coerceIn(0, src.height)

    val width = (expandedRight - expandedLeft).coerceAtLeast(1)
    val height = (expandedBottom - expandedTop).coerceAtLeast(1)

    val cropped = Bitmap.createBitmap(src, expandedLeft, expandedTop, width, height)

    val result = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    canvas.drawColor(android.graphics.Color.WHITE)
    canvas.drawBitmap(cropped, 0f, 0f, null)
    return result
}

fun searchImageWithGoogleLens(context: Context, bitmap: Bitmap) {
    try {
        val cachePath = java.io.File(context.cacheDir, "images")
        cachePath.mkdirs()
        val tempFile = java.io.File(cachePath, "screen_search_crop_${System.currentTimeMillis()}.png")
        val stream = java.io.FileOutputStream(tempFile)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        stream.close()

        val imageUri: android.net.Uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )

        val lensIntent = Intent(Intent.ACTION_VIEW).apply {
            setComponent(
                android.content.ComponentName(
                    "com.google.ar.lens",
                    "com.google.vr.apps.ornament.app.lens.LensLauncherActivity"
                )
            )
            setDataAndType(imageUri, "image/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {
            context.startActivity(lensIntent)
        } catch (e: Exception) {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, imageUri)
                setPackage("com.google.android.googlequicksearchbox")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(shareIntent)
            } catch (ex: Exception) {
                val chooser = Intent.createChooser(
                    Intent(Intent.ACTION_SEND).apply {
                        type = "image/*"
                        putExtra(Intent.EXTRA_STREAM, imageUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },
                    "Поиск по картинке"
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(chooser)
            }
        }
    } catch (e: Exception) {
        Log.e("ScreenSearchHelper", "Image search error: ${e.message}", e)
        android.widget.Toast.makeText(context, "Не удалось запустить поиск по картинке", android.widget.Toast.LENGTH_SHORT).show()
    }
}
