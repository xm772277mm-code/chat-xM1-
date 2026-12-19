package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.ThemeConfig

private fun scaleStyle(style: TextStyle, factor: Float): TextStyle = style.copy(
    fontSize = style.fontSize * factor,
    lineHeight = style.lineHeight * factor
)

private fun scaledTypography(base: Typography, factor: Float): Typography {
    if (factor == 1.0f) return base
    return Typography(
        displaySmall = scaleStyle(base.displaySmall, factor),
        headlineMedium = scaleStyle(base.headlineMedium, factor),
        headlineSmall = scaleStyle(base.headlineSmall, factor),
        titleLarge = scaleStyle(base.titleLarge, factor),
        titleMedium = scaleStyle(base.titleMedium, factor),
        titleSmall = scaleStyle(base.titleSmall, factor),
        bodyLarge = scaleStyle(base.bodyLarge, factor),
        bodyMedium = scaleStyle(base.bodyMedium, factor),
        bodySmall = scaleStyle(base.bodySmall, factor),
        labelLarge = scaleStyle(base.labelLarge, factor),
        labelMedium = scaleStyle(base.labelMedium, factor),
        labelSmall = scaleStyle(base.labelSmall, factor)
    )
}

@Composable
fun MadarTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit
) {
    val colorScheme = remember(themeConfig.preset, themeConfig.accent) {
        val p = themeConfig.preset
        val a = themeConfig.accent
        darkColorScheme(
            primary = a.color,
            onPrimary = a.onColor,
            primaryContainer = p.layer3,
            onPrimaryContainer = p.inkPrimary,
            secondary = StatusConnected,
            onSecondary = InkOnLight,
            secondaryContainer = StatusConnectedBg,
            onSecondaryContainer = StatusConnectedInk,
            tertiary = StatusPending,
            onTertiary = InkOnLight,
            tertiaryContainer = StatusPendingBg,
            onTertiaryContainer = StatusPendingInk,
            error = StatusDanger,
            onError = InkPrimary,
            errorContainer = StatusDangerBg,
            onErrorContainer = StatusDangerInk,
            background = p.canvas,
            onBackground = p.inkPrimary,
            surface = p.surface,
            onSurface = p.inkPrimary,
            surfaceVariant = p.layer2,
            onSurfaceVariant = p.inkSecondary,
            surfaceContainerLowest = p.canvas,
            surfaceContainerLow = p.layer1,
            surfaceContainer = p.layer1,
            surfaceContainerHigh = p.layer2,
            surfaceContainerHighest = p.layer3,
            outline = p.hairline,
            outlineVariant = p.strongBorder
        )
    }

    val shapes = remember(themeConfig.cornerRadiusDp) {
        val r = themeConfig.cornerRadiusDp.dp
        Shapes(
            extraSmall = RoundedCornerShape((themeConfig.cornerRadiusDp / 2).coerceAtLeast(4).dp),
            small = RoundedCornerShape((themeConfig.cornerRadiusDp - 4).coerceAtLeast(6).dp),
            medium = RoundedCornerShape(r),
            large = RoundedCornerShape((themeConfig.cornerRadiusDp + 4).dp),
            extraLarge = RoundedCornerShape((themeConfig.cornerRadiusDp + 10).dp)
        )
    }

    val typography = remember(themeConfig.fontScale) {
        scaledTypography(MadarTypography, themeConfig.fontScale)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
