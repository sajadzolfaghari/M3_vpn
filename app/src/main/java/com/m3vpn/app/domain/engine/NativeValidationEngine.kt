package com.m3vpn.app.domain.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Boundary for a verified native implementation. Never log input or native error text. */
fun interface NativeConfigValidator {
    fun validate(json: String): NativeValidationResult
}

enum class NativeValidationResult { VALID, INVALID, UNAVAILABLE }

/**
 * Validation-only adapter. No JNI binding or connection lifecycle is enabled here.
 * Calls are serialized per adapter instance; cancellation is propagated.
 */
class NativeValidationEngine(
    private val validator: NativeConfigValidator,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : VpnEngine {
    private val mutex = Mutex()

    override val capabilities = EngineCapabilities(
        setOf("vless", "vmess", "trojan", "shadowsocks"),
        false, // No verified native runtime is wired in this release.
    )

    override suspend fun validate(configuration: EngineConfiguration): EngineValidation =
        withContext(dispatcher) {
            mutex.withLock {
                try {
                    when (validator.validate(configuration.json)) {
                        NativeValidationResult.VALID -> EngineValidation.Valid
                        NativeValidationResult.INVALID -> EngineValidation.Invalid
                        NativeValidationResult.UNAVAILABLE -> EngineValidation.Unavailable
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: LinkageError) {
                    EngineValidation.Unavailable
                } catch (_: Exception) {
                    EngineValidation.Unavailable
                }
            }
        }
}
