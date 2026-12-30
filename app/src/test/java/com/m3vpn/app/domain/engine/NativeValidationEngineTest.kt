package com.m3vpn.app.domain.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NativeValidationEngineTest {
    private val config = EngineConfiguration("""{"outbounds":[]}""")

    @Test fun mapsResultsWithoutEnablingRuntime() = runBlocking {
        val cases = listOf(
            NativeValidationResult.VALID to EngineValidation.Valid,
            NativeValidationResult.INVALID to EngineValidation.Invalid,
            NativeValidationResult.UNAVAILABLE to EngineValidation.Unavailable,
        )
        for ((input, expected) in cases) {
            val engine = NativeValidationEngine(validator = { input })
            assertFalse(engine.capabilities.nativeAvailable)
            assertEquals(expected, engine.validate(config))
        }
    }

    @Test fun bridgeFailureDoesNotExposeExceptionOrConfig() = runBlocking {
        val engine = NativeValidationEngine(validator = { throw IllegalStateException("secret") })
        assertEquals(EngineValidation.Unavailable, engine.validate(config))
    }

    @Test fun missingNativeLibraryFailsClosed() = runBlocking {
        val engine = NativeValidationEngine(validator = { throw UnsatisfiedLinkError("secret") })
        assertEquals(EngineValidation.Unavailable, engine.validate(config))
    }
}
