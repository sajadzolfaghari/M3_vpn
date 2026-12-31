package com.m3vpn.app.data.repository

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.m3vpn.app.domain.model.AppError
import com.m3vpn.app.domain.model.ConnectionState
import com.m3vpn.app.domain.repository.ConnectionRepository
import com.m3vpn.app.engine.vpn.VpnConnectionEvents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Receives package-scoped, credential-free lifecycle events from :xray_runtime.
 * The repository lives for the lifetime of the UI application process.
 */
class BroadcastConnectionRepository(context: Context) : ConnectionRepository {
    private val appContext = context.applicationContext
    private val mutableState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    override val state = mutableState.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != VpnConnectionEvents.ACTION_STATE_CHANGED) return
            val serverId = intent.getStringExtra(VpnConnectionEvents.EXTRA_SERVER_ID)
            mutableState.value = when (intent.getStringExtra(VpnConnectionEvents.EXTRA_STATE)) {
                VpnConnectionEvents.STATE_CONNECTING ->
                    serverId?.let { ConnectionState.Connecting(it) } ?: ConnectionState.Idle
                VpnConnectionEvents.STATE_CONNECTED ->
                    serverId?.let {
                        ConnectionState.Connected(
                            serverId = it,
                            since = intent.getLongExtra(
                                VpnConnectionEvents.EXTRA_CONNECTED_AT,
                                System.currentTimeMillis()
                            )
                        )
                    } ?: ConnectionState.Idle
                VpnConnectionEvents.STATE_DISCONNECTING -> ConnectionState.Disconnecting
                VpnConnectionEvents.STATE_ERROR -> {
                    val error = intent.getStringExtra(VpnConnectionEvents.EXTRA_ERROR_CODE)
                        ?.let { runCatching { AppError.valueOf(it) }.getOrNull() }
                        ?: AppError.EngineFailure
                    ConnectionState.Error(error)
                }
                VpnConnectionEvents.STATE_IDLE -> ConnectionState.Idle
                else -> mutableState.value
            }
        }
    }

    init {
        val filter = IntentFilter(VpnConnectionEvents.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            appContext.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appContext.registerReceiver(receiver, filter)
        }
    }
}
