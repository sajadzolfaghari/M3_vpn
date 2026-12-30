package com.m3vpn.app.data.repository

import com.m3vpn.app.data.local.dao.SubscriptionDao
import com.m3vpn.app.data.local.M3VpnDatabase
import androidx.room.withTransaction
import com.m3vpn.app.data.local.entity.SubscriptionEntity
import com.m3vpn.app.data.security.SecretCipher
import com.m3vpn.app.domain.model.Subscription
import com.m3vpn.app.domain.repository.SubscriptionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import java.net.URI

class RoomSubscriptionRepository(
    private val subscriptionDao: SubscriptionDao,
    private val cipher: SecretCipher,
    private val database: M3VpnDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) : SubscriptionRepository {
    override fun observeSubscriptions(): Flow<List<Subscription>> =
        combine(subscriptionDao.observeAll(), subscriptionDao.observeServerCounts()) { rows, counts ->
            val byId = counts.associate { it.subscriptionId to it.serverCount }
            rows.map { toDomain(it).copy(serverCount = byId[it.id] ?: 0) }
        }

    override suspend fun addSubscription(subscription: Subscription) {
        try {
            val url = subscription.url.trim()
            val parsed = URI(url)
            require(parsed.scheme.equals("https", true) && !parsed.host.isNullOrBlank()) {
                "invalid_subscription_url"
            }
            if (containsUrl(url)) throw IllegalArgumentException("duplicate_subscription_url")
            val now = clock()
            val encrypted = cipher.encrypt(url)
            subscriptionDao.upsert(
                SubscriptionEntity(
                    id = subscription.id,
                    displayName = subscription.name.trim().ifBlank { parsed.host },
                    urlCiphertext = encrypted.ciphertext,
                    urlNonce = encrypted.nonce,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } catch (error: Exception) {
            throw RepositoryException(
                if (error.message == "duplicate_subscription_url") "duplicate_subscription_url"
                else "subscription_save_failed",
                error
            )
        }
    }

    override suspend fun updateSubscription(id: String, name: String, url: String) {
        try {
            val normalized = url.trim()
            val parsed = URI(normalized)
            require(parsed.scheme.equals("https", true) && !parsed.host.isNullOrBlank())
            val rows = subscriptionDao.observeAll().first()
            require(rows.any { it.id == id })
            if (rows.any { it.id != id && cipher.decrypt(it.urlCiphertext, it.urlNonce).equals(normalized, true) }) throw IllegalArgumentException("duplicate_subscription_url")
            val encrypted = cipher.encrypt(normalized)
            check(subscriptionDao.updateDetails(id, name.trim().ifBlank { parsed.host }, encrypted.ciphertext, encrypted.nonce, clock()) == 1)
        } catch (error: Exception) {
            throw RepositoryException(if (error.message == "duplicate_subscription_url") "duplicate_subscription_url" else "subscription_save_failed", error)
        }
    }

    override suspend fun deleteSubscription(id: String) {
        try {
            database.withTransaction {
                val links = database.serverSubscriptionDao()
                val ids = links.serverIdsForSubscription(id)
                subscriptionDao.deleteById(id)
                for (serverId in ids) links.deleteIfUnowned(serverId)
                // Also repair unowned imported rows left by older versions.
                links.deleteAllUnownedImported()
            }
        } catch (error: Exception) {
            throw RepositoryException("subscription_delete_failed", error)
        }
    }

    override suspend fun containsUrl(url: String): Boolean = try {
        subscriptionDao.observeAll().let { flow ->
            flow.map { rows -> rows.any { cipher.decrypt(it.urlCiphertext, it.urlNonce).equals(url.trim(), true) } }
                .first()
        }
    } catch (error: Exception) {
        throw RepositoryException("subscription_lookup_failed", error)
    }

    private fun toDomain(entity: SubscriptionEntity): Subscription {
        val url = cipher.decrypt(entity.urlCiphertext, entity.urlNonce)
        val host = runCatching { URI(url).host }.getOrNull().orEmpty()
        return Subscription(
            id = entity.id,
            name = entity.displayName.ifBlank { host },
            url = url,
            updatedAt = entity.lastSuccessAt
        )
    }
}
