package com.itachi.agent.tools

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class WebResearchTool {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun searchOrFetch(queryOrUrl: String): String = withContext(Dispatchers.IO) {
        try {
            val targetUrl = if (queryOrUrl.startsWith("http://") || queryOrUrl.startsWith("https://")) {
                queryOrUrl
            } else {
                "https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(queryOrUrl, "UTF-8")
            }
            val request = Request.Builder()
                .url(targetUrl)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) ItachiAgent/1.0")
                .build()
            client.newCall(request).execute().use { resp ->
                val html = resp.body?.string().orEmpty()
                val text = html
                    .replace(Regex("<script[^>]*>[\\s\\S]*?</script>"), " ")
                    .replace(Regex("<style[^>]*>[\\s\\S]*?</style>"), " ")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                text.take(2500).ifEmpty { "No readable content found." }
            }
        } catch (e: Exception) {
            "Web research error: ${e.message}"
        }
    }
}

class FileAssistantTool(context: Context) {
    private val workspace = File(context.filesDir, "itachi_workspace").apply { mkdirs() }

    fun readFile(filename: String): String {
        val safeName = File(filename).name
        val file = File(workspace, safeName)
        return if (file.exists()) file.readText() else "File '$safeName' not found."
    }

    fun writeFile(filename: String, content: String): String {
        val safeName = File(filename).name
        val file = File(workspace, safeName)
        file.writeText(content)
        return "Saved '$safeName' (${content.length} chars)."
    }

    fun listFiles(): List<String> = workspace.list()?.toList().orEmpty()
}

class MemoryManager(context: Context) {
    private val prefs = context.getSharedPreferences("itachi_authorized_memory", Context.MODE_PRIVATE)

    fun getAll(): List<String> {
        val raw = prefs.getString("facts", "") ?: ""
        return raw.split("\n").filter { it.isNotBlank() }
    }

    fun add(fact: String) {
        val current = getAll().toMutableList()
        val clean = fact.trim().replace("\n", " ")
        if (clean.isNotBlank() && !current.contains(clean)) {
            current.add(clean)
            prefs.edit().putString("facts", current.joinToString("\n")).apply()
        }
    }

    fun removeAt(index: Int) {
        val current = getAll().toMutableList()
        if (index in current.indices) {
            current.removeAt(index)
            prefs.edit().putString("facts", current.joinToString("\n")).apply()
        }
    }

    fun clear() {
        prefs.edit().remove("facts").apply()
    }
}
