package com.webstudio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Palet dari PRD bagian 7.2. */
object WsColor {
    val Background = Color(0xFF080B12)
    val Secondary = Color(0xFF0D1320)
    val Panel = Color(0xFF111827)
    val Border = Color(0xFF263247)
    val Accent = Color(0xFF168BFF)
    val Violet = Color(0xFF795BFF)
    val Success = Color(0xFF19D68C)
    val Warning = Color(0xFFF5B942)
    val Error = Color(0xFFFF465C)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
}

private val WebStudioScheme = darkColorScheme(
    primary = WsColor.Accent,
    secondary = WsColor.Violet,
    background = WsColor.Background,
    surface = WsColor.Panel,
    surfaceVariant = WsColor.Secondary,
    outline = WsColor.Border,
    onPrimary = Color.White,
    onBackground = WsColor.TextPrimary,
    onSurface = WsColor.TextPrimary,
    onSurfaceVariant = WsColor.TextSecondary,
    error = WsColor.Error,
)

@Composable
fun WebStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = WebStudioScheme, content = content)
}
