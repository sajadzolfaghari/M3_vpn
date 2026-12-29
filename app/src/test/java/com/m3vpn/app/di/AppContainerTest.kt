package com.m3vpn.app.di

import com.m3vpn.app.domain.model.ConnectionState
import org.junit.Assert.assertEquals
import org.junit.Test

class AppContainerTest {
    @Test
    fun initialState() {
        val state = AppContainer()
            .observeConnectionState()
            .invoke()
            .value

        assertEquals(ConnectionState.Idle, state)
    }
}
