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
    fun deletingSubscriptionRemovesItsRows() = runBlocking {
        subscriptions.addSubscription(Subscription("sub1", "Example", "https://example.com/sub"))
        subscriptions.deleteSubscription("sub1")
        assertTrue(subscriptions.observeSubscriptions().first().isEmpty())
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
