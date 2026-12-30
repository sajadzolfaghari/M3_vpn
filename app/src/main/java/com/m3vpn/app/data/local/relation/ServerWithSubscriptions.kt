package com.m3vpn.app.data.local.relation

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation
import com.m3vpn.app.data.local.entity.ServerEntity
import com.m3vpn.app.data.local.entity.ServerSubscriptionCrossRef
import com.m3vpn.app.data.local.entity.SubscriptionEntity

data class ServerWithSubscriptions(
    @Embedded val server: ServerEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = ServerSubscriptionCrossRef::class,
            parentColumn = "serverId",
            entityColumn = "subscriptionId"
        )
    )
    val subscriptions: List<SubscriptionEntity>
)
