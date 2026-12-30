package com.m3vpn.app.data.local

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import com.m3vpn.app.data.local.entity.MeasurementEntity
import com.m3vpn.app.data.local.entity.ServerEntity
import com.m3vpn.app.data.local.entity.ServerSubscriptionCrossRef
import com.m3vpn.app.data.local.entity.SubscriptionEntity

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class M3VpnDatabaseTest {
    private lateinit var database: M3VpnDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            M3VpnDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createsInitialSchemaVersionOne() {
        assertEquals(1, database.openHelper.readableDatabase.version)
    }

    @Test
    fun serverAndSubscriptionCanBeLinkedAndCascadeDeleted() = runBlocking {
        val server = sampleServer()
        val secondServer = sampleServer().copy(id = "server-2")
        val subscription = sampleSubscription()
        database.serverDao().upsert(server)
        database.serverDao().upsert(secondServer)
        database.subscriptionDao().upsert(subscription)

        database.serverSubscriptionDao().addLink(
            ServerSubscriptionCrossRef(server.id, subscription.id)
        )
        database.serverSubscriptionDao().addLink(
            ServerSubscriptionCrossRef(secondServer.id, subscription.id)
        )

        val linked = database.serverDao().getWithSubscriptions(server.id)
        assertNotNull(linked)
        assertEquals(listOf(subscription.id), linked!!.subscriptions.map { it.id })

        database.serverDao().deleteById(server.id)

        assertNull(database.serverDao().getById(server.id))
        assertEquals(
            listOf(secondServer.id),
            database.subscriptionDao().getWithServers(subscription.id)!!.servers.map { it.id }
        )

        database.subscriptionDao().deleteById(subscription.id)
        assertEquals(
            emptyList<String>(),
            database.serverDao().getWithSubscriptions(secondServer.id)!!.subscriptions.map { it.id }
        )
    }

    @Test
    fun favoriteAndLatestMeasurementCanBeStored() = runBlocking {
        val server = sampleServer()
        database.serverDao().upsert(server)
        database.serverDao().updateFavorite(server.id, true, 200L)

        val favorite = database.serverDao().getById(server.id)
        assertEquals(true, favorite?.favorite)
        assertEquals(200L, favorite?.updatedAt)

        database.measurementDao().upsertLatest(
            MeasurementEntity(
                serverId = server.id,
                kind = "latency",
                value = 42.0,
                measuredAt = 300L,
                status = "success"
            )
        )
        database.measurementDao().upsertLatest(
            MeasurementEntity(
                serverId = server.id,
                kind = "latency",
                value = 52.0,
                measuredAt = 400L,
                status = "success"
            )
        )
        val measurements = database.measurementDao().observeForServer(server.id)
        val latest = measurements.first()
        assertEquals(1, latest.size)
        assertEquals(52.0, latest.single().value!!, 0.0)
    }

    private fun sampleServer() = ServerEntity(
        id = "server-1",
        displayName = "Test server",
        protocol = "VLESS",
        host = "example.com",
        port = 443,
        configCiphertext = byteArrayOf(1, 2, 3),
        configNonce = byteArrayOf(4, 5, 6),
        createdAt = 100L,
        updatedAt = 100L
    )

    private fun sampleSubscription() = SubscriptionEntity(
        id = "subscription-1",
        displayName = "Test subscription",
        urlCiphertext = byteArrayOf(7, 8, 9),
        urlNonce = byteArrayOf(10, 11, 12),
        createdAt = 100L,
        updatedAt = 100L
    )
}
