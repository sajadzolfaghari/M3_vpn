package com.m3vpn.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    @ColumnInfo(name = "url_ciphertext") val urlCiphertext: ByteArray,
    @ColumnInfo(name = "url_nonce") val urlNonce: ByteArray,
    val lastSuccessAt: Long? = null,
    val lastErrorCode: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)
