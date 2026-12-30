package com.m3vpn.app.domain.parser

import org.json.JSONObject
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Base64

data class ParsedServerConfig(
    val protocol: String,
    val suggestedName: String,
    val rawConfig: String
)

object ServerConfigParser {
    private val supportedProtocols = setOf("vless", "vmess", "trojan", "shadowsocks", "ss")

    fun parse(input: String): ParsedServerConfig {
        val raw = input.trim()
        require(raw.isNotEmpty()) { "empty_config" }

        return if (raw.startsWith("{")) {
            parseJson(raw)
        } else {
            parseUri(raw)
        }
    }

    private fun parseJson(raw: String): ParsedServerConfig {
        val root = runCatching { JSONObject(raw) }.getOrElse { throw IllegalArgumentException("invalid_json") }
        val outbounds = root.optJSONArray("outbounds") ?: throw IllegalArgumentException("missing_outbounds")
        require(outbounds.length() > 0) { "missing_outbounds" }

        var detectedProtocol: String? = null
        var suggestedName = firstNonBlank(
            root.optString("remarks"),
            root.optString("remark"),
            root.optString("name")
        )

        for (index in 0 until outbounds.length()) {
            val outbound = outbounds.optJSONObject(index) ?: continue
            val protocol = outbound.optString("protocol").lowercase()
            if (protocol in supportedProtocols) {
                detectedProtocol = normalizeProtocol(protocol)
                suggestedName = firstNonBlank(
                    outbound.optString("tag"),
                    outbound.optString("remarks"),
                    outbound.optString("name"),
                    suggestedName
                )
                break
            }
        }

        val protocol = detectedProtocol ?: throw IllegalArgumentException("unsupported_protocol")
        return ParsedServerConfig(
            protocol = protocol,
            suggestedName = suggestedName.ifBlank { protocol },
            rawConfig = raw
        )
    }

    private fun parseUri(raw: String): ParsedServerConfig {
        val scheme = raw.substringBefore("://", "").lowercase()
        require(scheme in supportedProtocols) { "unsupported_protocol" }

        if (scheme == "vmess") {
            val payload = raw.substringAfter("://").substringBefore("#").substringBefore("?")
            val decoded = decodeBase64(payload)
            val json = runCatching { JSONObject(decoded) }.getOrElse {
                throw IllegalArgumentException("invalid_vmess_config")
            }
            require(json.optString("add").isNotBlank() && json.optString("port").isNotBlank()) {
                "invalid_vmess_config"
            }
            val fragment = raw.substringAfter("#", "")
            val name = firstNonBlank(
                json.optString("ps"),
                decodeFragment(fragment),
                json.optString("add"),
                "VMess"
            )
            return ParsedServerConfig("VMess", name, raw)
        }

        val normalizedScheme = if (scheme == "ss") "shadowsocks" else scheme
        val uri = parseStandardUri(raw, scheme)
        require(!uri.host.isNullOrBlank()) { "missing_server_host" }
        require(uri.port in 1..65535) { "invalid_server_port" }

        // Read the fragment from the original link. For legacy Base64 SS links,
        // the decoded URI is reconstructed without the original #remark suffix.
        val originalFragment = raw.substringAfter("#", "")
        val name = firstNonBlank(
            decodeFragment(originalFragment),
            uri.host,
            normalizedScheme.uppercase()
        )
        return ParsedServerConfig(normalizeProtocol(normalizedScheme), name, raw)
    }

    private fun parseStandardUri(raw: String, scheme: String): URI {
        val first = runCatching { URI(raw.substringBefore("#")) }.getOrNull()
        if (first?.host != null && first.port in 1..65535) return first

        if (scheme == "ss" || scheme == "shadowsocks") {
            val payload = raw.substringAfter("://").substringBefore("#").substringBefore("?")
            val decoded = decodeBase64(payload)
            val candidate = runCatching { URI("ss://$decoded") }.getOrNull()
            if (candidate?.host != null) return candidate
        }
        throw IllegalArgumentException("invalid_server_uri")
    }

    private fun decodeBase64(value: String): String {
        val normalized = value.replace('-', '+').replace('_', '/')
        val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
        return runCatching {
            String(Base64.getDecoder().decode(padded), StandardCharsets.UTF_8)
        }.getOrElse { throw IllegalArgumentException("invalid_base64") }
    }

    private fun decodeFragment(value: String): String =
        runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)

    private fun firstNonBlank(vararg values: String): String =
        values.firstOrNull { it.isNotBlank() && it != "null" }.orEmpty()

    private fun normalizeProtocol(protocol: String): String =
        when (protocol.lowercase()) {
            "ss", "shadowsocks" -> "Shadowsocks"
            "vless" -> "VLESS"
            "vmess" -> "VMess"
            "trojan" -> "Trojan"
            else -> protocol.uppercase()
        }
}
