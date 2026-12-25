package com.itachi.agent.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itachi.agent.agent.AgentOrchestrator
import com.itachi.agent.security.KeystoreManager
import com.itachi.agent.tools.MemoryManager
import com.itachi.agent.ui.theme.*
import com.itachi.agent.voice.VoiceManager
import kotlinx.coroutines.launch

@Composable
fun ItachiHomeScreen(
    orchestrator: AgentOrchestrator,
    keystore: KeystoreManager,
    memory: MemoryManager,
    voice: VoiceManager,
    onRequestMicPermission: () -> Unit
) {
    val messages by orchestrator.messages.collectAsState()
    val status by orchestrator.status.collectAsState()
    val isRunning by orchestrator.isRunning.collectAsState()
    val scope = rememberCoroutineScope()

    var inputText by remember { mutableStateOf("") }
    var showGearMenu by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }

    val dotColor by animateColorAsState(
        targetValue = if (isRunning) ItachiCrimson else RoamiesCyan,
        label = "statusDot"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .systemBarsPadding()
            .padding(16.dp)
    ) {
        // Roamies-style Top Capsule Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(GlassSurface)
                .border(1.dp, GlassBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column {
                    Text("ITACHI", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                    Text(status, fontSize = 11.sp, color = TextSecondary)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    keystore.selectedModel.removePrefix("gemini-"),
                    fontSize = 11.sp,
                    color = RoamiesCyan,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                IconButton(onClick = { showGearMenu = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = "Gear Menu", tint = TextPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Quick Actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val quickPrompts = listOf(
                "Screen Help" to "What is on my screen right now? Explain briefly.",
                "Web Research" to "Search the web for the latest Android AI news.",
                "File Assist" to "Create a note named 'todo.txt' in my workspace.",
                "বাংলা" to "আমার স্ক্রিনে কী আছে বাংলায় বলো।"
            )
            quickPrompts.forEach { (label, prompt) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassSurface)
                        .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
                        .clickable {
                            if (!isRunning) scope.launch { orchestrator.runTask(prompt) }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(label, fontSize = 12.sp, color = TextPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Chat / Activity Feed
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("ITACHI AI", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = RoamiesCyan)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Ask anything in বাংলা or English.\nTap ⚙ to add your Gemini API key.",
                                fontSize = 13.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
            items(messages) { msg ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (msg.isUser) RoamiesCyan.copy(alpha = 0.16f) else GlassSurface)
                            .border(
                                1.dp,
                                if (msg.isUser) RoamiesCyan.copy(alpha = 0.4f) else GlassBorder,
                                RoundedCornerShape(16.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Column {
                            Text(msg.text, fontSize = 14.sp, color = TextPrimary)
                            if (msg.stepInfo != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(msg.stepInfo, fontSize = 10.sp, color = RoamiesCyan)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bottom Input Capsule
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(GlassSurface)
                .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("Ask Itachi (বাংলা / English)...", color = TextSecondary, fontSize = 14.sp) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f),
                maxLines = 3
            )

            IconButton(onClick = {
                onRequestMicPermission()
                isListening = true
                voice.startListening(
                    lang = keystore.voiceLanguage,
                    onResult = { spoken ->
                        isListening = false
                        inputText = spoken
                    },
                    onError = { isListening = false }
                )
            }) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Voice",
                    tint = if (isListening) ItachiCrimson else RoamiesCyan
                )
            }

            IconButton(onClick = {
                if (isRunning) {
                    orchestrator.stop()
                } else if (inputText.isNotBlank()) {
                    val prompt = inputText
                    inputText = ""
                    scope.launch { orchestrator.runTask(prompt) }
                }
            }) {
                Icon(
                    if (isRunning) Icons.Default.Stop else Icons.Default.Send,
                    contentDescription = if (isRunning) "Stop" else "Send",
                    tint = if (isRunning) ItachiCrimson else RoamiesCyan
                )
            }
        }
    }

    if (showGearMenu) {
        GearMenuSheet(
            keystore = keystore,
            memory = memory,
            onDismiss = { showGearMenu = false }
        )
    }
}
