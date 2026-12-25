package com.itachi.agent.ai

import android.util.Base64
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LiveToolCall(
    val id: String,
    val name: String,
    val args: JSONObject
)

interface GeminiLiveListener {
    fun onReady()
    fun onInputTranscript(text: String)
    fun onOutputTranscript(text: String)
    fun onAudioData(pcm24kBytes: ByteArray)
    fun onToolCalls(calls: List<LiveToolCall>)
    fun onInterrupted()
    fun onTurnComplete()
    fun onError(message: String)
    fun onClosed()
}

class GeminiLiveClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null

    fun connect(
        apiKey: String,
        model: String,
        voiceName: String,
        systemPrompt: String,
        tools: JSONArray,
        listener: GeminiLiveListener
    ) {
        disconnect()
        val encodedKey = URLEncoder.encode(apiKey, "UTF-8")
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=$encodedKey"
        val request = Request.Builder().url(url).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                val setup = JSONObject().apply {
                    put("setup", JSONObject().apply {
                        put("model", "models/$model")
                        put("generationConfig", JSONObject().apply {
                            put("responseModalities", JSONArray().put("AUDIO"))
                            put("mediaResolution", "MEDIA_RESOLUTION_HIGH")
                            put("speechConfig", JSONObject().apply {
                                put("voiceConfig", JSONObject().apply {
                                    put("prebuiltVoiceConfig", JSONObject().apply {
                                        put("voiceName", voiceName)
                                    })
                                })
                            })
                        })
                        put("systemInstruction", JSONObject().apply {
                            put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                        })
                        put("inputAudioTranscription", JSONObject())
                        put("outputAudioTranscription", JSONObject())
                        put("realtimeInputConfig", JSONObject().apply {
                            put("automaticActivityDetection", JSONObject().apply {
                                put("silenceDurationMs", 260)
                            })
                        })
                        put("contextWindowCompression", JSONObject().apply {
                            put("slidingWindow", JSONObject())
                        })
                        put("tools", JSONArray().put(JSONObject().apply {
                            put("functionDeclarations", tools)
                        }))
                    })
                }
                ws.send(setup.toString())
            }

            override fun onMessage(ws: WebSocket, text: String) {
                handleServerMessage(text, listener)
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                handleServerMessage(bytes.utf8(), listener)
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                listener.onError(t.message ?: "WebSocket connection failed")
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                listener.onClosed()
            }
        })
    }

    private fun handleServerMessage(raw: String, listener: GeminiLiveListener) {
        try {
            val e = JSONObject(raw)
            if (e.has("error")) {
                val msg = e.optJSONObject("error")?.optString("message") ?: "Gemini Live error"
                listener.onError(msg)
                return
            }
            if (e.optBoolean("setupComplete", false) || e.has("setupComplete")) {
                listener.onReady()
            }
            val content = e.optJSONObject("serverContent")
            if (content != null) {
                if (content.optBoolean("interrupted", false)) {
                    listener.onInterrupted()
                }
                val inText = content.optJSONObject("inputTranscription")?.optString("text")
                if (!inText.isNullOrBlank()) {
                    listener.onInputTranscript(inText)
                }
                val outText = content.optJSONObject("outputTranscription")?.optString("text")
                if (!outText.isNullOrBlank()) {
                    listener.onOutputTranscript(outText)
                }
                val parts = content.optJSONObject("modelTurn")?.optJSONArray("parts")
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val part = parts.getJSONObject(i)
                        val inline = part.optJSONObject("inlineData")
                        if (inline != null) {
                            val mime = inline.optString("mimeType", "")
                            val b64 = inline.optString("data", "")
                            if (mime.startsWith("audio/") && b64.isNotEmpty()) {
                                val bytes = Base64.decode(b64, Base64.NO_WRAP)
                                listener.onAudioData(bytes)
                            }
                        }
                    }
                }
                if (content.optBoolean("turnComplete", false)) {
                    listener.onTurnComplete()
                }
            }

            val toolCall = e.optJSONObject("toolCall")
            if (toolCall != null) {
                val callsArr = toolCall.optJSONArray("functionCalls")
                if (callsArr != null && callsArr.length() > 0) {
                    val list = mutableListOf<LiveToolCall>()
                    for (i in 0 until callsArr.length()) {
                        val fc = callsArr.getJSONObject(i)
                        list.add(
                            LiveToolCall(
                                id = fc.optString("id", ""),
                                name = fc.getString("name"),
                                args = fc.optJSONObject("args") ?: JSONObject()
                            )
                        )
                    }
                    listener.onToolCalls(list)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun sendAudioChunk(pcm16kBytes: ByteArray) {
        val b64 = Base64.encodeToString(pcm16kBytes, Base64.NO_WRAP)
        val msg = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("audio", JSONObject().apply {
                    put("mimeType", "audio/pcm;rate=16000")
                    put("data", b64)
                })
            })
        }
        webSocket?.send(msg.toString())
    }

    fun sendVideoFrame(jpegBase64: String) {
        val msg = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("video", JSONObject().apply {
                    put("mimeType", "image/jpeg")
                    put("data", jpegBase64)
                })
            })
        }
        webSocket?.send(msg.toString())
    }

    fun sendToolResponses(responses: List<Triple<String, String, String>>, screenshotBase64: String? = null) {
        val arr = JSONArray()
        for ((id, name, result) in responses) {
            val respObj = JSONObject().apply {
                put("id", id)
                put("name", name)
                put("response", JSONObject().put("result", result))
            }
            arr.put(respObj)
        }
        if (!screenshotBase64.isNullOrBlank()) {
            sendVideoFrame(screenshotBase64)
        }
        val msg = JSONObject().apply {
            put("toolResponse", JSONObject().put("functionResponses", arr))
        }
        webSocket?.send(msg.toString())
    }

    fun disconnect() {
        webSocket?.close(1000, "Client closed")
        webSocket = null
    }
}
