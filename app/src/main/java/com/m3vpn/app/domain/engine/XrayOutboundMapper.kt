package com.m3vpn.app.domain.engine

import com.m3vpn.app.BuildConfig
import org.json.JSONObject

enum class XrayProtocol { VLESS, VMESS, TROJAN, SHADOWSOCKS }

/** Normalized, secret-bearing connection data. Never log or include in exception messages. */
data class XrayServerProfile(
    val protocol: XrayProtocol,
    val address: String,
    val port: Int,
    val id: String? = null,
    val password: String? = null,
    val method: String? = null,
    val alterId: Int = 0,
    val userSecurity: String = "auto",
    val flow: String? = null,
    val network: String = "tcp",
    val tls: Boolean = false,
    val serverName: String? = null,
    val fingerprint: String? = null,
    val wsPath: String? = null,
    val wsHost: String? = null,
)

sealed interface XrayMappingResult {
    data class Success(val configuration: EngineConfiguration) : XrayMappingResult
    data object UnsupportedTransport : XrayMappingResult
    data object UnsupportedFeature : XrayMappingResult
    data object InvalidProfile : XrayMappingResult
}

/**
 * Emits the flat outbound settings required by Xray-core v26.12.22+.
 * Legacy vnext/servers arrays are intentionally never generated.
 * Only explicitly supported TCP/WS and TLS combinations are mapped.
 */
object XrayOutboundMapper {
    fun map(profile: XrayServerProfile): XrayMappingResult {
        if (profile.address.isBlank() || profile.address.any { it.isWhitespace() } ||
            profile.port !in 1..65535
        ) return XrayMappingResult.InvalidProfile

        if (profile.network !in setOf("tcp", "ws")) return XrayMappingResult.UnsupportedTransport
        if (profile.network == "ws" && profile.wsPath == null) return XrayMappingResult.InvalidProfile
        if (profile.tls && profile.serverName.isNullOrBlank()) return XrayMappingResult.InvalidProfile

        val settings = JSONObject()
            .put("address", profile.address)
            .put("port", profile.port)

        when (profile.protocol) {
            XrayProtocol.VLESS -> {
                val id = profile.id?.takeIf { it.isNotBlank() }
                    ?: return XrayMappingResult.InvalidProfile
                settings.put("id", id).put("encryption", "none")
                profile.flow?.takeIf { it.isNotBlank() }?.let { settings.put("flow", it) }
                if (profile.alterId != 0) return XrayMappingResult.UnsupportedFeature
            }
            XrayProtocol.VMESS -> {
                val id = profile.id?.takeIf { it.isNotBlank() }
                    ?: return XrayMappingResult.InvalidProfile
                if (profile.alterId != 0) return XrayMappingResult.UnsupportedFeature
                if (profile.userSecurity !in setOf("auto", "aes-128-gcm", "chacha20-poly1305")) {
                    return XrayMappingResult.UnsupportedFeature
                }
                settings.put("id", id).put("security", profile.userSecurity)
            }
            XrayProtocol.TROJAN -> {
                val password = profile.password?.takeIf { it.isNotEmpty() }
                    ?: return XrayMappingResult.InvalidProfile
                if (profile.flow != null || profile.alterId != 0) {
                    return XrayMappingResult.UnsupportedFeature
                }
                settings.put("password", password)
            }
            XrayProtocol.SHADOWSOCKS -> {
                val password = profile.password?.takeIf { it.isNotEmpty() }
                    ?: return XrayMappingResult.InvalidProfile
                val method = profile.method?.takeIf { it.isNotBlank() }
                    ?: return XrayMappingResult.InvalidProfile
                if (profile.flow != null || profile.alterId != 0) {
                    return XrayMappingResult.UnsupportedFeature
                }
                settings.put("password", password).put("method", method)
            }
        }

        val protocolName = when (profile.protocol) {
            XrayProtocol.VLESS -> "vless"
            XrayProtocol.VMESS -> "vmess"
            XrayProtocol.TROJAN -> "trojan"
            XrayProtocol.SHADOWSOCKS -> "shadowsocks"
        }
        val outbound = JSONObject().put("tag", "proxy")
            .put("protocol", protocolName).put("settings", settings)

        val transportMethod = when (profile.network) {
            "tcp" -> "raw"
            "ws" -> "websocket"
            else -> return XrayMappingResult.UnsupportedTransport
        }
        val stream = JSONObject().put("method", transportMethod)
            .put("security", if (profile.tls) "tls" else "none")
        if (profile.fingerprint?.isNotBlank() == true && !profile.tls) {
            return XrayMappingResult.UnsupportedFeature
        }
        if (profile.tls) {
            val tlsSettings = JSONObject().put("serverName", profile.serverName)
            profile.fingerprint?.takeIf { it.isNotBlank() }?.let {
                tlsSettings.put("fingerprint", it)
            }
            stream.put("tlsSettings", tlsSettings)
        }
        if (profile.network == "ws") {
            val headers = JSONObject()
            profile.wsHost?.takeIf { it.isNotBlank() }?.let { headers.put("Host", it) }
            stream.put("wsSettings", JSONObject().put("path", profile.wsPath).put("headers", headers))
        }
        outbound.put("streamSettings", stream)

        val root = JSONObject()
            .put("log", JSONObject().put("loglevel", if (BuildConfig.DEBUG) "debug" else "warning"))
            .put("outbounds", org.json.JSONArray().put(outbound))
        return XrayMappingResult.Success(EngineConfiguration(root.toString()))
    }
}
