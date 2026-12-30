package com.phonetrackpad.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val Accent = Color(0xFFE7F2FF)
private val AccentDim = Color(0xFF9BB9D2)
private val SurfaceDark = Color(0xFF091A2B)
private val SurfaceCard = Color(0xFF112B43)
private val OnDark = Color(0xFFF5F8FC)
private val Muted = Color(0xFF9CB2C6)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF102337),
    secondary = AccentDim,
    tertiary = Color(0xFFB8D5EC),
    background = SurfaceDark,
    surface = SurfaceCard,
    surfaceVariant = Color(0xFF1A3955),
    onBackground = OnDark,
    onSurface = OnDark,
    onSurfaceVariant = Muted,
    outline = Color(0xFF31516D),
    error = Color(0xFFFF6B6B)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF147A37),
    onPrimary = Color.White,
    secondary = Color(0xFF3B6C49),
    tertiary = Color(0xFF9B6A00),
    background = Color(0xFFF2F5EF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE2E9DF),
    onBackground = Color(0xFF101510),
    onSurface = Color(0xFF101510),
    onSurfaceVariant = Color(0xFF5F695D),
    outline = Color(0xFFC5CEC2)
)

@Composable
fun PhoneTrackpadTheme(
    darkTheme: Boolean = true, // dark-first
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme || isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = Typography,
        shapes = Shapes(
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp)
        ),
        content = content
    )
}
