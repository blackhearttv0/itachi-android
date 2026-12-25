package com.itachi.agent.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itachi.agent.R
import com.itachi.agent.agent.AgentOrchestrator
import com.itachi.agent.security.KeystoreManager
import com.itachi.agent.tools.MemoryManager
import com.itachi.agent.ui.theme.*
import com.itachi.agent.voice.VoiceManager
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    val timeStr = remember {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
    }

    val coreColor by animateColorAsState(
        targetValue = if (isLiveActive || isRunning) ItachiCrimson else RoamiesCyan,
        label = "coreColor"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "hudSpin")
    val outerAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isLiveActive) 4000 else 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outerAngle"
    )
    val innerAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isLiveActive) 3000 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "innerAngle"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .systemBarsPadding()
            .padding(14.dp)
    ) {
        // Top HUD Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(GlassSurface)
                .border(1.dp, GlassBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(coreColor)
                )
                Column {
                    Text(
                        "ITACHI",
                        fontFamily = OxaniumFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                    Text(status, fontFamily = AnekFont, fontSize = 11.sp, color = TextSecondary)
                }
            }

            Text(
                timeStr,
                fontFamily = OxaniumFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = RoamiesCyan
            )

            IconButton(onClick = { showGearMenu = true }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Settings, contentDescription = "Gear Menu", tint = TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Center HUD Core (Tap to toggle Live Voice-to-Voice)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clickable {
                    onRequestMicPermission()
                    if (isLiveActive) {
                        orchestrator.stopLiveVoiceSession()
                    } else {
                        orchestrator.startLiveVoiceSession(scope)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(150.dp)) {
                val strokeOuter = Stroke(width = 4f, cap = StrokeCap.Round)
                val strokeInner = Stroke(width = 3f, cap = StrokeCap.Round)
                rotate(outerAngle) {
                    drawArc(
                        color = coreColor.copy(alpha = 0.8f),
                        startAngle = 0f,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = strokeOuter
                    )
                    drawArc(
                        color = coreColor.copy(alpha = 0.8f),
                        startAngle = 180f,
                        sweepAngle = 110f,
                        useCenter = false,
                        style = strokeOuter
                    )
                }
                rotate(innerAngle) {
                    drawArc(
                        color = RoamiesCyan.copy(alpha = 0.5f),
                        startAngle = 45f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(18f, 18f),
                        size = size.copy(width = size.width - 36f, height = size.height - 36f),
                        style = strokeInner
                    )
                    drawArc(
                        color = ItachiCrimson.copy(alpha = 0.6f),
                        startAngle = 225f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(18f, 18f),
                        size = size.copy(width = size.width - 36f, height = size.height - 36f),
                        style = strokeInner
                    )
                }
            }

            Image(
                painter = painterResource(id = R.drawable.ic_itachi_logo),
                contentDescription = "ITACHI Core",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .border(2.dp, coreColor, CircleShape)
            )
        }

        // Quick HUD Dock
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
                        .clip(RoundedCornerShape(14.dp))
                        .background(GlassSurface)
                        .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            if (!isRunning) scope.launch { orchestrator.runTask(prompt) }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(label, fontFamily = AnekFont, fontSize = 12.sp, color = TextPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Chat / Activity Feed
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
                            .padding(top = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Tap the ITACHI Core or Mic for Live Voice-to-Voice (বাংলা / English)",
                            fontFamily = AnekFont,
                            fontSize = 12.sp,
                            color = TextSecondary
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
                            .widthIn(max = 300.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (msg.isUser) RoamiesCyan.copy(alpha = 0.14f) else GlassSurface)
                            .border(
                                1.dp,
                                if (msg.isUser) RoamiesCyan.copy(alpha = 0.45f) else GlassBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(11.dp)
                    ) {
                        Column {
                            Text(msg.text, fontFamily = AnekFont, fontSize = 14.sp, color = TextPrimary)
                            if (msg.stepInfo != null) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(msg.stepInfo, fontFamily = OxaniumFont, fontSize = 10.sp, color = RoamiesCyan)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bottom Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(GlassSurface)
                .border(1.dp, GlassBorder, RoundedCornerShape(22.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        "Ask Itachi (বাংলা / English)...",
                        fontFamily = AnekFont,
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f),
                maxLines = 3
            )

            IconButton(onClick = {
                onRequestMicPermission()
                if (isLiveActive) {
                    orchestrator.stopLiveVoiceSession()
                } else {
                    orchestrator.startLiveVoiceSession(scope)
                }
            }) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Live Voice-to-Voice",
                    tint = if (isLiveActive) ItachiCrimson else RoamiesCyan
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
                    if (isRunning) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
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
