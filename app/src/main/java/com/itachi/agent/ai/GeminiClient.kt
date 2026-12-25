package com.itachi.agent.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AgentAction(
    val name: String,
    val args: JSONObject
)

data class GeminiResponse(
    val text: String?,
    val action: AgentAction?,
    val error: String? = null
)

class GeminiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generateStep(
        apiKey: String,
        model: String,
        systemPrompt: String,
        conversationHistory: JSONArray,
        screenshotBase64: String?,
        uiTreeSummary: String
    ): GeminiResponse = withContext(Dispatchers.IO) {
        try {
            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

            val currentParts = JSONArray()
            if (!screenshotBase64.isNullOrBlank()) {
                currentParts.put(JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", "image/jpeg")
                        put("data", screenshotBase64)
                    })
                })
            }
            currentParts.put(JSONObject().apply {
                put("text", "Current UI Tree:\n$uiTreeSummary")
            })

            val contents = JSONArray(conversationHistory.toString())
            contents.put(JSONObject().apply {
                put("role", "user")
                put("parts", currentParts)
            })

            val bodyJson = JSONObject().apply {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                })
                put("contents", contents)
                put("tools", JSONArray().put(JSONObject().apply {
                    put("functionDeclarations", buildToolDeclarations())
                }))
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.2)
                    put("maxOutputTokens", 1024)
                })
            }

            val request = Request.Builder()
                .url(url)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = try {
                        JSONObject(raw).optJSONObject("error")?.optString("message") ?: raw
                    } catch (_: Exception) {
                        "HTTP ${response.code}: $raw"
                    }
                    return@withContext GeminiResponse(null, null, errMsg)
                }

                val root = JSONObject(raw)
                val candidates = root.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    return@withContext GeminiResponse(null, null, "No response candidates from Gemini.")
                }

                val parts = candidates.getJSONObject(0)
                    .optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?: return@withContext GeminiResponse(null, null, "Empty content parts.")

                var textOut: String? = null
                var actionOut: AgentAction? = null

                for (i in 0 until parts.length()) {
                    val part = parts.getJSONObject(i)
                    if (part.has("functionCall")) {
                        val fc = part.getJSONObject("functionCall")
                        actionOut = AgentAction(
                            name = fc.getString("name"),
                            args = fc.optJSONObject("args") ?: JSONObject()
                        )
                    } else if (part.has("text")) {
                        textOut = (textOut ?: "") + part.getString("text")
                    }
                }

                GeminiResponse(textOut, actionOut)
            }
        } catch (e: Exception) {
            GeminiResponse(null, null, e.message ?: "Unknown network error")
        }
    }

    private fun buildToolDeclarations(): JSONArray {
        return JSONArray().apply {
            put(fn("tap", "Tap at screen coordinates (x, y) in pixels.", mapOf(
                "x" to "integer", "y" to "integer", "reason" to "string"
            ), listOf("x", "y")))

            put(fn("long_press", "Long press at screen coordinates (x, y).", mapOf(
                "x" to "integer", "y" to "integer"
            ), listOf("x", "y")))

            put(fn("scroll", "Scroll/swipe from (x1, y1) to (x2, y2).", mapOf(
                "x1" to "integer", "y1" to "integer", "x2" to "integer", "y2" to "integer"
            ), listOf("x1", "y1", "x2", "y2")))

            put(fn("drag", "Drag an element from (x1, y1) to (x2, y2).", mapOf(
                "x1" to "integer", "y1" to "integer", "x2" to "integer", "y2" to "integer"
            ), listOf("x1", "y1", "x2", "y2")))

            put(fn("type_text", "Type text into the currently focused input field.", mapOf(
                "text" to "string"
            ), listOf("text")))

            put(fn("press_back", "Press the Android system Back button.", emptyMap(), emptyList()))
            put(fn("press_home", "Press the Android system Home button.", emptyMap(), emptyList()))

            put(fn("open_app", "Open an installed app by package name or app name.", mapOf(
                "app_name" to "string"
            ), listOf("app_name")))

            put(fn("web_research", "Search the web or fetch a URL to research information.", mapOf(
                "query" to "string"
            ), listOf("query")))

            put(fn("read_file", "Read a file from Itachi's authorized workspace.", mapOf(
                "filename" to "string"
            ), listOf("filename")))

            put(fn("write_file", "Write or save a file in Itachi's authorized workspace.", mapOf(
                "filename" to "string", "content" to "string"
            ), listOf("filename", "content")))

            put(fn("save_memory", "Propose saving an important user preference or fact to authorized memory.", mapOf(
                "fact" to "string"
            ), listOf("fact")))

            put(fn("done", "Finish the task and reply to the user in their language (Bangla or English).", mapOf(
                "summary" to "string"
            ), listOf("summary")))
        }
    }

    private fun fn(
        name: String,
        description: String,
        props: Map<String, String>,
        required: List<String>
    ): JSONObject {
        val properties = JSONObject()
        for ((k, type) in props) {
            properties.put(k, JSONObject().put("type", type))
        }
        return JSONObject().apply {
            put("name", name)
            put("description", description)
            if (props.isNotEmpty()) {
                put("parameters", JSONObject().apply {
                    put("type", "object")
                    put("properties", properties)
                    put("required", JSONArray(required))
                })
            }
        }
    }
}
