package com.m3vpn.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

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

@Composable
fun M3VpnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = M3VpnDarkColorScheme,
        typography = M3VpnTypography,
        shapes = M3VpnShapes,
        content = content
    )
}
