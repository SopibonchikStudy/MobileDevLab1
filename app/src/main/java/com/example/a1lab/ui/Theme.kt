package com.example.a1lab.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import android.content.res.Configuration
import com.example.a1lab.domain.AppSettings
import com.example.a1lab.domain.LanguageMode
import com.example.a1lab.domain.ThemeMode
import java.util.Locale

private val LightColors = lightColorScheme(
    primary = Color(0xFF28624F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E9E0),
    onPrimaryContainer = Color(0xFF0C281F),
    secondary = Color(0xFF477663),
    background = Color.White,
    surface = Color.White,
    surfaceVariant = Color(0xFFF0F7F3),
    surfaceTint = Color(0xFF28624F),
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFE8F0EB),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFDFC),
    surfaceContainer = Color(0xFFF7FBF9),
    surfaceContainerHigh = Color(0xFFF2F8F5),
    surfaceContainerHighest = Color(0xFFECF5F0),
    outline = Color(0xFFB8C9C0),
    outlineVariant = Color(0xFFDCEAE3),
    error = Color(0xFF9D2C26),
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD0B7),
    primaryContainer = Color(0xFF214438),
    background = Color(0xFF151815),
    surface = Color(0xFF202420),
    surfaceVariant = Color(0xFF2A302B),
    outline = Color(0xFF4A524C)
)

@Composable
fun PunchlineTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val base = Typography()
    val scale = settings.fontScale
    LocalizedContent(settings.language) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = base.copy(
                displayLarge = base.displayLarge.scaled(scale),
                displayMedium = base.displayMedium.scaled(scale),
                displaySmall = base.displaySmall.scaled(scale),
                headlineLarge = base.headlineLarge.scaled(scale),
                headlineMedium = base.headlineMedium.scaled(scale),
                headlineSmall = base.headlineSmall.scaled(scale),
                titleLarge = base.titleLarge.scaled(scale),
                titleMedium = base.titleMedium.scaled(scale),
                titleSmall = base.titleSmall.scaled(scale),
                bodyLarge = base.bodyLarge.scaled(scale),
                bodyMedium = base.bodyMedium.scaled(scale),
                bodySmall = base.bodySmall.scaled(scale),
                labelLarge = base.labelLarge.scaled(scale),
                labelMedium = base.labelMedium.scaled(scale),
                labelSmall = base.labelSmall.scaled(scale)
            ),
            content = content
        )
    }
}

@Composable
private fun LocalizedContent(language: LanguageMode, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = when (language) {
        LanguageMode.SYSTEM -> null
        LanguageMode.RU -> Locale.forLanguageTag("ru")
        LanguageMode.EN -> Locale.forLanguageTag("en")
    }
    if (locale == null) {
        content()
    } else {
        val localized = remember(context, configuration, locale) {
            context.createConfigurationContext(Configuration(configuration).apply { setLocale(locale) })
        }
        CompositionLocalProvider(
            LocalContext provides localized,
            LocalConfiguration provides localized.resources.configuration,
            content = content
        )
    }
}

private fun TextStyle.scaled(scale: Float) = copy(
    fontSize = fontSize.scaled(scale),
    lineHeight = lineHeight.scaled(scale)
)

private fun TextUnit.scaled(scale: Float) = if (isSp) (value * scale).sp else this
