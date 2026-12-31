package com.m3vpn.app.engine.ipc

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.m3vpn.app.BuildConfig
import com.m3vpn.app.domain.engine.NativeValidationResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IsolatedNativeValidationClientTest {
    private val client = IsolatedNativeValidationClient(ApplicationProvider.getApplicationContext())

    @Test fun blankIsRejectedLocally() = runBlocking {
        assertEquals(NativeValidationResult.INVALID, client.validate(" "))
    }

    @Test fun invalidConfigNeverBecomesValidAcrossProcess() = runBlocking {
        assertEquals(NativeValidationResult.INVALID, client.validate("{}"))
    }

    @Test fun nativeInvokeDiagnosticReportsValidationError() = runBlocking {
        if (!BuildConfig.LIBXRAY_ARTIFACT_ENABLED) return@runBlocking
        val config = """{"outbounds":[{"protocol":"vless","tag":"proxy","settings":{"address":"example.com","port":443,"id":"00000000-0000-4000-8000-000000000000","encryption":"none"},"streamSettings":{"network":"tcp","security":"tls","tlsSettings":{"serverName":"example.com"}}}]}"""
        val request = org.json.JSONObject()
            .put("apiVersion", 3)
            .put("method", "testXray")
            .put("payload", org.json.JSONObject().put("xrayJson", config))
            .toString()
        val binding = Class.forName("libXray.LibXray")
        val response = binding.getMethod("invoke", String::class.java)
            .invoke(null, request) as String
        val envelope = org.json.JSONObject(response)
        assertEquals(
            "Native testXray error: ${envelope.optString("error")}; response: $response",
            true,
            envelope.optBoolean("success")
        )
    }

    @Test fun minimalConfigIsAcceptedByRealNativeCoreWhenArtifactIsOptedIn() = runBlocking {
        if (!BuildConfig.LIBXRAY_ARTIFACT_ENABLED) return@runBlocking
        val config = """{"outbounds":[{"protocol":"vless","tag":"proxy","settings":{"address":"example.com","port":443,"id":"00000000-0000-4000-8000-000000000000","encryption":"none"},"streamSettings":{"network":"tcp","security":"tls","tlsSettings":{"serverName":"example.com"}}}]}"""
        assertEquals(NativeValidationResult.VALID, client.validate(config))
    }

    @Test fun oversizedPayloadFailsClosed() = runBlocking {
        assertEquals(NativeValidationResult.UNAVAILABLE,
            client.validate("x".repeat(NativeValidationService.MAX_BYTES + 1)))
    }
}
