package com.m3vpn.app.data.preferences

data class AppPreferences(
    val language: String = LANGUAGE_SYSTEM,
    val selectedProfile: String = PROFILE_GEMINI,
    val confirmBeforeClear: Boolean = true,
    val selectedServerId: String? = null
) {
    companion object {
        const val LANGUAGE_SYSTEM = "system"
        const val LANGUAGE_ENGLISH = "en"
        const val LANGUAGE_PERSIAN = "fa"

        const val PROFILE_GEMINI = "gemini"
        const val PROFILE_DEVELOPER = "developer"
        const val PROFILE_SPEED = "speed"

        val supportedLanguages = setOf(LANGUAGE_SYSTEM, LANGUAGE_ENGLISH, LANGUAGE_PERSIAN)
        val supportedProfiles = setOf(PROFILE_GEMINI, PROFILE_DEVELOPER, PROFILE_SPEED)
    }
}
