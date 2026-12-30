package com.m3vpn.app.domain.engine

import org.json.JSONObject

/** Structural preflight only; never substitutes for native core validation. */
object EngineConfigPreflight {
    private val supported = setOf("vless", "vmess", "trojan", "shadowsocks")

    fun check(config: EngineConfiguration): PreflightResult {
        return try {
        val root = JSONObject(config.json.trim().also { require(it.startsWith("{") && it.endsWith("}")) })
        val outbounds = root.optJSONArray("outbounds") ?: return PreflightResult.MissingOutbounds
        if (outbounds.length() == 0) return PreflightResult.MissingOutbounds
        val protocols = (0 until outbounds.length()).map {
            outbounds.optJSONObject(it)?.optString("protocol").orEmpty()
        }
        if (protocols.any { it.isBlank() }) return PreflightResult.Malformed
        if (protocols.none { it in supported }) PreflightResult.Unsupported
        else PreflightResult.RequiresNativeValidation
    } catch (_: Exception) {
        PreflightResult.Malformed
        }
    }
}

enum class PreflightResult { Malformed, MissingOutbounds, Unsupported, RequiresNativeValidation }
