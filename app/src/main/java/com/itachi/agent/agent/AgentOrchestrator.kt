package com.itachi.agent.agent

import android.content.Context
import android.content.Intent
import com.itachi.agent.accessibility.ItachiAccessibilityService
import com.itachi.agent.ai.GeminiClient
import com.itachi.agent.ai.GeminiLiveClient
import com.itachi.agent.ai.GeminiLiveListener
import com.itachi.agent.ai.LiveToolCall
import com.itachi.agent.security.KeystoreManager
import com.itachi.agent.tools.FileAssistantTool
import com.itachi.agent.tools.MemoryManager
import com.itachi.agent.tools.WebResearchTool
import com.itachi.agent.voice.LiveAudioManager
import com.itachi.agent.voice.VoiceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(
    val isUser: Boolean,
    val text: String,
    val stepInfo: String? = null
)

class AgentOrchestrator(
    private val context: Context,
    private val keystore: KeystoreManager,
    private val memory: MemoryManager,
    private val voice: VoiceManager
) {
    private val gemini = GeminiClient()
    private val liveClient = GeminiLiveClient()
    private val liveAudio = LiveAudioManager()
    private val webTool = WebResearchTool()
    private val fileTool = FileAssistantTool(context)

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _status = MutableStateFlow("Ready")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isLiveActive = MutableStateFlow(false)
    val isLiveActive: StateFlow<Boolean> = _isLiveActive.asStateFlow()

    private var shouldStop = false
    private var liveVideoJob: Job? = null

    fun stop() {
        shouldStop = true
        _isRunning.value = false
        _status.value = "Stopped"
        ItachiAccessibilityService.instance?.hideCursor()
    }

    fun clearChat() {
        _messages.value = emptyList()
    }

    fun startLiveVoiceSession(scope: CoroutineScope) {
        val apiKey = keystore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            appendMessage(false, "Please set your Gemini API key in the Gear Menu (⚙) first.")
            return
        }
        if (_isLiveActive.value) return

        _isLiveActive.value = true
        _status.value = "Live: Connecting..."

        val memories = memory.getAll()
        val memoryBlock = if (memories.isEmpty()) "None" else memories.joinToString("\n- ", prefix = "- ")
        val systemPrompt = """
            You are ITACHI, a real-time voice-to-voice Android AI Agent.
            You understand both Bangla (বাংলা) and English seamlessly. Always reply in the user's spoken language.
            You receive live screen frames and can control the Android device using tools:
            tap, long_press, scroll, drag, type_text, press_back, press_home, open_app, web_research, read_file, write_file, save_memory, done.
            Execute tool calls immediately when asked to perform actions on the phone, then briefly confirm what you did.
            Authorized User Memory:
            $memoryBlock
        """.trimIndent()

        liveAudio.startPlayback()
        liveClient.connect(
            apiKey = apiKey,
            model = keystore.liveModel,
            voiceName = keystore.liveVoice,
            systemPrompt = systemPrompt,
            tools = gemini.buildToolDeclarations(),
            listener = object : GeminiLiveListener {
                override fun onReady() {
                    _status.value = "Live: Listening (বাংলা / English)"
                    liveAudio.startCapture(scope) { pcmChunk ->
                        liveClient.sendAudioChunk(pcmChunk)
                    }
                    liveVideoJob?.cancel()
                    liveVideoJob = scope.launch {
                        while (isActive && _isLiveActive.value) {
                            val b64 = ItachiAccessibilityService.instance?.captureScreenBase64()
                            if (!b64.isNullOrBlank()) {
                                liveClient.sendVideoFrame(b64)
                            }
                            delay(1500)
                        }
                    }
                }

                override fun onInputTranscript(text: String) {
                    appendMessage(true, text, "Live Voice")
                }

                override fun onOutputTranscript(text: String) {
                    appendMessage(false, text, "Itachi Live")
                }

                override fun onAudioData(pcm24kBytes: ByteArray) {
                    liveAudio.playPcm24k(pcm24kBytes)
                }

                override fun onToolCalls(calls: List<LiveToolCall>) {
                    scope.launch {
                        val svc = ItachiAccessibilityService.instance
                        val responses = mutableListOf<Triple<String, String, String>>()
                        for (call in calls) {
                            _status.value = "Live Action: ${call.name}"
                            val res = executeAction(call.name, call.args, svc)
                            responses.add(Triple(call.id, call.name, res))
                        }
                        delay(500)
                        val freshScreen = svc?.captureScreenBase64()
                        liveClient.sendToolResponses(responses, freshScreen)
                        _status.value = "Live: Listening"
                    }
                }

                override fun onInterrupted() {
                    liveAudio.flushPlayback()
                }

                override fun onTurnComplete() {
                    _status.value = "Live: Listening"
                }

                override fun onError(message: String) {
                    appendMessage(false, "Live Error: $message")
                    stopLiveVoiceSession()
                }

                override fun onClosed() {
                    stopLiveVoiceSession()
                }
            }
        )
    }

    fun stopLiveVoiceSession() {
        if (!_isLiveActive.value) return
        _isLiveActive.value = false
        liveVideoJob?.cancel()
        liveVideoJob = null
        liveAudio.stopAll()
        liveClient.disconnect()
        _status.value = "Ready"
        ItachiAccessibilityService.instance?.hideCursor()
    }

    suspend fun runTask(userPrompt: String) {
        val apiKey = keystore.getApiKey()
        if (apiKey.isNullOrBlank()) {
            appendMessage(false, "Please set your Gemini API key in the Gear Menu (⚙) first.")
            return
        }

        shouldStop = false
        _isRunning.value = true
        appendMessage(true, userPrompt)

        val history = JSONArray()
        history.put(JSONObject().apply {
            put("role", "user")
            put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
        })

        val memories = memory.getAll()
        val memoryBlock = if (memories.isEmpty()) "None" else memories.joinToString("\n- ", prefix = "- ")

        val systemPrompt = """
            You are ITACHI, a fast, helpful native Android AI Agent.
            You understand both Bangla (বাংলা) and English seamlessly. Reply in the user's language.
            You can see the user's Android screen (screenshot + UI tree) and control it using tools:
            tap, long_press, scroll, drag, type_text, press_back, press_home, open_app, web_research, read_file, write_file, save_memory, done.
            For multi-step tasks, perform one action at a time, observe the updated screen, and continue until complete.
            When finished, call `done` with a concise summary.
            Authorized User Memory:
            $memoryBlock
        """.trimIndent()

        try {
            val maxSteps = 15
            for (step in 1..maxSteps) {
                if (shouldStop) break
                _status.value = "Step $step/$maxSteps: Observing screen..."

                val svc = ItachiAccessibilityService.instance
                val screenshot = svc?.captureScreenBase64()
                val uiTree = svc?.dumpUiTree() ?: "AccessibilityService not enabled (screen control unavailable)."

                _status.value = "Step $step/$maxSteps: Thinking..."
                val resp = gemini.generateStep(
                    apiKey = apiKey,
                    model = keystore.selectedModel,
                    systemPrompt = systemPrompt,
                    conversationHistory = history,
                    screenshotBase64 = screenshot,
                    uiTreeSummary = uiTree
                )

                if (resp.error != null) {
                    appendMessage(false, "Error: ${resp.error}")
                    break
                }

                val action = resp.action
                if (action == null) {
                    val reply = resp.text ?: "Done."
                    appendMessage(false, reply)
                    if (keystore.voiceOutputEnabled) voice.speak(reply, keystore.voiceLanguage)
                    break
                }

                _status.value = "Step $step: ${action.name}"
                val toolResult = executeAction(action.name, action.args, svc)

                if (action.name == "done") {
                    val summary = action.args.optString("summary", "Task completed.")
                    appendMessage(false, summary, "Completed in $step step(s)")
                    if (keystore.voiceOutputEnabled) voice.speak(summary, keystore.voiceLanguage)
                    break
                }

                // Append model call & tool result to conversation history
                history.put(JSONObject().apply {
                    put("role", "model")
                    put("parts", JSONArray().put(JSONObject().apply {
                        put("functionCall", JSONObject().apply {
                            put("name", action.name)
                            put("args", action.args)
                        })
                    }))
                })
                history.put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().apply {
                        put("functionResponse", JSONObject().apply {
                            put("name", action.name)
                            put("response", JSONObject().put("result", toolResult))
                        })
                    }))
                })

                delay(700) // Allow UI to settle before next observation
            }
        } catch (_: CancellationException) {
            _status.value = "Cancelled"
        } finally {
            _isRunning.value = false
            _status.value = "Ready"
            ItachiAccessibilityService.instance?.hideCursor()
        }
    }

    private suspend fun executeAction(
        name: String,
        args: JSONObject,
        svc: ItachiAccessibilityService?
    ): String {
        return when (name) {
            "tap" -> {
                val x = args.optDouble("x", 0.0).toFloat()
                val y = args.optDouble("y", 0.0).toFloat()
                if (svc?.performTap(x, y) == true) "Tapped ($x, $y)" else "AccessibilityService not active"
            }
            "long_press" -> {
                val x = args.optDouble("x", 0.0).toFloat()
                val y = args.optDouble("y", 0.0).toFloat()
                if (svc?.performLongPress(x, y) == true) "Long pressed ($x, $y)" else "AccessibilityService not active"
            }
            "scroll", "drag" -> {
                val x1 = args.optDouble("x1", 500.0).toFloat()
                val y1 = args.optDouble("y1", 1200.0).toFloat()
                val x2 = args.optDouble("x2", 500.0).toFloat()
                val y2 = args.optDouble("y2", 400.0).toFloat()
                val dur = if (name == "drag") 600L else 350L
                if (svc?.performSwipe(x1, y1, x2, y2, dur) == true) "$name ($x1,$y1)->($x2,$y2)" else "AccessibilityService not active"
            }
            "type_text" -> {
                val text = args.optString("text", "")
                if (svc?.typeText(text) == true) "Typed text" else "No focused input field"
            }
            "press_back" -> if (svc?.pressBack() == true) "Pressed Back" else "Failed"
            "press_home" -> if (svc?.pressHome() == true) "Pressed Home" else "Failed"
            "open_app" -> openAppByName(args.optString("app_name", ""))
            "web_research" -> webTool.searchOrFetch(args.optString("query", ""))
            "read_file" -> fileTool.readFile(args.optString("filename", ""))
            "write_file" -> fileTool.writeFile(args.optString("filename", ""), args.optString("content", ""))
            "save_memory" -> {
                val fact = args.optString("fact", "")
                if (fact.isNotBlank()) memory.add(fact)
                "Saved to authorized memory: $fact"
            }
            "done" -> "Done"
            else -> "Unknown tool: $name"
        }
    }

    private fun openAppByName(appName: String): String {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().contains(appName, ignoreCase = true) ||
                it.activityInfo.packageName.contains(appName, ignoreCase = true)
        } ?: return "App '$appName' not found."

        val launch = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?: return "Cannot launch '${match.activityInfo.packageName}'."
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return "Opened ${match.loadLabel(pm)}"
    }

    private fun appendMessage(isUser: Boolean, text: String, stepInfo: String? = null) {
        _messages.value = _messages.value + ChatMessage(isUser, text, stepInfo)
    }
}
