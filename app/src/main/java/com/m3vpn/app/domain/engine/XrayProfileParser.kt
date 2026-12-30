package com.m3vpn.app.domain.engine

import com.m3vpn.app.domain.parser.ParsedServerConfig
import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Base64

sealed interface XrayProfileParseResult {
    data class Success(val profile: XrayServerProfile) : XrayProfileParseResult
    data object UnsupportedFeature : XrayProfileParseResult
    data object InvalidConfig : XrayProfileParseResult
}

/**
 * Converts the app's already-detected single-link format into the normalized
 * mapper DTO. It deliberately rejects features not represented by the DTO.
 */
object XrayProfileParser {
    fun parse(parsed: ParsedServerConfig): XrayProfileParseResult = try {
        when (parsed.protocol.lowercase()) {
            "vmess" -> parseVmess(parsed.rawConfig)
            "vless" -> parseUri(parsed.rawConfig, XrayProtocol.VLESS)
            "trojan" -> parseUri(parsed.rawConfig, XrayProtocol.TROJAN)
            "shadowsocks", "ss" -> parseUri(parsed.rawConfig, XrayProtocol.SHADOWSOCKS)
            else -> XrayProfileParseResult.UnsupportedFeature
        }
    } catch (_: Exception) {
        XrayProfileParseResult.InvalidConfig
    }

    private fun parseVmess(raw: String): XrayProfileParseResult {
        val payload = raw.substringAfter("://").substringBefore("#").substringBefore("?")
        val json = JSONObject(decodeBase64(payload))
        val network = json.optString("net", "tcp").lowercase()
        val security = json.optString("tls").lowercase()
        if (security.isNotEmpty() && security != "tls") return XrayProfileParseResult.UnsupportedFeature
        if (network !in setOf("tcp", "ws")) return XrayProfileParseResult.UnsupportedFeature
        val profile = XrayServerProfile(
            protocol = XrayProtocol.VMESS,
            address = json.optString("add"),
            port = json.optString("port").toInt(),
            id = json.optString("id"),
            alterId = json.optString("aid", "0").toInt(),
            userSecurity = json.optString("scy", "auto").ifBlank { "auto" },
            network = network,
            tls = security == "tls",
            serverName = json.optString("sni").ifBlank { json.optString("host") }.ifBlank { null },
            wsPath = json.optString("path").ifBlank { null },
            wsHost = json.optString("host").ifBlank { null },
        )
        return XrayMappingResultOrInvalid(profile)
    }

    private fun parseUri(raw: String, protocol: XrayProtocol): XrayProfileParseResult {
        val uri = URI(raw.substringBefore("#"))
        val query = parseQuery(uri.rawQuery.orEmpty())
        val network = query["type"] ?: query["network"] ?: "tcp"
        val security = query["security"] ?: if (query["tls"] == "1") "tls" else "none"
        if (security !in setOf("none", "", "tls")) return XrayProfileParseResult.UnsupportedFeature
        if (network !in setOf("tcp", "ws")) return XrayProfileParseResult.UnsupportedFeature

        val credentials = decode(uri.rawUserInfo.orEmpty())
        val id: String?
        val password: String?
        val method: String?
        when (protocol) {
            XrayProtocol.VLESS, XrayProtocol.VMESS -> {
                id = credentials
                password = null
                method = null
            }
            XrayProtocol.TROJAN -> {
                id = null
                password = credentials
                method = null
            }
            XrayProtocol.SHADOWSOCKS -> {
                val decoded = runCatching { decodeBase64(credentials) }.getOrDefault(credentials)
                val split = decoded.indexOf(':')
                if (split <= 0 || split == decoded.lastIndex) return XrayProfileParseResult.InvalidConfig
                id = null
                method = decoded.substring(0, split)
                password = decoded.substring(split + 1)
            }
        }

        val profile = XrayServerProfile(
            protocol = protocol,
            address = uri.host.orEmpty(),
            port = uri.port,
            id = id,
            password = password,
            method = method,
            flow = query["flow"],
            network = network,
            tls = security == "tls",
            serverName = (query["sni"] ?: query["servername"]).ifBlankToNull(),
            wsPath = query["path"]?.let(::decode).ifBlankToNull(),
            wsHost = query["host"]?.let(::decode).ifBlankToNull(),
        )
        return XrayMappingResultOrInvalid(profile)
    }

    private fun XrayMappingResultOrInvalid(profile: XrayServerProfile): XrayProfileParseResult =
        when (XrayOutboundMapper.map(profile)) {
            is XrayMappingResult.Success -> XrayProfileParseResult.Success(profile)
            XrayMappingResult.UnsupportedTransport -> XrayProfileParseResult.UnsupportedFeature
            XrayMappingResult.InvalidProfile -> XrayProfileParseResult.InvalidConfig
        }

    private fun parseQuery(raw: String): Map<String, String> =
        raw.split('&').filter { it.isNotBlank() }.associate {
            val key = it.substringBefore('=')
            key.lowercase() to it.substringAfter('=', "")
        }

    private fun decode(value: String): String =
        URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8.name())

    private fun decodeBase64(value: String): String {
        val normalized = value.replace('-', '+').replace('_', '/')
        val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
        return String(Base64.getDecoder().decode(padded), StandardCharsets.UTF_8)
    }

    private fun String?.ifBlankToNull(): String? = this?.takeIf { it.isNotBlank() }
}
