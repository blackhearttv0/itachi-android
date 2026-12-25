package com.itachi.agent.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.itachi.agent.R

val ObsidianBg = Color(0xFF05080F)
val GlassSurface = Color(0xFF0D1422)
val GlassBorder = Color(0xFF1D3452)
val RoamiesCyan = Color(0xFF38E8FF)
val ItachiCrimson = Color(0xFFFF3B30)
val TextPrimary = Color(0xFFF3F5F9)
val TextSecondary = Color(0xFF8AA2C0)

val OxaniumFont = FontFamily(Font(R.font.oxanium))
val AnekFont = FontFamily(Font(R.font.anek))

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
