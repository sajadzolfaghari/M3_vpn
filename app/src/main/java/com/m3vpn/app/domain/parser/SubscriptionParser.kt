package com.m3vpn.app.domain.parser

import java.net.URI
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.security.MessageDigest
import org.json.JSONObject

data class SubscriptionParseResult(
    val servers: List<ParsedServerConfig>,
    val rejectedCount: Int,
    val duplicateCount: Int,
    val rejectionReasons: Map<String, Int> = emptyMap(),
    val protocolCounts: Map<String, Int> = emptyMap()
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
        val reasons = mutableMapOf<String, Int>()
        val protocols = mutableMapOf<String, Int>()
        for (line in entries) {
            val candidate = line.trim()
            if (candidate.isEmpty() || candidate.startsWith("#")) continue
            val scheme = candidate.substringBefore("://", "").lowercase()
            val protocol = if (scheme == "ss") "shadowsocks" else scheme
            protocols[protocol] = (protocols[protocol] ?: 0) + 1
            val attempt = runCatching {
                require(isLink(candidate)) { "unsupported_protocol" }
                validate(candidate)
                ServerConfigParser.parse(if (candidate.startsWith("shadowsocks://", true)) "ss://" + candidate.substringAfter("://") else candidate)
            }
            val parsed = attempt.getOrNull()
            if (parsed == null) {
                val error = attempt.exceptionOrNull()!!
                val reason = when (error.message) {
                    "unsupported_protocol", "missing_credentials", "missing_host", "missing_server_host", "invalid_port", "invalid_server_port", "invalid_base64", "invalid_vmess_config", "invalid_server_uri" -> error.message!!
                    else -> "invalid_format"
                }
                reasons[reason] = (reasons[reason] ?: 0) + 1
                rejected++; continue
            }
            // Ignore display fragments; preserve every connection parameter and credential.
            val key = identityKey(candidate, protocol)
            val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(StandardCharsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            if (!seen.add(digest)) { duplicates++; continue }
            servers.add(parsed)
        }
        return SubscriptionParseResult(servers, rejected, duplicates, reasons.toMap(), protocols.toMap())
    }

    // Conservative identity: only normalize the SS alias and the two
    // unambiguous user-info encodings. Keep raw endpoint and query untouched.
    private fun identityKey(candidate: String, protocol: String): String {
        val raw = candidate.substringAfter("://").substringBefore("#")
        if (protocol != "shadowsocks") return protocol + "://" + raw
        val authority = raw.substringBefore("?")
        if ('@' !in authority) return protocol + "://" + raw
        val user = authority.substringBeforeLast("@")
        val plain = if (':' in user) user else runCatching { decode(user) }.getOrNull()
        if (plain.isNullOrBlank() || '%' in user || '?' in plain || '@' in plain) {
            return protocol + "://" + raw
        }
        val suffix = raw.substring(authority.length)
        return protocol + "://" + plain + "@" + authority.substringAfterLast("@") + suffix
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
            val uri = URI(raw.substringBefore("#"))
            require(!uri.rawUserInfo.isNullOrBlank()) { "missing_credentials" }
            require(!uri.host.isNullOrBlank()) { "missing_host" }
            require(uri.port in 1..65535) { "invalid_port" }
        }
    }

    private fun decode(value: String): String {
        val normalized = value.filterNot { it.isWhitespace() }.replace('-', '+').replace('_', '/')
        val padded = normalized + "=".repeat((4 - normalized.length % 4) % 4)
        return String(Base64.getDecoder().decode(padded), StandardCharsets.UTF_8)
    }
}
