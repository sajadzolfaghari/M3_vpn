package com.m3vpn.app.domain.parser

import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.security.MessageDigest
import org.json.JSONObject

data class SubscriptionParseResult(
    val servers: List<ParsedServerConfig>,
    val rejectedCount: Int,
    val duplicateCount: Int
)

object SubscriptionParser {
    private const val MAX_INPUT = 4 * 1024 * 1024
    private const val MAX_LINES = 10000
    private val schemes = setOf("vless", "vmess", "trojan", "ss", "shadowsocks")

    fun parse(input: String): SubscriptionParseResult {
        require(input.length <= MAX_INPUT) { "subscription_too_large" }
        val raw = input.trim().removePrefix("\uFEFF")
        if (raw.isBlank()) return SubscriptionParseResult(emptyList(), 0, 0)
        val lines = raw.lines()
        val text = if (lines.any { isLink(it.trim()) || it.trim().startsWith("#") }) raw else decode(raw)
        val entries = text.lines()
        require(entries.size <= MAX_LINES) { "too_many_entries" }
        val seen = HashSet<String>()
        val servers = mutableListOf<ParsedServerConfig>()
        var rejected = 0
        var duplicates = 0
        for (line in entries) {
            val candidate = line.trim()
            if (candidate.isEmpty() || candidate.startsWith("#")) continue
            val parsed = runCatching {
                require(isLink(candidate)) { "unsupported_protocol" }
                validate(candidate)
                ServerConfigParser.parse(if (candidate.startsWith("shadowsocks://", true)) "ss://" + candidate.substringAfter("://") else candidate)
            }.getOrNull()
            if (parsed == null) { rejected++; continue }
            // Ignore display fragments; preserve every connection parameter and credential.
            val key = candidate.substringBefore("://").lowercase() + "://" + candidate.substringAfter("://").substringBefore("#")
            val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(StandardCharsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            if (!seen.add(digest)) { duplicates++; continue }
            servers.add(parsed)
        }
        return SubscriptionParseResult(servers, rejected, duplicates)
    }

    private fun isLink(value: String) = value.substringBefore("://", "").lowercase() in schemes

    private fun validate(raw: String) {
        val scheme = raw.substringBefore("://").lowercase()
        if (scheme == "vmess") {
            val json = JSONObject(decode(raw.substringAfter("://").substringBefore("#").substringBefore("?")))
            require(json.optString("id").isNotBlank()) { "missing_credentials" }
            require(json.optString("add").isNotBlank()) { "missing_host" }
            require((json.optString("port").toIntOrNull() ?: -1) in 1..65535) { "invalid_port" }
        } else if (scheme == "ss" || scheme == "shadowsocks") {
            val authority = raw.substringAfter("://").substringBefore("#").substringBefore("?")
            val decoded = if ('@' !in authority) decode(authority) else authority
            val credentials = decoded.substringBeforeLast("@", "")
            require(credentials.isNotBlank()) { "missing_credentials" }
            val plain = if (':' in credentials) credentials else decode(credentials)
            require(plain.substringBefore(":").isNotBlank() && plain.substringAfter(":", "").isNotBlank()) { "missing_credentials" }
        } else {
            val uri = URI(raw)
            require(!uri.rawUserInfo.isNullOrBlank()) { "missing_credentials" }
        }
    }

    private fun decode(value: String): String {
        val normalized = value.filterNot { it.isWhitespace() }.replace('-', '+').replace('_', '/')
        val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
        return String(Base64.getDecoder().decode(padded), StandardCharsets.UTF_8)
    }
}
