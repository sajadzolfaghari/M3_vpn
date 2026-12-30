package com.m3vpn.app.data.repository

import com.m3vpn.app.data.local.dao.ServerDao
import com.m3vpn.app.data.local.dao.ServerSubscriptionDao
import com.m3vpn.app.data.local.entity.ServerEntity
import com.m3vpn.app.data.local.entity.ServerSubscriptionCrossRef
import com.m3vpn.app.data.local.relation.ServerWithSubscriptions
import com.m3vpn.app.data.security.SecretCipher
import com.m3vpn.app.domain.model.Server
import com.m3vpn.app.domain.repository.ServerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.net.URI
import java.util.Base64

class RoomServerRepository(
    private val serverDao: ServerDao,
    private val relationDao: ServerSubscriptionDao,
    private val cipher: SecretCipher,
    private val clock: () -> Long = System::currentTimeMillis
) : ServerRepository {

    override fun observeServers(): Flow<List<Server>> = serverDao.observeAllWithSubscriptions().map { rows ->
        rows.map(::toDomain)
    }

    override fun observeServerSummaries(): Flow<List<Server>> = serverDao.observeServerList().map { rows ->
        rows.map { Server(id = it.id, name = it.displayName, protocol = it.protocol, config = "", favorite = it.favorite, isManual = it.isManual) }
    }.flowOn(Dispatchers.Default)

    override suspend fun getServer(id: String): Server? = runCatching {
        serverDao.getWithSubscriptions(id)?.let(::toDomain)
    }.getOrElse { throw RepositoryException("server_read_failed", it) }

    override suspend fun saveServer(server: Server, favorite: Boolean, isManual: Boolean) {
        try {
            val now = clock()
            val old = serverDao.getById(server.id)
            val encrypted = cipher.encrypt(server.config)
            serverDao.upsert(
                ServerEntity(
                    id = server.id,
                    displayName = server.name,
                    protocol = server.protocol,
                    host = endpoint(server.config).first,
                    port = endpoint(server.config).second,
                    configCiphertext = encrypted.ciphertext,
                    configNonce = encrypted.nonce,
                    favorite = favorite,
                    isManual = isManual,
                    createdAt = old?.createdAt ?: now,
                    updatedAt = now
                )
            )
            old?.let { previous ->
                val oldSubscription = serverDao.getWithSubscriptions(server.id)
                    ?.subscriptions?.firstOrNull()?.id
                if (oldSubscription != null && oldSubscription != server.subscriptionId) {
                    relationDao.removeLink(server.id, oldSubscription)
                }
            }
            server.subscriptionId?.let { relationDao.addLink(ServerSubscriptionCrossRef(server.id, it)) }
        } catch (error: Exception) {
            throw RepositoryException("server_save_failed", error)
        }
    }

    override suspend fun setFavorite(id: String, favorite: Boolean) {
        try {
            serverDao.updateFavorite(id, favorite, clock())
        } catch (error: Exception) {
            throw RepositoryException("server_favorite_update_failed", error)
        }
    }

    override suspend fun deleteServer(id: String) {
        try {
            serverDao.deleteById(id)
        } catch (error: Exception) {
            throw RepositoryException("server_delete_failed", error)
        }
    }

    private fun toDomain(entity: ServerEntity): Server = Server(
        id = entity.id,
        name = entity.displayName,
        protocol = entity.protocol,
        config = cipher.decrypt(entity.configCiphertext, entity.configNonce),
        favorite = entity.favorite,
        isManual = entity.isManual
    )

    private fun toDomain(relation: ServerWithSubscriptions): Server = toDomain(relation.server).copy(
        subscriptionId = relation.subscriptions.firstOrNull()?.id
    )

    private fun endpoint(raw: String): Pair<String, Int> = runCatching {
        if (raw.trimStart().startsWith("{")) {
            val root = JSONObject(raw)
            val outbounds = root.optJSONArray("outbounds")
            val outbound = outbounds?.optJSONObject(0) ?: return@runCatching "" to 0
            val settings = outbound.optJSONObject("settings") ?: return@runCatching "" to 0
            val vnext = settings.optJSONArray("vnext")?.optJSONObject(0)
            val server = settings.optJSONArray("servers")?.optJSONObject(0)
            val host = vnext?.optString("address").orEmpty().ifBlank { server?.optString("address").orEmpty() }
            val port = vnext?.optInt("port", 0) ?: server?.optInt("port", 0) ?: 0
            host to port
        } else if (raw.startsWith("vmess://")) {
            val payload = raw.substringAfter("://").substringBefore("#").substringBefore("?")
            val normalized = payload.replace('-', '+').replace('_', '/')
            val decoded = String(Base64.getDecoder().decode(normalized + "=".repeat((4-normalized.length%4)%4)))
            val json = JSONObject(decoded)
            json.optString("add") to json.optString("port").toIntOrNull().orZero()
        } else {
            val uri = URI(raw)
            uri.host.orEmpty() to uri.port.coerceAtLeast(0)
        }
    }.getOrDefault("" to 0)

    private fun Int?.orZero() = this ?: 0
}
