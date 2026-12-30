package com.m3vpn.app.data.repository

import androidx.room.Room
import com.m3vpn.app.data.local.M3VpnDatabase
import com.m3vpn.app.data.security.EncryptedSecret
import com.m3vpn.app.data.security.SecretCipher
import com.m3vpn.app.domain.model.Server
import com.m3vpn.app.domain.model.Subscription
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomRepositoryTest {
    private lateinit var database: M3VpnDatabase
    private lateinit var cipher: SecretCipher
    private lateinit var servers: RoomServerRepository
    private lateinit var subscriptions: RoomSubscriptionRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            M3VpnDatabase::class.java
        ).allowMainThreadQueries().build()
        cipher = TestCipher()
        servers = RoomServerRepository(
            database.serverDao(),
            database.serverSubscriptionDao(),
            cipher,
            clock = { 100L }
        )
        subscriptions = RoomSubscriptionRepository(
            database.subscriptionDao(),
            cipher,
            database,
            clock = { 100L }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun serverCrudFavoriteAndEncryptedConfigWork() = runBlocking {
        val raw = "vless://secret-token@example.com:443#test"
        val server = Server("s1", "Test", "VLESS", config = raw)
        servers.saveServer(server)
        assertEquals(raw, servers.observeServers().first().single().config)
        servers.setFavorite("s1", true)
        val saved = database.serverDao().getById("s1")!!
        assertTrue(saved.favorite)
        assertFalse(saved.configCiphertext.contentEquals(raw.toByteArray()))
        assertEquals("example.com", saved.host)
        servers.deleteServer("s1")
        assertTrue(servers.observeServers().first().isEmpty())
    }

    @Test
    fun subscriptionUrlIsEncryptedAndDuplicateIsRejected() = runBlocking {
        val url = "https://example.com/private-subscription-token"
        subscriptions.addSubscription(Subscription("sub1", "Example", url))
        assertTrue(subscriptions.containsUrl(url))
        val row = database.subscriptionDao().getById("sub1")!!
        assertFalse(row.urlCiphertext.contentEquals(url.toByteArray()))
        assertEquals(url, subscriptions.observeSubscriptions().first().single().url)

        val duplicate = runCatching {
            subscriptions.addSubscription(Subscription("sub2", "Duplicate", url))
        }.exceptionOrNull()
        assertTrue(duplicate is RepositoryException)
        assertNotEquals("subscription_save_failed", (duplicate as RepositoryException).message)
    }

    @Test
    fun subscriptionEditPreservesIdentityAndRejectsDuplicateUrl() = runBlocking {
        val url = "https://example.com/old"
        subscriptions.addSubscription(Subscription("sub1", "", url))
        subscriptions.addSubscription(Subscription("sub2", "Other", "https://example.com/other"))
        val original = database.subscriptionDao().getById("sub1")!!
        assertEquals("example.com", original.displayName)
        subscriptions.updateSubscription("sub1", "  Gemini - VIP  ", url)
        assertEquals("Gemini - VIP", database.subscriptionDao().getById("sub1")!!.displayName)
        subscriptions.updateSubscription("sub1", "Developer", "https://example.com/new")
        val updated = database.subscriptionDao().getById("sub1")!!
        assertEquals(original.createdAt, updated.createdAt)
        assertEquals("Developer", updated.displayName)
        assertEquals("https://example.com/new", subscriptions.observeSubscriptions().first { rows -> rows.any { it.url.endsWith("/new") } }.first { it.id == "sub1" }.url)
        assertTrue(runCatching { subscriptions.updateSubscription("sub1", "Conflict", "https://example.com/other") }.exceptionOrNull() is RepositoryException)
        assertEquals("Developer", database.subscriptionDao().getById("sub1")!!.displayName)
        subscriptions.updateSubscription("sub1", "", url)
        assertEquals("example.com", database.subscriptionDao().getById("sub1")!!.displayName)
    }

    @Test
    fun deletingSubscriptionRemovesItsRows() = runBlocking {
        subscriptions.addSubscription(Subscription("sub1", "Example", "https://example.com/sub"))
        subscriptions.deleteSubscription("sub1")
        assertTrue(subscriptions.observeSubscriptions().first().isEmpty())
    }

    @Test
    fun deletingSubscriptionPrunesOnlyUnownedImportedServers() = runBlocking {
        subscriptions.addSubscription(Subscription("sub1", "One", "https://example.com/one"))
        subscriptions.addSubscription(Subscription("sub2", "Two", "https://example.com/two"))
        val raw = "vless://user@example.com:443#test"
        servers.saveServer(Server("owned", "Owned", "VLESS", config = raw, isManual = false), isManual = false)
        servers.saveServer(Server("shared", "Shared", "VLESS", config = raw, isManual = false), isManual = false)
        servers.saveServer(Server("manual", "Manual", "VLESS", config = raw))
        servers.saveServer(Server("legacy", "Legacy orphan", "VLESS", config = raw, isManual = false), isManual = false)
        val links = database.serverSubscriptionDao()
        links.addLink(com.m3vpn.app.data.local.entity.ServerSubscriptionCrossRef("owned", "sub1"))
        links.addLink(com.m3vpn.app.data.local.entity.ServerSubscriptionCrossRef("shared", "sub1"))
        links.addLink(com.m3vpn.app.data.local.entity.ServerSubscriptionCrossRef("shared", "sub2"))
        subscriptions.deleteSubscription("sub1")
        assertEquals(setOf("shared", "manual"), servers.observeServers().first().map { it.id }.toSet())
        subscriptions.deleteSubscription("sub2")
        assertEquals(setOf("manual"), servers.observeServers().first().map { it.id }.toSet())
    }

    private class TestCipher : SecretCipher {
        override fun encrypt(plainText: String): EncryptedSecret {
            val bytes = plainText.toByteArray().reversedArray()
            return EncryptedSecret(bytes, byteArrayOf(1, 2, 3))
        }

        override fun decrypt(ciphertext: ByteArray, nonce: ByteArray): String =
            ciphertext.reversedArray().toString(Charsets.UTF_8)
    }
}
