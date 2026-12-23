package com.c17.window.workshop.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import com.c17.window.workshop.ui.component.LocalBlurEnabled
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController

@Composable
internal fun WorkshopTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = themeConfig.resolveIsDark(systemDark)
    val colorSchemeMode = when {
        !themeConfig.useMonet && themeConfig.colorMode == ThemeColorMode.Light -> ColorSchemeMode.Light
        !themeConfig.useMonet && themeConfig.colorMode == ThemeColorMode.Dark -> ColorSchemeMode.Dark
        !themeConfig.useMonet -> ColorSchemeMode.System
        themeConfig.colorMode == ThemeColorMode.Light -> ColorSchemeMode.MonetLight
        themeConfig.colorMode == ThemeColorMode.Dark -> ColorSchemeMode.MonetDark
        else -> ColorSchemeMode.MonetSystem
    }
    val controller = remember(
        colorSchemeMode,
        themeConfig.accentColor,
        themeConfig.paletteStyle,
        isDark,
    ) {
        ThemeController(
            colorSchemeMode = colorSchemeMode,
            keyColor = themeConfig.accentColor.seedColor,
            colorSpec = ThemeColorSpec.Spec2025,
            paletteStyle = themeConfig.paletteStyle,
            isDark = isDark,
        )
    }
    val rawColors = controller.currentColors()
    val themedColors = remember(rawColors, isDark, themeConfig.useMonet, themeConfig.pureBlack) {
        if (!themeConfig.useMonet) {
            val mist = if (isDark) MistDarkColors else MistLightColors
            rawColors.copy(
                primary = mist.accent,
                onPrimary = Color.White,
                primaryContainer = mist.accentSoft,
                onPrimaryContainer = mist.text,
                secondary = mist.accent,
                secondaryContainer = mist.accentSoft,
                onSecondaryContainer = mist.accent,
                background = mist.background,
                onBackground = mist.text,
                onBackgroundVariant = mist.subText,
                surface = mist.card,
                onSurface = mist.text,
                surfaceVariant = mist.backgroundAlt,
                onSurfaceVariantSummary = mist.subText,
                onSurfaceSecondary = mist.subText,
                surfaceContainer = mist.card,
                onSurfaceContainer = mist.text,
                surfaceContainerHigh = mist.card,
                onSurfaceContainerHigh = mist.text,
                surfaceContainerHighest = mist.card,
                onSurfaceContainerHighest = mist.text,
                outline = mist.cardBorder,
                dividerLine = mist.divider,
                disabledOnSecondaryVariant = mist.subText.copy(alpha = 0.5f),
            )
        } else if (themeConfig.pureBlack && isDark) {
            rawColors.copy(background = Color.Black, surface = Color.Black)
        } else {
            rawColors
        }
    }
    val mist = if (isDark) MistDarkColors else MistLightColors

    MiuixTheme(colors = themedColors) {
        val currentDensity = LocalDensity.current
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val containerSize = IntSize(constraints.maxWidth, constraints.maxHeight)
            CompositionLocalProvider(
                LocalAppDarkMode provides isDark,
                LocalAppMonetEnabled provides themeConfig.useMonet,
                LocalBlurEnabled provides themeConfig.blurEnabled,
                LocalContainerSize provides containerSize,
                LocalPlatformDensity provides currentDensity,
                LocalContentColor provides MiuixTheme.colorScheme.onBackground,
                LocalMistColors provides mist,
            ) {
                content()
            }
        }
    }
}
