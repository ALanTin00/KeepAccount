package com.example.keepaccount.ui.theme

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
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80,
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40,
)

private val FixedToolColorScheme = lightColorScheme(
    primary = Color(0xFF40BF78),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6F6EE),
    onPrimaryContainer = Color(0xFF155D38),
    secondary = Color(0xFF238460),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F4EF),
    onSecondaryContainer = Color(0xFF155D38),
    tertiary = Color(0xFF4E6F62),
    onTertiary = Color.White,
    background = Color(0xFFF3F4F3),
    onBackground = Color(0xFF202423),
    surface = Color.White,
    onSurface = Color(0xFF202423),
    surfaceVariant = Color(0xFFF3F4F3),
    onSurfaceVariant = Color(0xFF707772),
    outline = Color(0xFFD4D9D6),
    outlineVariant = Color(0xFFE9E9E9),
    error = Color(0xFFE95B5B),
    onError = Color.White,
    errorContainer = Color(0xFFFFEBEE),
    onErrorContainer = Color(0xFF8A1C1C),
    inverseSurface = Color(0xFF2B2F2D),
    inverseOnSurface = Color(0xFFF5F7F6),
    scrim = Color.Black,
)

@Composable
fun KeepAccountTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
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
        content = content,
    )
}

@Composable
fun KeepAccountToolTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FixedToolColorScheme,
        typography = Typography,
        content = content,
    )
}