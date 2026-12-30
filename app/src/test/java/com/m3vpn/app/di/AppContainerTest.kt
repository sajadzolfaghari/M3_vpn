package com.m3vpn.app.di

import com.m3vpn.app.domain.model.ConnectionState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AppContainerTest {
    @Test
    fun initialState() {
        val state = AppContainer(RuntimeEnvironment.getApplication())
            .observeConnectionState()
            .invoke()
            .value

        assertEquals(ConnectionState.Idle, state)
    }
}
