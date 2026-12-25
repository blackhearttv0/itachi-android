package com.itachi.agent.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ObsidianBg = Color(0xFF0B0D12)
val GlassSurface = Color(0xFF151923)
val GlassBorder = Color(0xFF262C3D)
val RoamiesCyan = Color(0xFF78FFE2)
val ItachiCrimson = Color(0xFFFF3B30)
val TextPrimary = Color(0xFFF3F5F9)
val TextSecondary = Color(0xFF9AA4B8)

private val ItachiColorScheme = darkColorScheme(
    primary = RoamiesCyan,
    secondary = ItachiCrimson,
    background = ObsidianBg,
    surface = GlassSurface,
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

@Composable
fun ItachiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ItachiColorScheme,
        content = content
    )
}
