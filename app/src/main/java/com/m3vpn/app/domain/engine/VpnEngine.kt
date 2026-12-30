package com.m3vpn.app.domain.engine

/** Platform-independent contract. No credentials or raw configuration may be logged. */
interface VpnEngine {
    val capabilities: EngineCapabilities
    suspend fun validate(configuration: EngineConfiguration): EngineValidation
}

data class EngineCapabilities(val protocols: Set<String>, val nativeAvailable: Boolean)

class EngineConfiguration(val json: String) {
    override fun toString(): String = "EngineConfiguration(redacted)"
}

sealed interface EngineValidation {
    data object Valid : EngineValidation
    data object Invalid : EngineValidation
    data object Unavailable : EngineValidation
}

/** Fail closed until a verified native runtime is explicitly integrated. */
class UnavailableVpnEngine : VpnEngine {
    override val capabilities = EngineCapabilities(emptySet(), false)
    override suspend fun validate(configuration: EngineConfiguration): EngineValidation = EngineValidation.Unavailable
}
