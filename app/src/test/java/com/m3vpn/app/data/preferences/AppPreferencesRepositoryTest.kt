package com.m3vpn.app.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppPreferencesRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun defaultsAreSafeAndGeminiIsSelected() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val repository = createRepository(scope)
            assertEquals(AppPreferences(), repository.preferences.first())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun allPreferencesSurviveRepositoryRecreation() = runBlocking {
        val file = temporaryFolder.newFile("preferences.preferences_pb")
        val firstScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val first = AppPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = firstScope, produceFile = { file })
        )
        first.setLanguage(AppPreferences.LANGUAGE_ENGLISH)
        first.setSelectedProfile(AppPreferences.PROFILE_DEVELOPER)
        first.setConfirmBeforeClear(false)
        first.setSelectedServerId("server-123")
        // Wait for the first DataStore actor to release its file before reopening it.
        firstScope.coroutineContext[Job]!!.cancelAndJoin()

        val secondScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val second = AppPreferencesRepository(
                PreferenceDataStoreFactory.create(scope = secondScope, produceFile = { file })
            )
            val saved = second.preferences.first()
            assertEquals(AppPreferences.LANGUAGE_ENGLISH, saved.language)
            assertEquals(AppPreferences.PROFILE_DEVELOPER, saved.selectedProfile)
            assertFalse(saved.confirmBeforeClear)
            assertEquals("server-123", saved.selectedServerId)
            second.setSelectedServerId(null)
            assertNull(second.preferences.first().selectedServerId)
        } finally {
            secondScope.coroutineContext[Job]!!.cancelAndJoin()
        }
    }

    private fun createRepository(scope: CoroutineScope): AppPreferencesRepository {
        val file = temporaryFolder.newFile("defaults.preferences_pb")
        return AppPreferencesRepository(
            PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        )
    }
}
