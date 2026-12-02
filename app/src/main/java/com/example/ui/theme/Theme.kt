package com.example.ui.theme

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

private val DarkColorScheme = darkColorScheme(
    primary = DarkBlueAccent,
    onPrimary = NavyPrimaryDark,
    primaryContainer = NavyPrimary,
    onPrimaryContainer = Color(0xFFD6E4F7),
    secondary = DarkGoldAccent,
    onSecondary = Color(0xFF2B1D00),
    secondaryContainer = Color(0xFF4D3506),
    onSecondaryContainer = AntiqueGoldContainer,
    tertiary = Color(0xFFE58C8C),
    onTertiary = Color(0xFF4D0E0E),
    background = DarkBackground,
    onBackground = Color(0xFFECEAE4),
    surface = DarkSurface,
    onSurface = Color(0xFFECEAE4),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFB5BAC2),
    outline = Color(0xFF3E4856)
)

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7F5),
    onPrimaryContainer = NavyPrimaryDark,
    secondary = AntiqueGold,
    onSecondary = Color.White,
    secondaryContainer = AntiqueGoldContainer,
    onSecondaryContainer = OnAntiqueGoldContainer,
    tertiary = CrimsonSeal,
    onTertiary = Color.White,
    tertiaryContainer = CrimsonSealContainer,
    onTertiaryContainer = OnCrimsonSealContainer,
    background = ParchmentBackground,
    onBackground = InkOnSurface,
    surface = ParchmentSurface,
    onSurface = InkOnSurface,
    surfaceVariant = ParchmentSurfaceVariant,
    onSurfaceVariant = InkOnSurfaceVariant,
    outline = ParchmentOutline
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun VivahRegisterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
