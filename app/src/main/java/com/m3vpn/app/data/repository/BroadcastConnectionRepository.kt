package com.m3vpn.app.data.repository

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import com.m3vpn.app.domain.model.AppError
import com.m3vpn.app.domain.model.ConnectionState
import com.m3vpn.app.domain.model.PingResult
import com.m3vpn.app.domain.repository.ConnectionRepository
import com.m3vpn.app.engine.vpn.VpnConnectionEvents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Receives package-scoped, credential-free lifecycle and ping events from :xray_runtime.
 */
class BroadcastConnectionRepository(context: Context) : ConnectionRepository {
    private val appContext = context.applicationContext
    private val mutableState = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    private val mutablePing = MutableStateFlow(PingResult())
    override val state = mutableState.asStateFlow()
    override val ping = mutablePing.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != VpnConnectionEvents.ACTION_STATE_CHANGED) return
            val serverId = intent.getStringExtra(VpnConnectionEvents.EXTRA_SERVER_ID)
            if (intent.getBooleanExtra(VpnConnectionEvents.EXTRA_PING_RESULT, false)) {
                val loading = intent.getBooleanExtra(VpnConnectionEvents.EXTRA_PING_LOADING, false)
                val success = intent.getBooleanExtra(VpnConnectionEvents.EXTRA_PING_SUCCESS, false)
                mutablePing.value = PingResult(
                    serverId = serverId,
                    latencyMs = if (success) intent.getLongExtra(VpnConnectionEvents.EXTRA_PING_MS, -1L) else null,
                    loading = loading,
                    failed = !loading && !success
                )
            }
            when (intent.getStringExtra(VpnConnectionEvents.EXTRA_STATE)) {
                VpnConnectionEvents.STATE_CONNECTING ->
                    serverId?.let { mutableState.value = ConnectionState.Connecting(it) }
                VpnConnectionEvents.STATE_CONNECTED ->
                    serverId?.let {
                        mutableState.value = ConnectionState.Connected(
                            serverId = it,
                            since = intent.getLongExtra(
                                VpnConnectionEvents.EXTRA_CONNECTED_AT,
                                System.currentTimeMillis()
                            )
                        )
                    }
                VpnConnectionEvents.STATE_PAUSED ->
                    serverId?.let { mutableState.value = ConnectionState.Paused(it) }
                VpnConnectionEvents.STATE_DISCONNECTING -> mutableState.value = ConnectionState.Disconnecting
                VpnConnectionEvents.STATE_ERROR -> {
                    val error = intent.getStringExtra(VpnConnectionEvents.EXTRA_ERROR_CODE)
                        ?.let { runCatching { AppError.valueOf(it) }.getOrNull() }
                        ?: AppError.EngineFailure
                    mutableState.value = ConnectionState.Error(error)
                }
                VpnConnectionEvents.STATE_IDLE -> mutableState.value = ConnectionState.Idle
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
