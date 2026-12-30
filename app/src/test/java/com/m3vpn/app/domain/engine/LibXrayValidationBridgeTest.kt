package com.m3vpn.app.domain.engine

import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LibXrayValidationBridgeTest {
    private val config = """{"outbounds":[{"tag":"مثال"}]}"""

    @Test fun encodesPinnedContractAndPreservesNestedJson() {
        val request = JSONObject(LibXrayValidationCodec.encode(config))
        assertEquals(3, request.getInt("apiVersion"))
        assertEquals("testXray", request.getString("method"))
        assertEquals(config, request.getJSONObject("payload").getString("xrayJson"))
    }

    @Test fun successfulEnvelopeIsValid() {
        assertEquals(NativeValidationResult.VALID,
            LibXrayValidationCodec.decode("""{"success":true,"data":{},"error":""}"""))
    }

    @Test fun negativeEnvelopeFailsClosed() {
        assertEquals(NativeValidationResult.UNAVAILABLE,
            LibXrayValidationCodec.decode("""{"success":false,"data":null,"error":"unknown"}"""))
    }

    @Test fun malformedEnvelopeFailsClosedThroughBridge() {
        for (response in listOf("not json", "{}", """{"success":"true"}""")) {
            val bridge = LibXrayValidationBridge { response }
            assertEquals(NativeValidationResult.UNAVAILABLE, bridge.validate(config))
        }
    }

    @Test fun missingLibraryAndRuntimeErrorFailClosed() {
        val missing = LibXrayValidationBridge { throw UnsatisfiedLinkError() }
        val failure = LibXrayValidationBridge { throw IllegalStateException() }
        assertEquals(NativeValidationResult.UNAVAILABLE, missing.validate(config))
        assertEquals(NativeValidationResult.UNAVAILABLE, failure.validate(config))
    }

    @Test fun blankInputNeverInvokesNative() {
        val bridge = LibXrayValidationBridge { error("must not invoke") }
        assertEquals(NativeValidationResult.INVALID, bridge.validate(" "))
    }

    @Test fun cancellationPropagates() {
        val bridge = LibXrayValidationBridge { throw CancellationException("cancelled") }
        assertThrows(CancellationException::class.java) { bridge.validate(config) }
    }
}
