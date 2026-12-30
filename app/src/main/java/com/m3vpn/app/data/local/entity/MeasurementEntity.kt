package com.m3vpn.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "measurements",
    primaryKeys = ["serverId", "kind"],
    foreignKeys = [
        ForeignKey(
            entity = ServerEntity::class,
            parentColumns = ["id"],
            childColumns = ["serverId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["measuredAt"])]
)
data class MeasurementEntity(
    val serverId: String,
    val kind: String,
    val value: Double?,
    val measuredAt: Long,
    val status: String
)
