package com.ussdninja

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Ink = Color(0xFF0D0E12)
val Panel = Color(0xFF171921)
val Lime = Color(0xFFC6FF3D)
val Pink = Color(0xFFFF4D8D)
val Cyan = Color(0xFF38E1FF)
val Amber = Color(0xFFFFC53D)
val Muted = Color(0xFFA9AFC0)

private val scheme = darkColorScheme(
    primary = Lime, onPrimary = Ink,
    secondary = Pink, onSecondary = Color.White,
    tertiary = Cyan, onTertiary = Ink,
    background = Ink, onBackground = Color(0xFFF2F3F7),
    surface = Panel, onSurface = Color(0xFFF2F3F7),
    surfaceVariant = Color(0xFF22252F), onSurfaceVariant = Muted,
    error = Color(0xFFFF5C5C), outline = Color(0xFF3A3F4F)
)

@Composable
fun NinjaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = scheme,
        shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp)),
        content = content
    )
}
