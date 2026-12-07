package com.projectarena.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object ArenaColors {
    val DeepBgTop = Color(0xFF060A14)
    val DeepBgMid = Color(0xFF0A1426)
    val DeepBgBottom = Color(0xFF070C17)
    val CyanGlow = Color(0xFF56DCFF)
    val VioletGlow = Color(0xFF9F7BFF)
    val EmeraldWin = Color(0xFF3BE4A8)
    val RoseAlert = Color(0xFFFF5E7E)
    val AmberWarn = Color(0xFFFFC157)
    val TextPrimary = Color(0xFFF3F7FF)
    val TextSecondary = Color(0xFFA2B3CC)
    val TextMuted = Color(0xFF6B7D99)
}

private val ArenaDarkScheme = darkColorScheme(
    primary = ArenaColors.CyanGlow,
    secondary = ArenaColors.VioletGlow,
    background = ArenaColors.DeepBgTop,
    surface = Color(0xFF0E182B),
    onPrimary = Color(0xFF04131C),
    onBackground = ArenaColors.TextPrimary,
    onSurface = ArenaColors.TextPrimary
)

@Composable
fun ProjectArenaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ArenaDarkScheme, content = content)
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    accentColor: Color = ArenaColors.CyanGlow,
    highlightBorder: Boolean = false,
    contentPadding: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (highlightBorder) 0.16f else 0.11f),
            accentColor.copy(alpha = if (highlightBorder) 0.12f else 0.04f),
            Color.White.copy(alpha = 0.03f)
        )
    )
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            if (highlightBorder) accentColor.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.34f),
            Color.White.copy(alpha = 0.10f),
            accentColor.copy(alpha = if (highlightBorder) 0.35f else 0.14f)
        )
    )
    val clickableModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Box(
        modifier = modifier
            .clip(shape)
            .background(surfaceBrush)
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .then(clickableModifier)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    accentColor: Color = ArenaColors.CyanGlow,
    selected: Boolean = false,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(50)
    val fillBrush = Brush.verticalGradient(
        colors = if (selected) {
            listOf(accentColor.copy(alpha = 0.38f), accentColor.copy(alpha = 0.18f))
        } else {
            listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.04f))
        }
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (selected) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.08f)
        )
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .clickable(onClick = onClick),
        content = content
    )
}
