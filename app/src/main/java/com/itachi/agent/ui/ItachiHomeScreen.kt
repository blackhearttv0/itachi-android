package com.itachi.agent.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itachi.agent.agent.AgentOrchestrator
import com.itachi.agent.security.KeystoreManager
import com.itachi.agent.tools.MemoryManager
import com.itachi.agent.ui.theme.*
import com.itachi.agent.voice.VoiceManager
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class BlobParticle(
    val theta: Float,
    val phi: Float,
    val speed: Float,
    val radiusFactor: Float,
    val size: Float,
    val colorIndex: Int
)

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
    val isLiveActive by orchestrator.isLiveActive.collectAsState()
    val scope = rememberCoroutineScope()

    var inputText by remember { mutableStateOf("") }
    var showGearMenu by remember { mutableStateOf(false) }

    // 400 Particles for the Apple-style Intelligence Blob
    val particles = remember {
        val rng = Random(42)
        List(400) {
            BlobParticle(
                theta = rng.nextFloat() * (2f * PI.toFloat()),
                phi = rng.nextFloat() * PI.toFloat(),
                speed = 0.4f + rng.nextFloat() * 0.9f,
                radiusFactor = 0.55f + rng.nextFloat() * 0.45f,
                size = 1.6f + rng.nextFloat() * 2.6f,
                colorIndex = rng.nextInt(3)
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "blobAnim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(if (isLiveActive) 4500 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    val activeColor by animateColorAsState(
        targetValue = if (isLiveActive || isRunning) Color(0xFFFF375F) else Color(0xFF5AC8FA),
        label = "activeColor"
    )

    val appleBg = Color(0xFF000000)
    val appleCard = Color(0xFF1C1C1E)
    val appleBorder = Color(0xFF2C2C2E)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(appleBg)
            .systemBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Apple-style Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(appleCard)
                .border(0.5.dp, appleBorder, RoundedCornerShape(24.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(activeColor)
                )
                Text(
                    "ITACHI",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = Color.White
                )
            }
            Text(
                status,
                fontSize = 12.sp,
                color = Color(0xFF8E8E93)
            )
            IconButton(onClick = { showGearMenu = true }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 400-Particle Animated Blob
        Box(
            modifier = Modifier
                .size(210.dp)
                .clickable {
                    onRequestMicPermission()
                    if (isLiveActive) orchestrator.stopLiveVoiceSession()
                    else orchestrator.startLiveVoiceSession(scope)
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val baseR = size.minDimension * if (isLiveActive || isRunning) 0.40f else 0.34f

                val palette = if (isLiveActive || isRunning) {
                    listOf(Color(0xFFFF375F), Color(0xFFBF5AF2), Color(0xFF5AC8FA))
                } else {
                    listOf(Color(0xFF5AC8FA), Color(0xFF0A84FF), Color(0xFFBF5AF2))
                }

                for (p in particles) {
                    val t = p.theta + phase * p.speed
                    val ph = p.phi + sin(phase + p.theta) * 0.35f
                    val r = baseR * p.radiusFactor * (1f + 0.08f * sin(phase * 2f + p.phi))
                    val x = cx + r * sin(ph) * cos(t)
                    val y = cy + r * cos(ph)
                    val alpha = (0.45f + 0.55f * ((sin(ph) * sin(t) + 1f) / 2f)).coerceIn(0.2f, 1f)
                    drawCircle(
                        color = palette[p.colorIndex].copy(alpha = alpha),
                        radius = p.size,
                        center = Offset(x, y)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Mic Button directly below the 400-particle blob
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = if (isLiveActive) {
                            listOf(Color(0xFFFF375F), Color(0xFFFF453A))
                        } else {
                            listOf(Color(0xFF0A84FF), Color(0xFF5AC8FA))
                        }
                    )
                )
                .clickable {
                    onRequestMicPermission()
                    if (isLiveActive) orchestrator.stopLiveVoiceSession()
                    else orchestrator.startLiveVoiceSession(scope)
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isLiveActive) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = "Voice-to-Voice Mic",
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Chat Feed
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Tap the Mic for Live Voice-to-Voice or type below",
                            fontSize = 13.sp,
                            color = Color(0xFF8E8E93)
                        )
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
                            .widthIn(max = 290.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (msg.isUser) Color(0xFF0A84FF) else appleCard)
                            .border(
                                0.5.dp,
                                if (msg.isUser) Color.Transparent else appleBorder,
                                RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Column {
                            Text(msg.text, fontSize = 14.sp, color = Color.White)
                            if (msg.stepInfo != null) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(msg.stepInfo, fontSize = 10.sp, color = Color(0xFF5AC8FA))
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Apple-style Chat Typing Bar at the bottom
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(appleCard)
                .border(0.5.dp, appleBorder, RoundedCornerShape(26.dp))
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        "Message ITACHI (বাংলা / English)...",
                        color = Color(0xFF8E8E93),
                        fontSize = 14.sp
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier.weight(1f),
                maxLines = 3
            )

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
                    if (isRunning) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                    contentDescription = if (isRunning) "Stop" else "Send",
                    tint = if (isRunning) Color(0xFFFF375F) else Color(0xFF0A84FF)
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
