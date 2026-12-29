package com.m3vpn.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.LayoutDirection
private val M3VpnDarkColorScheme = darkColorScheme(
    primary = M3VpnColors.Primary,
    onPrimary = M3VpnColors.OnPrimary,
    secondary = M3VpnColors.AccentGold,
    onSecondary = M3VpnColors.Background,
    background = M3VpnColors.Background,
    onBackground = M3VpnColors.OnBackground,
    surface = M3VpnColors.Surface,
    onSurface = M3VpnColors.OnSurface,
    surfaceVariant = M3VpnColors.SurfaceElevated,
    onSurfaceVariant = M3VpnColors.OnSurfaceVariant,
    outline = M3VpnColors.Outline,
    error = M3VpnColors.Error,
    onError = M3VpnColors.Background
)

private val RtlLanguages = setOf("ar", "fa", "he", "ur", "ps", "sd", "ug", "yi")

@Composable
fun M3VpnTheme(content: @Composable () -> Unit) {
    val language = LocalConfiguration.current.locales[0].language
    val direction = if (language in RtlLanguages) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        MaterialTheme(
            colorScheme = M3VpnDarkColorScheme,
            typography = M3VpnTypography,
            shapes = M3VpnShapes,
            content = content
        )
    }
}
