package com.m3vpn.app.presentation.subscription

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.m3vpn.app.data.local.M3VpnDatabase
import com.m3vpn.app.data.security.EncryptedSecret
import com.m3vpn.app.data.security.SecretCipher
import com.m3vpn.app.data.subscription.SubscriptionRefreshService
import com.m3vpn.app.domain.model.Subscription
import com.m3vpn.app.domain.repository.SubscriptionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubscriptionScreenTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: M3VpnDatabase
    private val subscriptions = MutableStateFlow<List<Subscription>>(emptyList())
    private val cipher = object : SecretCipher {
        override fun encrypt(plainText: String) = EncryptedSecret(plainText.toByteArray(), byteArrayOf())
        override fun decrypt(ciphertext: ByteArray, nonce: ByteArray) = String(ciphertext)
    }
    private val repository = object : SubscriptionRepository {
        override fun observeSubscriptions(): Flow<List<Subscription>> = subscriptions
        override suspend fun addSubscription(subscription: Subscription) {
            subscriptions.value = subscriptions.value + subscription
        }
        override suspend fun updateSubscription(id: String, name: String, url: String) {}
        override suspend fun deleteSubscription(id: String) {
            subscriptions.value = subscriptions.value.filterNot { it.id == id }
        }
        override suspend fun containsUrl(url: String) = subscriptions.value.any { it.url == url }
    }
    @Before fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, M3VpnDatabase::class.java).build()
        compose.setContent { SubscriptionScreen(repository, SubscriptionRefreshService(db, cipher)) }
    }
    @After fun cleanup() { db.close() }

    private fun setCount(count: Int) {
        subscriptions.value = (1..count).map { Subscription("$it", "Sub $it", "https://example.com/$it") }
        compose.waitForIdle()
    }
    private fun checkAddOpensDialog() {
        compose.onNodeWithTag("subscription_add").assertIsDisplayed().performClick()
        compose.onNodeWithText("Add subscription link").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("subscription_add").assertIsDisplayed()
    }
    @Test fun addRemainsVisibleAcrossCountsScrollAndEmptyState() {
        checkAddOpensDialog()
        setCount(1)
        checkAddOpensDialog()
        setCount(3)
        checkAddOpensDialog()
        setCount(20)
        compose.onNodeWithTag("subscription_list").performTouchInput { swipeUp() }
        checkAddOpensDialog()
        setCount(0)
        checkAddOpensDialog()
    }
}
