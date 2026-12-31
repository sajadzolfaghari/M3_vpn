package com.m3vpn.app.engine.vpn

import android.content.Context
import android.content.Intent

/** Package-scoped, secret-free lifecycle and latency events between runtime and UI. */
object VpnConnectionEvents {
    const val ACTION_STATE_CHANGED = "com.m3vpn.app.action.CONNECTION_STATE_CHANGED"
    const val EXTRA_STATE = "com.m3vpn.app.extra.CONNECTION_STATE"
    const val EXTRA_SERVER_ID = "com.m3vpn.app.extra.SERVER_ID"
    const val EXTRA_ERROR_CODE = "com.m3vpn.app.extra.ERROR_CODE"
    const val EXTRA_CONNECTED_AT = "com.m3vpn.app.extra.CONNECTED_AT"
    const val EXTRA_PING_RESULT = "com.m3vpn.app.extra.PING_RESULT"
    const val EXTRA_PING_LOADING = "com.m3vpn.app.extra.PING_LOADING"
    const val EXTRA_PING_SUCCESS = "com.m3vpn.app.extra.PING_SUCCESS"
    const val EXTRA_PING_MS = "com.m3vpn.app.extra.PING_MS"

    const val STATE_IDLE = "idle"
    const val STATE_CONNECTING = "connecting"
    const val STATE_CONNECTED = "connected"
    const val STATE_PAUSED = "paused"
    const val STATE_DISCONNECTING = "disconnecting"
    const val STATE_ERROR = "error"

    fun publish(
        context: Context,
        state: String,
        serverId: String? = null,
        errorCode: String? = null,
        connectedAt: Long? = null
    ) {
        val intent = Intent(ACTION_STATE_CHANGED)
            .setPackage(context.packageName)
            .putExtra(EXTRA_STATE, state)
        serverId?.let { intent.putExtra(EXTRA_SERVER_ID, it) }
        errorCode?.let { intent.putExtra(EXTRA_ERROR_CODE, it) }
        connectedAt?.let { intent.putExtra(EXTRA_CONNECTED_AT, it) }
        context.sendBroadcast(intent)
    }

    fun publishPingLoading(context: Context, serverId: String) {
        context.sendBroadcast(
            Intent(ACTION_STATE_CHANGED)
                .setPackage(context.packageName)
                .putExtra(EXTRA_PING_RESULT, true)
                .putExtra(EXTRA_PING_LOADING, true)
                .putExtra(EXTRA_SERVER_ID, serverId)
        )
    }

    fun publishPing(context: Context, serverId: String, latencyMs: Long?) {
        context.sendBroadcast(
            Intent(ACTION_STATE_CHANGED)
                .setPackage(context.packageName)
                .putExtra(EXTRA_PING_RESULT, true)
                .putExtra(EXTRA_SERVER_ID, serverId)
                .putExtra(EXTRA_PING_SUCCESS, latencyMs != null)
                .putExtra(EXTRA_PING_MS, latencyMs ?: -1L)
        )
    }
}
