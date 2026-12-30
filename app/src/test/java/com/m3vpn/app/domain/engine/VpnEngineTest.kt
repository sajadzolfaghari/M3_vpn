package com.m3vpn.app.domain.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class VpnEngineTest {
    @Test fun preflightDistinguishesMalformedEmptyUnsupportedAndCandidate() {
        assertEquals(PreflightResult.Malformed, EngineConfigPreflight.check(EngineConfiguration("{")))
        assertEquals(PreflightResult.MissingOutbounds, EngineConfigPreflight.check(EngineConfiguration("{}")))
        assertEquals(PreflightResult.Unsupported, EngineConfigPreflight.check(EngineConfiguration("""{"outbounds":[{"protocol":"freedom"}]}""")))
        for (protocol in listOf("vless", "vmess", "trojan", "shadowsocks")) {
            assertEquals(PreflightResult.RequiresNativeValidation, EngineConfigPreflight.check(EngineConfiguration("""{"outbounds":[{"protocol":"$protocol"}]}""")))
        }
    }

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
