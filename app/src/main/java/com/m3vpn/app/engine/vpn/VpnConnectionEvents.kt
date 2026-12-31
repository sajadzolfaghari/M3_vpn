package com.m3vpn.app.engine.vpn

import android.content.Context
import android.content.Intent

/** Package-scoped, secret-free state events between the VPN runtime and UI process. */
object VpnConnectionEvents {
    const val ACTION_STATE_CHANGED = "com.m3vpn.app.action.CONNECTION_STATE_CHANGED"
    const val EXTRA_STATE = "com.m3vpn.app.extra.CONNECTION_STATE"
    const val EXTRA_SERVER_ID = "com.m3vpn.app.extra.SERVER_ID"
    const val EXTRA_ERROR_CODE = "com.m3vpn.app.extra.ERROR_CODE"
    const val EXTRA_CONNECTED_AT = "com.m3vpn.app.extra.CONNECTED_AT"

    const val STATE_IDLE = "idle"
    const val STATE_CONNECTING = "connecting"
    const val STATE_CONNECTED = "connected"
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
}
