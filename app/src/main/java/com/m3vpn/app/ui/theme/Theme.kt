package com.m3vpn.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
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

/**
 * The MVP interface is Persian-first. Keep its layout RTL regardless of the
 * device language; switch direction when app-level localization is introduced.
 */
@Composable
fun M3VpnTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = M3VpnDarkColorScheme,
            typography = M3VpnTypography,
            shapes = M3VpnShapes,
            content = content
        )
    }
}
