package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = SamElectricGreen,
    secondary = SamLightGreen,
    tertiary = SamNeonGreen,
    background = SamBlackBg,
    surface = SamBlackBg,
    surfaceVariant = SamDarkCardBg,
    onBackground = Color(0xFFF3F3F5),
    onSurface = Color(0xFFF3F3F5),
    onSurfaceVariant = Color(0xFFA0A0A5),
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    outline = SamBorder,
    primaryContainer = SamDarkCardBg,
    onPrimaryContainer = Color.White,
    secondaryContainer = SamDarkCardBg,
    onSecondaryContainer = SamElectricGreen,
    tertiaryContainer = SamDarkCardBg,
    onTertiaryContainer = SamNeonGreen
)

private val LightColorScheme = darkColorScheme(
    primary = SamElectricGreen,
    secondary = SamLightGreen,
    tertiary = SamNeonGreen,
    background = SamBlackBg,
    surface = SamBlackBg,
    surfaceVariant = SamDarkCardBg,
    onBackground = Color(0xFFF3F3F5),
    onSurface = Color(0xFFF3F3F5),
    onSurfaceVariant = Color(0xFFA0A0A5),
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    outline = SamBorder,
    primaryContainer = SamDarkCardBg,
    onPrimaryContainer = Color.White,
    secondaryContainer = SamDarkCardBg,
    onSecondaryContainer = SamElectricGreen,
    tertiaryContainer = SamDarkCardBg,
    onTertiaryContainer = SamNeonGreen
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Keep dynamicColor false by default to enforce our premium customized athletic theme
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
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
        content = content
    )
}
