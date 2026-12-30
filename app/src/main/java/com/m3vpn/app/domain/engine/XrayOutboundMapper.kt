package com.m3vpn.app.domain.engine

import org.json.JSONArray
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
    val wsPath: String? = null,
    val wsHost: String? = null,
)

sealed interface XrayMappingResult {
    data class Success(val configuration: EngineConfiguration) : XrayMappingResult
    data object UnsupportedTransport : XrayMappingResult
    data object InvalidProfile : XrayMappingResult
}

/**
 * Maps only the explicitly supported common TCP/WS and TLS combinations.
 * Reality, gRPC, HTTPUpgrade, plugins and protocol-specific extensions are rejected
 * until individually implemented and covered by fixtures.
 */
object XrayOutboundMapper {
    fun map(profile: XrayServerProfile): XrayMappingResult {
        if (profile.address.isBlank() || profile.address.any { it.isWhitespace() } ||
            profile.port !in 1..65535
        ) return XrayMappingResult.InvalidProfile

        if (profile.network !in setOf("tcp", "ws")) return XrayMappingResult.UnsupportedTransport
        if (profile.network == "ws" && profile.wsPath == null) return XrayMappingResult.InvalidProfile
        if (profile.tls && profile.serverName.isNullOrBlank()) return XrayMappingResult.InvalidProfile

        val settings = when (profile.protocol) {
            XrayProtocol.VLESS -> {
                val id = profile.id?.takeIf { it.isNotBlank() } ?: return XrayMappingResult.InvalidProfile
                JSONObject().put("vnext", JSONArray().put(JSONObject()
                    .put("address", profile.address).put("port", profile.port)
                    .put("users", JSONArray().put(JSONObject()
                        .put("id", id).put("encryption", "none")
                        .put("flow", profile.flow.orEmpty())))))
            }
            XrayProtocol.VMESS -> {
                val id = profile.id?.takeIf { it.isNotBlank() } ?: return XrayMappingResult.InvalidProfile
                if (profile.alterId < 0) return XrayMappingResult.InvalidProfile
                JSONObject().put("vnext", JSONArray().put(JSONObject()
                    .put("address", profile.address).put("port", profile.port)
                    .put("users", JSONArray().put(JSONObject()
                        .put("id", id).put("alterId", profile.alterId)
                        .put("security", profile.userSecurity)))))
            }
            XrayProtocol.TROJAN -> {
                val password = profile.password?.takeIf { it.isNotEmpty() } ?: return XrayMappingResult.InvalidProfile
                JSONObject().put("servers", JSONArray().put(JSONObject()
                    .put("address", profile.address).put("port", profile.port)
                    .put("password", password)))
            }
            XrayProtocol.SHADOWSOCKS -> {
                val password = profile.password?.takeIf { it.isNotEmpty() } ?: return XrayMappingResult.InvalidProfile
                val method = profile.method?.takeIf { it.isNotBlank() } ?: return XrayMappingResult.InvalidProfile
                JSONObject().put("servers", JSONArray().put(JSONObject()
                    .put("address", profile.address).put("port", profile.port)
                    .put("password", password).put("method", method)))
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

        val stream = JSONObject().put("network", profile.network)
            .put("security", if (profile.tls) "tls" else "none")
        if (profile.tls) {
            stream.put("tlsSettings", JSONObject().put("serverName", profile.serverName))
        }
        if (profile.network == "ws") {
            val headers = JSONObject()
            profile.wsHost?.takeIf { it.isNotBlank() }?.let { headers.put("Host", it) }
            stream.put("wsSettings", JSONObject().put("path", profile.wsPath).put("headers", headers))
        }
        outbound.put("streamSettings", stream)

        val root = JSONObject()
            .put("log", JSONObject().put("loglevel", "warning"))
            .put("outbounds", JSONArray().put(outbound))
        return XrayMappingResult.Success(EngineConfiguration(root.toString()))
    }
}
