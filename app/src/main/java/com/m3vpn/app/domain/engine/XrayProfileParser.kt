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
 * Converts a single server URI or a deliberately restricted single-outbound
 * Xray/V2Ray JSON document into the normalized mapper DTO.
 */
object XrayProfileParser {
    fun parse(parsed: ParsedServerConfig): XrayProfileParseResult = try {
        if (parsed.rawConfig.trimStart().startsWith("{")) {
            parseJson(parsed.rawConfig)
        } else {
            when (parsed.protocol.lowercase()) {
                "vmess" -> parseVmess(parsed.rawConfig)
                "vless" -> parseUri(parsed.rawConfig, XrayProtocol.VLESS)
                "trojan" -> parseUri(parsed.rawConfig, XrayProtocol.TROJAN)
                "shadowsocks", "ss" -> parseUri(parsed.rawConfig, XrayProtocol.SHADOWSOCKS)
                else -> XrayProfileParseResult.UnsupportedFeature
            }
        }
    } catch (_: Exception) {
        XrayProfileParseResult.InvalidConfig
    }

    private fun parseJson(raw: String): XrayProfileParseResult {
        val root = JSONObject(raw)
        // Routing and multiple outbounds cannot be represented by this one-server DTO.
        if (root.has("routing")) return XrayProfileParseResult.UnsupportedFeature
        val outbounds = root.optJSONArray("outbounds")
            ?: return XrayProfileParseResult.InvalidConfig
        if (outbounds.length() != 1) return XrayProfileParseResult.UnsupportedFeature
        val outbound = outbounds.optJSONObject(0)
            ?: return XrayProfileParseResult.InvalidConfig
        val protocol = when (outbound.optString("protocol").lowercase()) {
            "vless" -> XrayProtocol.VLESS
            "vmess" -> XrayProtocol.VMESS
            "trojan" -> XrayProtocol.TROJAN
            "shadowsocks", "ss" -> XrayProtocol.SHADOWSOCKS
            else -> return XrayProfileParseResult.UnsupportedFeature
        }
        val settings = outbound.optJSONObject("settings")
            ?: return XrayProfileParseResult.InvalidConfig
        val server: JSONObject
        val user: JSONObject?
        when (protocol) {
            XrayProtocol.VLESS, XrayProtocol.VMESS -> {
                if (settings.has("vnext")) {
                    // Accept legacy subscription JSON as input, but normalize it to the flat v26.12.22 format.
                    val vnext = settings.optJSONArray("vnext")
                        ?: return XrayProfileParseResult.InvalidConfig
                    if (vnext.length() != 1) return XrayProfileParseResult.UnsupportedFeature
                    server = vnext.optJSONObject(0)
                        ?: return XrayProfileParseResult.InvalidConfig
                    val users = server.optJSONArray("users")
                        ?: return XrayProfileParseResult.InvalidConfig
                    if (users.length() != 1) return XrayProfileParseResult.UnsupportedFeature
                    user = users.optJSONObject(0)
                        ?: return XrayProfileParseResult.InvalidConfig
                } else {
                    server = settings
                    user = settings
                }
            }
            XrayProtocol.TROJAN, XrayProtocol.SHADOWSOCKS -> {
                if (settings.has("servers")) {
                    // Accept legacy subscription JSON as input, but normalize it to the flat v26.12.22 format.
                    val servers = settings.optJSONArray("servers")
                        ?: return XrayProfileParseResult.InvalidConfig
                    if (servers.length() != 1) return XrayProfileParseResult.UnsupportedFeature
                    server = servers.optJSONObject(0)
                        ?: return XrayProfileParseResult.InvalidConfig
                } else {
                    server = settings
                }
                user = null
            }
        }

        val stream = outbound.optJSONObject("streamSettings") ?: JSONObject()
        val rawMethod = stream.optString("method").ifBlank {
            stream.optString("network", "tcp")
        }.lowercase()
        val network = when (rawMethod) {
            "raw", "tcp" -> "tcp"
            "websocket", "ws" -> "ws"
            else -> return XrayProfileParseResult.UnsupportedFeature
        }
        val security = stream.optString("security", "none").lowercase()
        if (security !in setOf("", "none", "tls")) return XrayProfileParseResult.UnsupportedFeature
        if (stream.has("realitySettings")) return XrayProfileParseResult.UnsupportedFeature

        val tlsSettings = stream.optJSONObject("tlsSettings") ?: JSONObject()
        if (tlsSettings.optBoolean("allowInsecure", false)) return XrayProfileParseResult.UnsupportedFeature
        if ((tlsSettings.optJSONArray("alpn")?.length() ?: 0) > 0) {
            return XrayProfileParseResult.UnsupportedFeature
        }

        val wsSettings = stream.optJSONObject("wsSettings") ?: JSONObject()
        val headers = wsSettings.optJSONObject("headers") ?: JSONObject()
        val serverAddress = server.optString("address")
        val wsHost = headers.optString("Host").ifBlankToNull()
        val serverName = resolveServerName(
            tlsSettings.optString("serverName").ifBlankToNull(),
            wsHost.takeIf { network == "ws" },
            serverAddress,
        )
        val profile = when (protocol) {
            XrayProtocol.VLESS -> XrayServerProfile(
                protocol = protocol,
                address = serverAddress,
                port = server.optString("port").toInt(),
                id = user?.optString("id"),
                flow = user?.optString("flow").orEmpty().ifBlank { null },
                network = network,
                tls = security == "tls",
                serverName = serverName,
                fingerprint = tlsSettings.optString("fingerprint").ifBlank { null },
                wsPath = wsSettings.optString("path").ifBlank { null },
                wsHost = wsHost,
            ).also {
                val encryption = user?.optString("encryption").orEmpty()
                if (encryption.isNotBlank() && encryption != "none") {
                    return XrayProfileParseResult.UnsupportedFeature
                }
            }
            XrayProtocol.VMESS -> XrayServerProfile(
                protocol = protocol,
                address = serverAddress,
                port = server.optString("port").toInt(),
                id = user?.optString("id"),
                alterId = user?.optString("alterId", "0")?.toInt() ?: 0,
                userSecurity = user?.optString("security", "auto") ?: "auto",
                network = network,
                tls = security == "tls",
                serverName = serverName,
                fingerprint = tlsSettings.optString("fingerprint").ifBlank { null },
                wsPath = wsSettings.optString("path").ifBlank { null },
                wsHost = wsHost,
            )
            XrayProtocol.TROJAN -> XrayServerProfile(
                protocol = protocol,
                address = serverAddress,
                port = server.optString("port").toInt(),
                password = server.optString("password"),
                network = network,
                tls = security == "tls",
                serverName = serverName,
                fingerprint = tlsSettings.optString("fingerprint").ifBlank { null },
                wsPath = wsSettings.optString("path").ifBlank { null },
                wsHost = wsHost,
            )
            XrayProtocol.SHADOWSOCKS -> XrayServerProfile(
                protocol = protocol,
                address = serverAddress,
                port = server.optString("port").toInt(),
                password = server.optString("password"),
                method = server.optString("method"),
                network = network,
                tls = security == "tls",
                serverName = serverName,
                fingerprint = tlsSettings.optString("fingerprint").ifBlank { null },
                wsPath = wsSettings.optString("path").ifBlank { null },
                wsHost = wsHost,
            )
        }
        return mapProfile(profile)
    }

    private fun parseVmess(raw: String): XrayProfileParseResult {
        val payload = raw.substringAfter("://").substringBefore("#").substringBefore("?")
        val json = JSONObject(decodeBase64(payload))
        val network = json.optString("net", "tcp").lowercase()
        val security = json.optString("tls").lowercase()
        if (security.isNotEmpty() && security != "tls") return XrayProfileParseResult.UnsupportedFeature
        if (network !in setOf("tcp", "ws")) return XrayProfileParseResult.UnsupportedFeature
        val serverAddress = json.optString("add")
        val wsHost = json.optString("host").ifBlankToNull()
        val serverName = resolveServerName(
            json.optString("sni").ifBlankToNull(),
            wsHost.takeIf { network == "ws" },
            serverAddress,
        )
        val profile = XrayServerProfile(
            protocol = XrayProtocol.VMESS,
            address = serverAddress,
            port = json.optString("port").toInt(),
            id = json.optString("id"),
            alterId = json.optString("aid", "0").toInt(),
            userSecurity = json.optString("scy", "auto").ifBlank { "auto" },
            network = network,
            tls = security == "tls",
            serverName = serverName,
            wsPath = json.optString("path").ifBlank { null },
            wsHost = wsHost,
        )
        return mapProfile(profile)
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

        val serverAddress = uri.host.orEmpty()
        val wsHost = query["host"]?.let(::decode).ifBlankToNull()
        val serverName = resolveServerName(
            query["sni"]?.let(::decode).ifBlankToNull()
                ?: query["servername"]?.let(::decode).ifBlankToNull(),
            wsHost.takeIf { network == "ws" },
            serverAddress,
        )
        val profile = XrayServerProfile(
            protocol = protocol,
            address = serverAddress,
            port = uri.port,
            id = id,
            password = password,
            method = method,
            flow = query["flow"],
            network = network,
            tls = security == "tls",
            serverName = serverName,
            fingerprint = query["fp"]?.let(::decode).ifBlankToNull(),
            wsPath = query["path"]?.let(::decode).ifBlankToNull(),
            wsHost = wsHost,
        )
        return mapProfile(profile)
    }

    private fun mapProfile(profile: XrayServerProfile): XrayProfileParseResult =
        when (XrayOutboundMapper.map(profile)) {
            is XrayMappingResult.Success -> XrayProfileParseResult.Success(profile)
            XrayMappingResult.UnsupportedTransport,
            XrayMappingResult.UnsupportedFeature -> XrayProfileParseResult.UnsupportedFeature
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

    /** Mirrors PattNG's WS TLS SNI fallback: explicit SNI, then WS Host, then server domain. */
    private fun resolveServerName(
        explicitSni: String?,
        transportHost: String?,
        serverAddress: String?,
    ): String? {
        explicitSni?.trim().ifBlankToNull()?.let { return it }
        return transportHost?.takeIf(::isDomainName)
            ?: serverAddress?.takeIf(::isDomainName)
    }

    /** Domain-only fallback; never send an IP literal as a synthesized SNI. */
    private fun isDomainName(value: String): Boolean {
        val host = value.trim().trimEnd('.')
        if (host.isEmpty() || host.length > 253 || host.contains(':')) return false
        if (host.matches(Regex("""\\d{1,3}(?:\\.\\d{1,3}){3}"""))) return false
        return host.split('.').all { label ->
            label.isNotEmpty() && label.length <= 63 &&
                label.first().isLetterOrDigit() && label.last().isLetterOrDigit() &&
                label.all { it.isLetterOrDigit() || it == '-' }
        }
    }

    private fun String?.ifBlankToNull(): String? = this?.takeIf { it.isNotBlank() }
}
