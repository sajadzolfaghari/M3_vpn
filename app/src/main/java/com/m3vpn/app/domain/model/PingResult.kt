package com.m3vpn.app.domain.model

data class PingResult(
    val serverId: String? = null,
    val latencyMs: Long? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
)
