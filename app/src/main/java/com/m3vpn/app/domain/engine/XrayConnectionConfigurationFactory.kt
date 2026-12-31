package com.m3vpn.app.domain.engine

import com.m3vpn.app.domain.model.Server
import com.m3vpn.app.domain.parser.ServerConfigParser

sealed interface XrayConnectionConfigurationResult {
    data class Success(val configuration: EngineConfiguration) : XrayConnectionConfigurationResult
    data object InvalidConfig : XrayConnectionConfigurationResult
    data object UnsupportedFeature : XrayConnectionConfigurationResult
}

/**
 * Converts the encrypted-at-rest Server domain object into the deliberately
 * supported single-outbound Xray profile. Raw credentials must never be logged.
 */
object XrayConnectionConfigurationFactory {
    fun create(server: Server): XrayConnectionConfigurationResult {
        if (server.config.isBlank()) return XrayConnectionConfigurationResult.InvalidConfig

        val parsed = runCatching { ServerConfigParser.parse(server.config) }
            .getOrNull() ?: return XrayConnectionConfigurationResult.InvalidConfig

        if (!server.protocol.equals(parsed.protocol, ignoreCase = true)) {
            return XrayConnectionConfigurationResult.InvalidConfig
        }

        return when (val profile = XrayProfileParser.parse(parsed)) {
            is XrayProfileParseResult.Success ->
                when (val mapped = XrayOutboundMapper.map(profile.profile)) {
                    is XrayMappingResult.Success ->
                        XrayConnectionConfigurationResult.Success(mapped.configuration)
                    XrayMappingResult.UnsupportedFeature,
                    XrayMappingResult.UnsupportedTransport ->
                        XrayConnectionConfigurationResult.UnsupportedFeature
                    XrayMappingResult.InvalidProfile ->
                        XrayConnectionConfigurationResult.InvalidConfig
                }
            XrayProfileParseResult.UnsupportedFeature ->
                XrayConnectionConfigurationResult.UnsupportedFeature
            XrayProfileParseResult.InvalidConfig ->
                XrayConnectionConfigurationResult.InvalidConfig
        }
    }
}
