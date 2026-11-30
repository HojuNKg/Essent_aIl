package com.HojuNK.essent_all

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ClipboardItem(
    val id: String = UUID.randomUUID().toString(),
    val type: String = "text", // "text", "link", "image"
    val content: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isPinned: Boolean = false,
    val isNote: Boolean = false,
    val isFixed: Boolean = false
)

object ClipboardHistoryManager {
    private const val PREF_NAME = "clipboard_history_prefs"
    private const val KEY_HISTORY = "clipboard_history_list"
    private const val MAX_ITEMS = 50

    val historyUpdatedFlow = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1, extraBufferCapacity = 10)

    fun getHistory(context: Context): List<ClipboardItem> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<ClipboardItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val savedId = obj.optString("id", "")
                val contentVal = obj.opt("content")
                val contentStr = when (contentVal) {
                    is JSONObject -> contentVal.toString()
                    is JSONArray -> contentVal.toString()
                    is String -> contentVal
                    else -> obj.optString("content", "")
                }
                val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                val id = if (savedId.isNotBlank()) {
                    savedId
                } else {
                    UUID.randomUUID().toString()
                }

                list.add(
                    ClipboardItem(
                        id = id,
                        type = obj.optString("type", "text"),
                        content = contentStr,
                        timestamp = timestamp,
                        isPinned = obj.optBoolean("isPinned", false),
                        isNote = obj.optBoolean("isNote", false),
                        isFixed = obj.optBoolean("isFixed", false)
                    )
                )
            }
            list.sortedByDescending { it.timestamp }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveHistory(context: Context, list: List<ClipboardItem>) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray()
        for (item in list) {
            val contentVal = try {
                val trimmed = item.content.trim()
                if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                    JSONObject(trimmed)
                } else {
                    item.content
                }
            } catch (e: Exception) {
                item.content
            }

            val obj = JSONObject().apply {
                put("id", item.id)
                put("type", item.type)
                put("content", contentVal)
                put("timestamp", item.timestamp)
                put("isPinned", item.isPinned)
                put("isNote", item.isNote)
                put("isFixed", item.isFixed)
            }
            arr.put(obj)
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).commit()
        historyUpdatedFlow.tryEmit(Unit)
    }

    fun addItemAndGetId(
        context: Context,
        content: String,
        type: String = "text",
        isNote: Boolean = false,
        timestamp: Long = System.currentTimeMillis()
    ): String {
        if (content.isBlank()) return ""

        val processedContent = processAndCopyImagesInternal(context, content)
        val current = getHistory(context).toMutableList()
        
        val resolvedType = when {
            type == "image" || processedContent.startsWith("content://") || processedContent.startsWith("file://") -> "image"
            processedContent.startsWith("http://") || processedContent.startsWith("https://") -> "link"
            else -> "text"
        }

        // If item already exists, remove it and re-add at the top
        val existing = current.find { it.content == processedContent }
        if (existing != null) {
            current.remove(existing)
            val newItem = existing.copy(timestamp = timestamp, isNote = existing.isNote || isNote)
            current.add(0, newItem)
            saveHistory(context, current)
            return newItem.id
        }

        val newItem = ClipboardItem(
            type = resolvedType,
            content = processedContent,
            timestamp = timestamp,
            isNote = isNote
        )
        current.add(0, newItem)
        if (current.size > MAX_ITEMS) {
            val pinned = current.filter { it.isPinned || it.isFixed }
            val unpinned = current.filter { !it.isPinned && !it.isFixed }.take(MAX_ITEMS - pinned.size)
            saveHistory(context, pinned + unpinned)
        } else {
            saveHistory(context, current)
        }
        return newItem.id
    }

    fun addItem(context: Context, content: String, type: String = "text", timestamp: Long = System.currentTimeMillis()) {
        addItemAndGetId(context, content, type = type, timestamp = timestamp)
    }

    fun syncSystemClipboard(context: Context): Boolean {
        try {
            val keyMap = Config.readBlocking(context)
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = cm?.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val item = clip.getItemAt(0)
                val text = item.text?.toString()
                val uri = item.uri
                if (!text.isNullOrBlank()) {
                    if (!keyMap.autoAddCopiedText) return false
                    val history = getHistory(context)
                    if (history.none { it.content == text }) {
                        addItem(context, text, "text")
                        return true
                    }
                } else if (uri != null) {
                    if (!keyMap.autoAddCopiedImage) return false
                    val history = getHistory(context)
                    if (history.none { it.content == uri.toString() }) {
                        addItem(context, uri.toString(), "image")
                        return true
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("ClipboardHistoryManager", "Sync system clipboard failed", e)
        }
        return false
    }

    fun removeItem(context: Context, id: String) {
        val current = getHistory(context).toMutableList()
        val removedItem = current.find { it.id == id }
        current.removeAll { it.id == id }
        saveHistory(context, current)

        if (removedItem != null) {
            cleanUnusedInternalImages(context, removedItem, current)
        }
    }

    fun updateItem(context: Context, updatedItem: ClipboardItem) {
        val processedContent = processAndCopyImagesInternal(context, updatedItem.content)
        val current = getHistory(context).toMutableList()
        var index = current.indexOfFirst { it.id == updatedItem.id }
        if (index == -1) {
            index = current.indexOfFirst { it.timestamp == updatedItem.timestamp }
        }
        if (index != -1) {
            val originalTimestamp = current[index].timestamp
            val stableId = current[index].id
            val updated = updatedItem.copy(id = stableId, content = processedContent, timestamp = originalTimestamp)
            current.removeAll { it.id == stableId }
            current.add(0, updated)
            saveHistory(context, current)
        } else {
            current.removeAll { it.id == updatedItem.id }
            val newItem = updatedItem.copy(content = processedContent)
            current.add(0, newItem)
            saveHistory(context, current)
        }
    }

    fun togglePin(context: Context, id: String) {
        val current = getHistory(context).map { item ->
            if (item.id == id) item.copy(isPinned = !item.isPinned) else item
        }
        saveHistory(context, current)
    }

    fun toggleFixed(context: Context, id: String) {
        val current = getHistory(context).map { item ->
            if (item.id == id) item.copy(isFixed = !item.isFixed) else item
        }
        saveHistory(context, current)
    }

    fun clearHistory(context: Context) {
        val current = getHistory(context).filter { it.isPinned || it.isFixed }
        saveHistory(context, current)
    }

    fun copyToClipboard(context: Context, text: String) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (text.contains("<") && text.contains(">")) {
                val plainText = android.text.Html.fromHtml(text, android.text.Html.FROM_HTML_MODE_LEGACY).toString().trimEnd()
                val clipData = ClipData.newHtmlText("EssentAI Clipboard", plainText, text)
                cm?.setPrimaryClip(clipData)
            } else {
                cm?.setPrimaryClip(ClipData.newPlainText("EssentAI Clipboard", text))
            }
            addItem(context, text)
        } catch (e: Exception) {
            // ignore
        }
    }

    fun copyToClipboard(context: Context, item: ClipboardItem) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            if (item.type == "image") {
                val uri = Uri.parse(item.content)
                cm?.setPrimaryClip(ClipData.newUri(context.contentResolver, "EssentAI Clipboard Image", uri))
            } else {
                if (item.content.contains("<") && item.content.contains(">")) {
                    val plainText = android.text.Html.fromHtml(item.content, android.text.Html.FROM_HTML_MODE_LEGACY).toString().trimEnd()
                    val clipData = ClipData.newHtmlText("EssentAI Clipboard", plainText, item.content)
                    cm?.setPrimaryClip(clipData)
                } else {
                    cm?.setPrimaryClip(ClipData.newPlainText("EssentAI Clipboard", item.content))
                }
            }
            addItem(context, item.content, item.type)
        } catch (e: Exception) {
            Log.e("ClipboardHistoryManager", "Copy to clipboard failed", e)
        }
    }

    fun processAndCopyImagesInternal(context: Context, content: String): String {
        val trimmed = content.trim()
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            try {
                val rootObj = JSONObject(trimmed)
                val blocksArr = rootObj.optJSONArray("blocks")
                if (blocksArr != null) {
                    var modified = false
                    for (i in 0 until blocksArr.length()) {
                        val blockObj = blocksArr.getJSONObject(i)
                        if (blockObj.optString("type") == "image") {
                            val path = blockObj.optString("path", "")
                            if (path.isNotEmpty()) {
                                val newPath = copyImageToInternalStorage(context, path)
                                if (newPath != path) {
                                    blockObj.put("path", newPath)
                                    modified = true
                                }
                            }
                        }
                    }
                    if (modified) {
                        return rootObj.toString()
                    }
                }
            } catch (e: Exception) {}
        } else if (trimmed.startsWith("content://") || trimmed.startsWith("file://") || (trimmed.startsWith("/") && (trimmed.endsWith(".png", ignoreCase = true) || trimmed.endsWith(".jpg", ignoreCase = true) || trimmed.endsWith(".jpeg", ignoreCase = true) || trimmed.endsWith(".webp", ignoreCase = true)))) {
            return copyImageToInternalStorage(context, trimmed)
        }
        return content
    }

    fun copyImageToInternalStorage(context: Context, sourcePathOrUri: String): String {
        if (sourcePathOrUri.isBlank()) return sourcePathOrUri
        val cleanPath = sourcePathOrUri.removePrefix("file://")
        
        val imagesDir = File(context.filesDir, "note_images")
        if (!imagesDir.exists()) {
            imagesDir.mkdirs()
        }

        if (cleanPath.startsWith(imagesDir.absolutePath)) {
            return cleanPath
        }

        val originalName = try {
            if (cleanPath.startsWith("content://")) {
                val uri = Uri.parse(cleanPath)
                var name: String? = null
                context.contentResolver.query(uri, arrayOf(MediaStore.Images.Media.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(MediaStore.Images.Media.DISPLAY_NAME)
                        if (idx != -1) name = cursor.getString(idx)
                    }
                }
                name ?: "img_${System.currentTimeMillis()}.png"
            } else {
                File(cleanPath).name.takeIf { !it.isNullOrBlank() } ?: "img_${System.currentTimeMillis()}.png"
            }
        } catch (e: Exception) {
            "img_${System.currentTimeMillis()}.png"
        }

        val destFile = File(imagesDir, originalName)

        return try {
            if (cleanPath.startsWith("content://")) {
                val uri = Uri.parse(cleanPath)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                }
            } else {
                val srcFile = File(cleanPath)
                if (srcFile.exists()) {
                    srcFile.copyTo(destFile, overwrite = true)
                } else {
                    return cleanPath
                }
            }
            destFile.absolutePath
        } catch (e: Exception) {
            Log.e("ClipboardHistoryManager", "Error copying image to internal storage: ${e.message}")
            cleanPath
        }
    }

    private fun cleanUnusedInternalImages(context: Context, removedItem: ClipboardItem, remainingHistory: List<ClipboardItem>) {
        try {
            val imagesDir = File(context.filesDir, "note_images")
            if (!imagesDir.exists()) return

            val removedPaths = extractAllImagePaths(removedItem)
            val remainingPaths = remainingHistory.flatMap { extractAllImagePaths(it) }.toSet()

            for (path in removedPaths) {
                if (path.startsWith(imagesDir.absolutePath)) {
                    if (path !in remainingPaths) {
                        val f = File(path)
                        if (f.exists()) {
                            f.delete()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("ClipboardHistoryManager", "Error cleaning unused images: ${e.message}")
        }
    }

    fun extractAllImagePaths(item: ClipboardItem): List<String> {
        val paths = mutableListOf<String>()
        val content = item.content.trim()
        if (content.startsWith("{") && content.endsWith("}")) {
            try {
                val obj = JSONObject(content)
                val arr = obj.optJSONArray("blocks")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val block = arr.getJSONObject(i)
                        if (block.optString("type") == "image") {
                            val p = block.optString("path", "")
                            if (p.isNotBlank()) paths.add(p)
                        }
                    }
                }
            } catch (e: Exception) {}
        } else if (item.type == "image" || content.startsWith("content://") || content.startsWith("file://") || (content.startsWith("/") && (content.endsWith(".png", ignoreCase = true) || content.endsWith(".jpg", ignoreCase = true) || content.endsWith(".jpeg", ignoreCase = true) || content.endsWith(".webp", ignoreCase = true)))) {
            if (!content.startsWith("{")) {
                paths.add(content.removePrefix("file://"))
            }
        }
        return paths
    }
}

object ClipboardConvertPreferences {
    private const val PREF_NAME = "clipboard_convert_prefs"
    private const val KEY_DONT_ASK = "dont_ask_convert"
    private const val KEY_ALWAYS_CONVERT = "always_convert"

    fun getDontAsk(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_DONT_ASK, false)
    }

    fun getAlwaysConvert(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ALWAYS_CONVERT, true)
    }

    fun setPreference(context: Context, dontAsk: Boolean, convert: Boolean) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_DONT_ASK, dontAsk)
            .putBoolean(KEY_ALWAYS_CONVERT, convert)
            .apply()
    }
}
