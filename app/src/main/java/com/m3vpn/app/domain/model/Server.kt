package com.m3vpn.app.domain.model

data class Server(
    val id: String,
    val name: String,
    val protocol: String,
    val subscriptionId: String? = null,
    val config: String = "",
    val favorite: Boolean = false,
    val isManual: Boolean = true
)
