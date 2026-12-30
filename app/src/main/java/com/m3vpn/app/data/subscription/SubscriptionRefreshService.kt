package com.m3vpn.app.data.subscription

import androidx.room.withTransaction
import com.m3vpn.app.data.local.M3VpnDatabase
import com.m3vpn.app.data.local.entity.ServerEntity
import com.m3vpn.app.data.local.entity.ServerSubscriptionCrossRef
import com.m3vpn.app.data.security.SecretCipher
import com.m3vpn.app.domain.parser.ParsedServerConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.net.URI
import java.security.MessageDigest
import java.util.Base64
import org.json.JSONObject

data class RefreshResult(val subscriptionId: String, val serverCount: Int = 0, val rejectedCount: Int = 0, val duplicateCount: Int = 0, val errorCode: String? = null, val rejectionReasons: Map<String, Int> = emptyMap(), val protocolCounts: Map<String, Int> = emptyMap())

class SubscriptionRefreshService(
    private val database: M3VpnDatabase,
    private val cipher: SecretCipher,
    private val fetcher: SubscriptionFetcher = SubscriptionFetcher(),
    private val clock: () -> Long = System::currentTimeMillis
) {
    suspend fun refresh(id: String): RefreshResult = withContext(Dispatchers.IO) {
        try {
            val sub = database.subscriptionDao().getById(id) ?: return@withContext RefreshResult(id, errorCode = "not_found")
            val parsed = fetcher.fetch(cipher.decrypt(sub.urlCiphertext, sub.urlNonce))
            // Encrypt before opening the transaction. No existing data is changed on fetch or preparation failure.
            val prepared = parsed.servers.map { config ->
                val fingerprint = fingerprint(config.rawConfig)
                val secret = cipher.encrypt(config.rawConfig)
                val (host, port) = endpoint(config)
                ServerEntity(id = "sub-" + fingerprint.joinToString("") { HEX[(it.toInt() and 255) ushr 4].toString() + HEX[it.toInt() and 15] },
                    displayName = config.suggestedName, protocol = config.protocol, host = host, port = port,
                    configCiphertext = secret.ciphertext, configNonce = secret.nonce,
                    fingerprint = fingerprint, isManual = false, createdAt = clock(), updatedAt = clock())
            }
            database.withTransaction {
                val current = database.subscriptionDao().getById(id) ?: error("subscription_removed")
                check(current.updatedAt == sub.updatedAt && current.urlCiphertext.contentEquals(sub.urlCiphertext) && current.urlNonce.contentEquals(sub.urlNonce))
                val links = database.serverSubscriptionDao()
                val servers = database.serverDao()
                val old = links.serverIdsForSubscription(id)
                for (row in prepared) {
                    if (servers.getById(row.id) == null) servers.upsert(row)
                    links.addLink(ServerSubscriptionCrossRef(row.id, id))
                }
                val next = prepared.map { it.id }.toSet()
                for (oldId in old.filterNot { it in next }) {
                    links.removeLink(oldId, id)
                    links.deleteIfUnowned(oldId)
                }
                database.subscriptionDao().upsert(current.copy(lastSuccessAt = clock(), lastErrorCode = null))
            }
            RefreshResult(id, prepared.size, parsed.rejectedCount, parsed.duplicateCount, rejectionReasons = parsed.rejectionReasons, protocolCounts = parsed.protocolCounts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val code = (e as? FetchFailure)?.code ?: "refresh_failed"
            RefreshResult(id, errorCode = code)
        }
    }

    private val HEX = "0123456789abcdef"

    suspend fun refreshAll(): List<RefreshResult> {
        val ids = database.subscriptionDao().observeAll().first().map { it.id }
        return ids.map { refresh(it) }
    }

    private fun fingerprint(raw: String): ByteArray {
        val scheme = raw.substringBefore("://").lowercase()
        val payload = raw.substringAfter("://").substringBefore("#")
        val key = if (scheme == "vmess") {
            val json = decode(payload.substringBefore("?"))
            val obj = JSONObject(json)
            obj.remove("ps")
            "vmess://" + obj.toString()
        } else scheme + "://" + payload
        return MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
    }

    private fun decode(value: String): String {
        val normalized = value.replace('-', '+').replace('_', '/')
        return String(Base64.getDecoder().decode(normalized + "=".repeat((4 - normalized.length % 4) % 4)), Charsets.UTF_8)
    }

    private fun endpoint(config: ParsedServerConfig): Pair<String, Int> {
        val raw = config.rawConfig
        if (config.protocol == "VMess") {
            val json = JSONObject(decode(raw.substringAfter("://").substringBefore("#").substringBefore("?")))
            return json.getString("add") to json.getInt("port")
        }
        var uri = URI(raw.substringBefore("#"))
        if (config.protocol == "Shadowsocks" && (uri.host == null || uri.port !in 1..65535)) {
            uri = URI("ss://" + decode(raw.substringAfter("://").substringBefore("#").substringBefore("?")))
        }
        require(!uri.host.isNullOrBlank() && uri.port in 1..65535)
        return uri.host to uri.port
    }
}
