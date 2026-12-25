package com.itachi.agent

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.itachi.agent.agent.AgentOrchestrator
import com.itachi.agent.security.KeystoreManager
import com.itachi.agent.tools.MemoryManager
import com.itachi.agent.ui.ItachiHomeScreen
import com.itachi.agent.ui.theme.ItachiTheme
import com.itachi.agent.voice.VoiceManager

class MainActivity : ComponentActivity() {
    private lateinit var keystore: KeystoreManager
    private lateinit var memory: MemoryManager
    private lateinit var voice: VoiceManager
    private lateinit var orchestrator: AgentOrchestrator

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        keystore = KeystoreManager(this)
        memory = MemoryManager(this)
        voice = VoiceManager(this)
        orchestrator = AgentOrchestrator(this, keystore, memory, voice)

        setContent {
            ItachiTheme {
                ItachiHomeScreen(
                    orchestrator = orchestrator,
                    keystore = keystore,
                    memory = memory,
                    voice = voice,
                    onRequestMicPermission = {
                        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                            != PackageManager.PERMISSION_GRANTED
                        ) {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        voice.destroy()
    }
}
