package com.m3vpn.app.engine.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.m3vpn.app.domain.model.AppError

/**
 * In-app command entry points. Call start only after VpnService.prepare()
 * has returned null or the user has granted the system VPN consent dialog.
 */
object AndroidVpnServiceCommands {
    const val MAX_CONFIG_BYTES = 128 * 1024

    fun start(context: Context, serverId: String, xrayConfigurationJson: String) {
        require(serverId.isNotBlank()) { "invalid_server_id" }
        require(xrayConfigurationJson.toByteArray(Charsets.UTF_8).size in 1..MAX_CONFIG_BYTES) {
            "invalid_vpn_configuration_size"
        }
        check(VpnService.prepare(context) == null) { "vpn_permission_required" }

        val intent = Intent(context, AndroidVpnService::class.java)
            .setAction(AndroidVpnService.ACTION_START)
            .putExtra(AndroidVpnService.EXTRA_SERVER_ID, serverId)
            .putExtra(AndroidVpnService.EXTRA_CONFIGURATION, xrayConfigurationJson)
        context.startForegroundService(intent)
    }

    fun pause(context: Context) {
        context.startService(Intent(context, AndroidVpnService::class.java).setAction(AndroidVpnService.ACTION_PAUSE))
    }

    fun resume(context: Context) {
        context.startForegroundService(
            Intent(context, AndroidVpnService::class.java).setAction(AndroidVpnService.ACTION_RESUME)
        )
    }

    fun stop(context: Context) {
        val intent = Intent(context, AndroidVpnService::class.java)
            .setAction(AndroidVpnService.ACTION_STOP)
        context.startService(intent)
    }

    fun ping(context: Context, serverId: String, host: String, port: Int) {
        require(serverId.isNotBlank() && host.isNotBlank() && port in 1..65535) {
            "invalid_ping_endpoint"
        }
        VpnConnectionEvents.publishPingLoading(context, serverId)
        val intent = Intent(context, AndroidVpnService::class.java)
            .setAction(AndroidVpnService.ACTION_PING)
            .putExtra(AndroidVpnService.EXTRA_SERVER_ID, serverId)
            .putExtra(AndroidVpnService.EXTRA_PING_HOST, host)
            .putExtra(AndroidVpnService.EXTRA_PING_PORT, port)
        context.startService(intent)
    }

    fun reportPingFailure(context: Context, serverId: String) {
        VpnConnectionEvents.publishPing(context, serverId, null)
    }

    /** Rehydrates UI state after its process is recreated without starting a tunnel. */
    fun query(context: Context) {
        val intent = Intent(context, AndroidVpnService::class.java)
            .setAction(AndroidVpnService.ACTION_QUERY_STATE)
        context.startService(intent)
    }

    fun reportError(context: Context, serverId: String?, error: AppError) {
        VpnConnectionEvents.publish(
            context = context,
            state = VpnConnectionEvents.STATE_ERROR,
            serverId = serverId,
            errorCode = error.name
        )
    }
}
