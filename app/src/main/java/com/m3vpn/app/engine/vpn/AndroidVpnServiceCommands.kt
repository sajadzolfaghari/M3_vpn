package com.m3vpn.app.engine.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService

/**
 * In-app command entry points. Call start only after VpnService.prepare()
 * has returned null or the user has granted the system VPN consent dialog.
 */
object AndroidVpnServiceCommands {
    const val MAX_CONFIG_BYTES = 128 * 1024

    fun start(context: Context, xrayConfigurationJson: String) {
        require(xrayConfigurationJson.toByteArray(Charsets.UTF_8).size in 1..MAX_CONFIG_BYTES) {
            "invalid_vpn_configuration_size"
        }
        check(VpnService.prepare(context) == null) { "vpn_permission_required" }

        val intent = Intent(context, AndroidVpnService::class.java)
            .setAction(AndroidVpnService.ACTION_START)
            .putExtra(AndroidVpnService.EXTRA_CONFIGURATION, xrayConfigurationJson)
        context.startForegroundService(intent)
    }

    fun stop(context: Context) {
        val intent = Intent(context, AndroidVpnService::class.java)
            .setAction(AndroidVpnService.ACTION_STOP)
        context.startService(intent)
    }
}
