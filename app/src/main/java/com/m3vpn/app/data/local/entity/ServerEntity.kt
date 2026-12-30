package com.m3vpn.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "servers")
data class ServerEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val protocol: String,
    val host: String,
    val port: Int,
    @ColumnInfo(name = "config_ciphertext") val configCiphertext: ByteArray,
    @ColumnInfo(name = "config_nonce") val configNonce: ByteArray,
    val fingerprint: ByteArray? = null,
    val favorite: Boolean = false,
    val isManual: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long
)
