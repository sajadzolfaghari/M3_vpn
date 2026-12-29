package com.m3vpn.app.presentation.navigation

import androidx.annotation.StringRes
import com.m3vpn.app.R

/**
 * The four top-level destinations available in the Android MVP.
 * Keep this list as the single source of truth for bottom navigation.
 */
enum class AppDestination(
    val route: String,
    @StringRes val labelRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int
) {
    HOME("home", R.string.nav_home, R.string.section_home_title, R.string.section_home_description),
    SERVERS("servers", R.string.nav_servers, R.string.section_servers_title, R.string.section_servers_description),
    SUBSCRIPTION("subscription", R.string.nav_subscription, R.string.section_subscription_title, R.string.section_subscription_description),
    SETTINGS("settings", R.string.nav_settings, R.string.section_settings_title, R.string.section_settings_description);

    companion object {
        val topLevel: List<AppDestination> = entries
        val startDestination: AppDestination = HOME
    }
}
