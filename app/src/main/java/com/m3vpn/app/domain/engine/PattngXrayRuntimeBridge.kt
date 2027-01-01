package com.m3vpn.app.domain.engine

import android.content.Context
import org.json.JSONObject

internal interface PattngXrayRuntimeInvoker {
    fun initialize(context: Context)
    fun start(configurationJson: String, tunFileDescriptor: Int)
    fun stop()
    fun isRunning(): Boolean
    fun version(): String
}

sealed interface PattngRuntimeStartResult {
    data object Started : PattngRuntimeStartResult
    data object AlreadyRunning : PattngRuntimeStartResult
    data object InvalidConfiguration : PattngRuntimeStartResult
    data object Unavailable : PattngRuntimeStartResult
    data object Failed : PattngRuntimeStartResult
}

sealed interface PattngRuntimeStopResult {
    data object Stopped : PattngRuntimeStopResult
    data object AlreadyStopped : PattngRuntimeStopResult
    data object Unavailable : PattngRuntimeStopResult
    data object Failed : PattngRuntimeStopResult
}

/**
 * Lifecycle boundary for patterniha/AndroidLibXrayLite.
 *
 * Unlike the current libXray API-v3 bridge, this wrapper accepts the Android
 * TUN descriptor as a StartLoop argument and owns it through xray.tun.fd.
 * The caller must keep the original ParcelFileDescriptor open until stop().
 */
internal class PattngXrayRuntimeBridge(
    private val invoker: PattngXrayRuntimeInvoker,
) {
    @Synchronized
    fun start(
        context: Context,
        configuration: EngineConfiguration,
        tunFileDescriptor: Int,
    ): PattngRuntimeStartResult {
        if (tunFileDescriptor < 0 || !hasTunInbound(configuration.json)) {
            return PattngRuntimeStartResult.InvalidConfiguration
        }

        return try {
            invoker.initialize(context.applicationContext)
            if (invoker.isRunning()) return PattngRuntimeStartResult.AlreadyRunning

            invoker.start(configuration.json, tunFileDescriptor)
            if (invoker.isRunning()) {
                PattngRuntimeStartResult.Started
            } else {
                runCatching { invoker.stop() }
                PattngRuntimeStartResult.Failed
            }
        } catch (_: Exception) {
            runCatching { invoker.stop() }
            PattngRuntimeStartResult.Unavailable
        } catch (_: LinkageError) {
            runCatching { invoker.stop() }
            PattngRuntimeStartResult.Unavailable
        }
    }

    @Synchronized
    fun stop(): PattngRuntimeStopResult {
        return try {
            if (!invoker.isRunning()) return PattngRuntimeStopResult.AlreadyStopped
            invoker.stop()
            if (!invoker.isRunning()) PattngRuntimeStopResult.Stopped else PattngRuntimeStopResult.Failed
        } catch (_: Exception) {
            PattngRuntimeStopResult.Unavailable
        } catch (_: LinkageError) {
            PattngRuntimeStopResult.Unavailable
        }
    }

    fun version(): String? = runCatching { invoker.version() }.getOrNull()

    private fun hasTunInbound(configurationJson: String): Boolean {
        return try {
            val root = JSONObject(configurationJson)
            val outbounds = root.optJSONArray("outbounds") ?: return false
            if (outbounds.length() == 0) return false
            val inbounds = root.optJSONArray("inbounds") ?: return false
            (0 until inbounds.length()).any { index ->
                inbounds.optJSONObject(index)?.optString("protocol") == "tun"
            }
        } catch (_: Exception) {
            false
        }
    }
}
