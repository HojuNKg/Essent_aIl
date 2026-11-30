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
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Locale
import java.lang.Character.UnicodeScript as S
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import com.google.mlkit.vision.text.TextRecognizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

enum class OcrEngineMode(val key: String, val label: String, val badge: String) {
    DEFAULT("default", "По умолчанию (текст из интерфейса)", "def"),
    AUTO("auto", "Авто (Контекстный)", "auto"),
    MLKIT("mlkit", "Google ML Kit", "mlkit"),
    PADDLE("paddle", "ML Kit Chinese/CJK (в проекте нет Paddle)", "cjk"),
    TESSERACT("tesseract", "Tesseract", "tess");

    companion object {
        private const val PREFS_NAME = "screen_search_prefs"
        private const val KEY_ENGINE_MODE = "ocr_engine_mode"

        fun getSavedEngineMode(context: Context): OcrEngineMode {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            // Один раз переводим всех на новый режим по умолчанию; дальше выбор пользователя сохраняется
            if (!prefs.getBoolean("mode_default_v2", false)) {
                prefs.edit().putString(KEY_ENGINE_MODE, DEFAULT.key).putBoolean("mode_default_v2", true).apply()
                return DEFAULT
            }
            val key = prefs.getString(KEY_ENGINE_MODE, DEFAULT.key) ?: DEFAULT.key
            return entries.find { it.key == key } ?: DEFAULT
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
    val refined: Boolean = false,
    val nodeIndex: Int = -1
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

/** Кроп, подготовленный для Tesseract: scale и margin нужны, чтобы вернуть рамки слов в координаты кропа. */
class PreparedCrop(val bitmap: Bitmap, val scale: Float, val margin: Int)

object CropPreprocessor {

    /** Тёмный ли фон: среднее по рамке кропа (в кроп уже добавлены поля вокруг текста). */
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

    /** Серый, при тёмном фоне инвертированный, с контрастом, увеличенный до удобной для Tesseract высоты. */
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

class ScreenOcrHelper(private val context: Context? = null) {

    companion object {
        @Volatile
        private var shared: ScreenOcrHelper? = null

        /** Один экземпляр на процесс: модели Tesseract и ML Kit не пересоздаются на каждый скан и тап. */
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

    /** TessBaseAPI не потокобезопасен: все обращения (init, распознавание) идут под этим замком. */
    private val tessLock = Any()

    // Какие письменности каждый движок реально умеет читать. Это основа арбитража в SmartOcr.
    private val scLatin = setOf(S.LATIN, S.COMMON)
    private val scTess = setOf(S.CYRILLIC, S.LATIN, S.COMMON)
    private val scZh = setOf(S.HAN, S.LATIN, S.COMMON)
    private val scJa = setOf(S.HIRAGANA, S.KATAKANA, S.HAN, S.LATIN, S.COMMON)
    private val scKo = setOf(S.HANGUL, S.LATIN, S.COMMON)
    private val scDeva = setOf(S.DEVANAGARI, S.LATIN, S.COMMON)

    /** Прогрев Tesseract в фоне, чтобы первое нажатие на блок не ждало загрузки моделей. */
    fun warmUp() {
        val ctx = context ?: return
        Thread {
            try {
                synchronized(tessLock) { initTesseract(ctx) }
            } catch (t: Throwable) {
                Log.e("OCR", "warmUp failed: ${t.message}")
            }
        }.start()
    }

    // ------------------------------------------------------------------
    // Стадия 1: быстро найти рамки строк (текст здесь предварительный)
    // ------------------------------------------------------------------

    suspend fun scanLines(bitmap: Bitmap): List<ScreenTextItem> = coroutineScope {
        val latin = async { mlKitLines(mlKitRecognizer, bitmap) }
        val han = async { mlKitLines(chineseRecognizer, bitmap) }
        val all = (latin.await() + han.await()).filter { it.first.width() > 4 && it.first.height() > 4 }

        // Большая рамка вытесняет вложенные в неё меньшие (строка «hoyo-mix + иероглифы» целиком, а не обрывками).
        val kept = ArrayList<Pair<Rect, String>>()
        for (c in all.sortedByDescending { it.first.width().toLong() * it.first.height() }) {
            val area = c.first.width().toLong() * c.first.height()
            val covered = kept.any { k ->
                val inter = Rect()
                inter.setIntersect(k.first, c.first) && inter.width().toLong() * inter.height() >= 0.6 * area
            }
            if (!covered) kept += c
        }
        kept.sortedWith(compareBy({ it.first.top }, { it.first.left }))
            .mapIndexed { i, (rect, text) -> ScreenTextItem("auto_$i", text, rect, engineTag = "scan") }
    }

    private suspend fun mlKitLines(recognizer: TextRecognizer, bitmap: Bitmap): List<Pair<Rect, String>> =
        suspendCancellableCoroutine { cont ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { text ->
                    val out = ArrayList<Pair<Rect, String>>()
                    for (block in text.textBlocks) {
                        for (line in block.lines) {
                            val b = line.boundingBox ?: continue
                            val t = line.text.trim()
                            if (t.isNotEmpty()) out += Pair(Rect(b), t)
                        }
                    }
                    if (cont.isActive) cont.resume(out)
                }
                .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
        }

    // ------------------------------------------------------------------
    // Стадия 2: точный текст выбранной строки (вызывается при нажатии на блок)
    // ------------------------------------------------------------------

    suspend fun refineLine(screenshot: Bitmap, item: ScreenTextItem): ScreenTextItem =
        withContext(Dispatchers.Default) {
            val started = System.currentTimeMillis()
            try {
                val box = item.boundingBox
                val pad = (box.height() * 0.3f).toInt().coerceIn(6, 24)
                val crop = cropBitmap(screenshot, box, pad)

                val outputs: List<EngineOutput>? = withTimeoutOrNull(10_000) {
                    coroutineScope {
                        val tess = async { tesseractLine(crop) }
                        val lat = async { mlKitWords(mlKitRecognizer, crop, "mlkit_latin", scLatin) }
                        val zh = async { mlKitWords(chineseRecognizer, crop, "mlkit_zh", scZh) }
                        val ja = async { mlKitWords(japaneseRecognizer, crop, "mlkit_ja", scJa) }
                        val ko = async { mlKitWords(koreanRecognizer, crop, "mlkit_ko", scKo) }
                        val dv = async { mlKitWords(devanagariRecognizer, crop, "mlkit_deva", scDeva) }
                        listOf(tess.await(), lat.await(), zh.await(), ja.await(), ko.await(), dv.await())
                    }
                }
                if (outputs == null) {
                    Log.w("OCR", "refine timeout for ${item.id}")
                    return@withContext item.copy(refined = true)
                }

                // Полный разбор в логе: по нему подбираются пороги в OcrTuning (adb logcat -s OCR)
                for (o in outputs) {
                    Log.d("OCR", "  ${o.id} conf=${"%.2f".format(o.meanConf())} err=${o.error} text=${o.words.joinToString(" ") { w -> w.text }}")
                }
                val decision = SmartOcr.arbitrate(outputs[0], outputs[1], outputs.drop(2))
                Log.d("OCR", "refine ${item.id} ${System.currentTimeMillis() - started}ms -> [${decision.text}] src=${decision.sources} ${decision.note}")

                if (decision.text.isBlank()) {
                    item.copy(refined = true)
                } else {
                    val tag = "auto:" + decision.sources.joinToString("+") { it.removePrefix("mlkit_") }
                    item.copy(text = decision.text, engineTag = tag, refined = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e("OCR", "refineLine error: ${t.message}", t)
                item.copy(refined = true)
            }
        }

    /** ML Kit на уровне слов с НАСТОЯЩЕЙ уверенностью (а не константой 0.5/0.95, как было раньше). */
    private suspend fun mlKitWords(recognizer: TextRecognizer, bitmap: Bitmap, id: String, scripts: Set<S>): EngineOutput =
        suspendCancellableCoroutine { cont ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { text ->
                    val words = ArrayList<OcrWord>()
                    for (block in text.textBlocks) {
                        for (line in block.lines) {
                            for (el in line.elements) {
                                val b = el.boundingBox ?: continue
                                val t = el.text.trim()
                                if (t.isEmpty()) continue
                                val c = el.confidence
                                words += OcrWord(t, b.left, b.top, b.right, b.bottom, if (c > 0f) c else 0.6f)
                            }
                        }
                    }
                    if (cont.isActive) cont.resume(EngineOutput(id, scripts, words))
                }
                .addOnFailureListener { e ->
                    if (cont.isActive) cont.resume(EngineOutput(id, scripts, emptyList(), e.message ?: "mlkit error"))
                }
        }

    private fun tesseractLine(crop: Bitmap): EngineOutput {
        val ctx = context ?: return EngineOutput("tess", scTess, emptyList(), "No context")
        return synchronized(tessLock) {
            if (!initTesseract(ctx) || tessApi == null) {
                EngineOutput("tess", scTess, emptyList(), "Tesseract init failed")
            } else {
                val api = tessApi!!
                try {
                    val dark = CropPreprocessor.isDarkBackground(crop)
                    var best = tessPass(api, CropPreprocessor.forTesseract(crop, invert = dark))
                    // Низкая уверенность: ещё одна попытка с другой полярностью и бóльшим масштабом
                    if (best.meanConf() < 0.65f) {
                        val alt = tessPass(api, CropPreprocessor.forTesseract(crop, invert = !dark, scaleBoost = 1.5f))
                        if (alt.meanConf() > best.meanConf()) best = alt
                    }
                    best
                } catch (t: Throwable) {
                    EngineOutput("tess", scTess, emptyList(), t.message ?: "tess error")
                }
            }
        }
    }

    private fun tessPass(api: TessBaseAPI, p: PreparedCrop): EngineOutput {
        api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SINGLE_LINE
        api.setImage(p.bitmap)
        var words = tessWords(api, p)
        if (words.isEmpty()) {
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
            words = tessWords(api, p)
        }
        api.clear()
        return EngineOutput("tess", scTess, words)
    }

    private fun tessWords(api: TessBaseAPI, p: PreparedCrop): List<OcrWord> {
        val out = ArrayList<OcrWord>()
        val iter = api.resultIterator ?: return out
        try {
            iter.begin()
            do {
                val t = iter.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                val r = iter.getBoundingBox(TessBaseAPI.PageIteratorLevel.RIL_WORD)
                val c = iter.confidence(TessBaseAPI.PageIteratorLevel.RIL_WORD) / 100f
                if (!t.isNullOrBlank() && r != null && r.size >= 4) {
                    // обратно в координаты кропа: убрать поля и масштаб
                    out += OcrWord(
                        t.trim(),
                        ((r[0] - p.margin) / p.scale).toInt(), ((r[1] - p.margin) / p.scale).toInt(),
                        ((r[2] - p.margin) / p.scale).toInt(), ((r[3] - p.margin) / p.scale).toInt(),
                        c.coerceIn(0f, 1f)
                    )
                }
            } while (iter.next(TessBaseAPI.PageIteratorLevel.RIL_WORD))
        } finally {
            iter.delete()
        }
        return out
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

    fun recognizeBitmap(
        bitmap: Bitmap,
        engineMode: OcrEngineMode = OcrEngineMode.DEFAULT,
        snapshot: A11ySnapshot? = null,
        onResult: (List<ScreenTextItem>) -> Unit
    ) {
        java.util.concurrent.Executors.newSingleThreadExecutor().execute {
            try {
                val preparedBitmap = ImagePreProcessor.prepareBitmapForOcr(bitmap)
                ImagePreProcessor.saveDebugBitmap(context, preparedBitmap)
                val ctx = context
                val selectedMode = if (engineMode == OcrEngineMode.DEFAULT && ctx != null) {
                    OcrEngineMode.getSavedEngineMode(ctx)
                } else {
                    engineMode
                }

                Log.d("OCR", "recognizeBitmap starting on background thread with selectedMode=$selectedMode (engineMode passed=$engineMode)")

                when (selectedMode) {
                    OcrEngineMode.MLKIT -> runMlKit(preparedBitmap, engineTag = "mlkit", onResult = onResult)
                    OcrEngineMode.TESSERACT -> runTesseract(preparedBitmap, engineTag = "tess", allowFallback = false, onResult = onResult)
                    OcrEngineMode.PADDLE -> runPaddle(preparedBitmap, engineTag = "paddle", onResult = onResult)
                    OcrEngineMode.DEFAULT -> {
                        // Текст берётся из дерева интерфейса (точный, без OCR). OCR подключается только там,
                        // где дерево пустое или на экране много картинок/WebView.
                        if (snapshot == null) {
                            runAuto(bitmap, onResult)
                        } else if (!AccessibilityTextCollector.needsOcr(snapshot)) {
                            onResult(snapshot.items)
                        } else {
                            warmUp()
                            val ocr = kotlinx.coroutines.runBlocking(Dispatchers.Default) { scanLines(bitmap) }
                            onResult(AccessibilityTextCollector.mergeWithOcr(snapshot.items, ocr))
                        }
                    }
                    OcrEngineMode.AUTO -> runAuto(bitmap, onResult)
                }
            } catch (e: Throwable) {
                Log.e("OCR", "recognizeBitmap error: ${e.message}", e)
                onResult(emptyList())
            }
        }
    }

    /** Стадия 1 режима AUTO: только рамки строк. Точный текст считается при нажатии на блок (refineLine). */
    private fun runAuto(bitmap: Bitmap, onResult: (List<ScreenTextItem>) -> Unit) {
        warmUp()
        val items = kotlinx.coroutines.runBlocking(Dispatchers.Default) { scanLines(bitmap) }
        if (items.isNotEmpty()) onResult(items) else runMlKitWithFallback(bitmap, onResult = onResult)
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
                            val cleanedText = rawText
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
                            val cleanedText = rawText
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
        synchronized(tessLock) { runTesseractLocked(bitmap, engineTag, allowFallback, onResult) }
    }

    private fun runTesseractLocked(bitmap: Bitmap, engineTag: String, allowFallback: Boolean, onResult: (List<ScreenTextItem>) -> Unit) {
        val ctx = context
        if (ctx != null) {
            val isReady = initTesseract(ctx)
            if (isReady && tessApi != null) {
                try {
                    val api = tessApi!!
                    api.pageSegMode = TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT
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
                                val cleaned = lineText.trim()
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
                            val cleaned = lineText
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
            runMlKit(bitmap, engineTag = "mlkit") { items ->
                onResult(items)
            }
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
