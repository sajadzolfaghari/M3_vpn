package com.m3vpn.app.domain.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class VpnEngineTest {
    @Test fun unavailableEngineFailsClosed() = runBlocking {
        val engine = UnavailableVpnEngine()
        assertFalse(engine.capabilities.nativeAvailable)
        assertEquals(emptySet<String>(), engine.capabilities.protocols)
        assertEquals(EngineValidation.Unavailable, engine.validate(EngineConfiguration("{}")))
    }

    @Test fun configurationDoesNotExposeSecretsInLogs() {
        assertEquals("EngineConfiguration(redacted)", EngineConfiguration("secret").toString())
    }
}
