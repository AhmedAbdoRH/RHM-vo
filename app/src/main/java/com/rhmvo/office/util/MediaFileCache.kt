package com.rhmvo.office.util

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object MediaFileCache {
    private val memoryCache = ConcurrentHashMap<String, String>()

    fun get(context: Context, messageId: String): String? {
        memoryCache[messageId]?.let { return it }
        val file = File(context.cacheDir, "media_$messageId.b64")
        if (file.exists() && file.isFile) {
            val content = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()?.takeIf { it.isNotBlank() }
            if (content != null) {
                memoryCache[messageId] = content
                return content
            }
        }
        return null
    }

    fun put(context: Context, messageId: String, base64: String) {
        if (base64.isBlank()) return
        memoryCache[messageId] = base64
        val file = File(context.cacheDir, "media_$messageId.b64")
        runCatching { file.writeText(base64, Charsets.UTF_8) }
    }
}
