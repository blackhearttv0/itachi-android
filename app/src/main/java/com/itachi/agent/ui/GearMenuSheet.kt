package com.itachi.agent.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itachi.agent.accessibility.ItachiAccessibilityService
import com.itachi.agent.security.KeystoreManager
import com.itachi.agent.tools.MemoryManager
import com.itachi.agent.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GearMenuSheet(
    keystore: KeystoreManager,
    memory: MemoryManager,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var apiKeyInput by remember { mutableStateOf(keystore.getApiKey().orEmpty()) }
    var selectedModel by remember { mutableStateOf(keystore.selectedModel) }
    var voiceLang by remember { mutableStateOf(keystore.voiceLanguage) }
    var voiceOutput by remember { mutableStateOf(keystore.voiceOutputEnabled) }
    var memories by remember { mutableStateOf(memory.getAll()) }
    val isA11yEnabled = ItachiAccessibilityService.isRunning()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = GlassSurface,
        contentColor = TextPrimary
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    "ITACHI Gear Menu",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = RoamiesCyan
                )
            }

            // 1. Gemini API Key (Keystore Encrypted)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gemini API Key (Keystore Encrypted)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { apiKeyInput = it },
                        placeholder = { Text("AIza...") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { keystore.saveApiKey(apiKeyInput) },
                            colors = ButtonDefaults.buttonColors(containerColor = RoamiesCyan, contentColor = ObsidianBg)
                        ) {
                            Text("Save Key")
                        }
                        OutlinedButton(onClick = {
                            apiKeyInput = ""
                            keystore.saveApiKey("")
                        }) {
                            Text("Clear")
                        }
                    }
                }
            }

            // 2. Model Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gemini Model", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    val models = listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        models.forEach { m ->
                            FilterChip(
                                selected = selectedModel == m,
                                onClick = {
                                    selectedModel = m
                                    keystore.selectedModel = m
                                },
                                label = { Text(m.removePrefix("gemini-"), fontSize = 12.sp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Live Voice Model (Hydrogen)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    var selectedLive by remember { mutableStateOf(keystore.liveModel) }
                    val liveModels = listOf(
                        "gemini-2.5-flash-native-audio-preview-12-2025" to "Hydrogen (2.5 Native Audio)",
                        "gemini-2.0-flash-live-001" to "2.0 Flash Live"
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        liveModels.forEach { (id, label) ->
                            FilterChip(
                                selected = selectedLive == id,
                                onClick = {
                                    selectedLive = id
                                    keystore.liveModel = id
                                },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("AI Voice (Live)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    var selectedVoice by remember { mutableStateOf(keystore.liveVoice) }
                    val voices = listOf("Aoede", "Kore", "Puck", "Charon", "Fenrir", "Zephyr")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        voices.take(3).forEach { v ->
                            FilterChip(
                                selected = selectedVoice == v,
                                onClick = {
                                    selectedVoice = v
                                    keystore.liveVoice = v
                                },
                                label = { Text(v, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        voices.drop(3).forEach { v ->
                            FilterChip(
                                selected = selectedVoice == v,
                                onClick = {
                                    selectedVoice = v
                                    keystore.liveVoice = v
                                },
                                label = { Text(v, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }

            // 3. Voice & Language
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Voice Language (বাংলা / English)", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    val langs = listOf("auto" to "Auto", "bn-BD" to "বাংলা", "en-US" to "English")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        langs.forEach { (code, label) ->
                            FilterChip(
                                selected = voiceLang == code,
                                onClick = {
                                    voiceLang = code
                                    keystore.voiceLanguage = code
                                },
                                label = { Text(label, fontSize = 12.sp) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Voice Output (TTS)", fontSize = 14.sp)
                        Switch(
                            checked = voiceOutput,
                            onCheckedChange = {
                                voiceOutput = it
                                keystore.voiceOutputEnabled = it
                            }
                        )
                    }
                }
            }

            // 4. Accessibility & Floating Cursor
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg)
                        .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Accessibility & Floating Cursor", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(
                            if (isA11yEnabled) "Active (Tap, Scroll, Drag, Screen)" else "Tap to enable in Android Settings",
                            color = if (isA11yEnabled) RoamiesCyan else ItachiCrimson,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            // 5. Authorized Memory
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Authorized Memory (${memories.size})", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (memories.isNotEmpty()) {
                        TextButton(onClick = {
                            memory.clear()
                            memories = emptyList()
                        }) {
                            Text("Clear All", color = ItachiCrimson, fontSize = 12.sp)
                        }
                    }
                }
            }

            itemsIndexed(memories) { idx, fact ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(fact, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        memory.removeAt(idx)
                        memories = memory.getAll()
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Forget", tint = TextSecondary)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
