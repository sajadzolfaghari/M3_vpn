package com.m3vpn.app.domain.model

data class Subscription(
    val id: String,
    val name: String,
    val url: String = "",
    val updatedAt: Long? = null,
    val serverCount: Int = 0
)
