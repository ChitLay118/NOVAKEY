package com.novanex.novakey.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val NovaDarkColorScheme = darkColorScheme(
    primary = NovaCyan,
    onPrimary = Color(0xFF002026),
    primaryContainer = Color(0xFF0E3A4A),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = NovaIndigo,
    onSecondary = Color(0xFF0E1238),
    secondaryContainer = Color(0xFF282F63),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = NovaViolet,
    onTertiary = Color.White,
    background = NovaObsidian,
    onBackground = NovaDarkText,
    surface = NovaObsidianSurface,
    onSurface = NovaDarkText,
    surfaceVariant = NovaObsidianContainer,
    onSurfaceVariant = NovaDarkMuted,
    outline = Color(0xFF334155),
    error = NovaRose,
    onError = Color.White
)

private val NovaLightColorScheme = lightColorScheme(
    primary = NovaLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFFAFE),
    onPrimaryContainer = Color(0xFF083344),
    secondary = NovaLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = NovaViolet,
    onTertiary = Color.White,
    background = NovaLightBackground,
    onBackground = NovaLightText,
    surface = NovaLightSurface,
    onSurface = NovaLightText,
    surfaceVariant = NovaLightContainer,
    onSurfaceVariant = NovaLightMuted,
    outline = Color(0xFFCBD5E1),
    error = NovaRose,
    onError = Color.White
)

val NovaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun NovaKeyAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> NovaDarkColorScheme
        else -> NovaLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = NovaShapes,
        content = content
    )
}
