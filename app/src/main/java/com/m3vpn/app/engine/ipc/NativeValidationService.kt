package com.m3vpn.app.engine.ipc

import android.app.Service
import android.content.Intent
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import com.m3vpn.app.domain.engine.EngineConfigPreflight
import com.m3vpn.app.domain.engine.EngineConfiguration
import com.m3vpn.app.domain.engine.PreflightResult
import com.m3vpn.app.domain.engine.LibXrayValidationBridge
import com.m3vpn.app.domain.engine.ReflectiveLibXrayInvoker
import com.m3vpn.app.domain.engine.NativeValidationResult
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Same UID, separate process; never accepts external bindings. */
open class NativeValidationService : Service() {
    private val worker = Executors.newSingleThreadExecutor()
    private val watchdog = Executors.newSingleThreadScheduledExecutor()
    private val busy = AtomicBoolean(false)
    private val incoming = Messenger(Handler(Looper.getMainLooper()) { message ->
        if (message.what != REQUEST) return@Handler false
        val reply = message.replyTo ?: return@Handler true
        val config = message.data.getString(CONFIG)
        if (config == null || config.toByteArray(Charsets.UTF_8).size > MAX_BYTES) {
            sendResult(reply, NativeValidationResult.UNAVAILABLE)
            return@Handler true
        }
        // Never queue a second request behind a potentially blocked native call.
        if (!busy.compareAndSet(false, true)) {
            sendResult(reply, NativeValidationResult.UNAVAILABLE)
            return@Handler true
        }
        val settled = AtomicBoolean(false)
        val deadline = watchdog.schedule({
            if (settled.compareAndSet(false, true)) {
                // This service is declared in :xray_validation. Do not kill the app process.
                Process.killProcess(Process.myPid())
            }
        }, HARD_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        fun finish(result: NativeValidationResult) {
            if (settled.compareAndSet(false, true)) {
                deadline.cancel(false)
                busy.set(false)
                sendResult(reply, result)
            }
        }
        try {
            worker.execute {
                try {
                    // Debug-only JNI is present only when the checksum-gated AAR opt-in is enabled.
                    val result = validateForRequest(config)
                    finish(result)
                } catch (_: Exception) {
                    finish(NativeValidationResult.UNAVAILABLE)
                } catch (_: LinkageError) {
                    finish(NativeValidationResult.UNAVAILABLE)
                }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            finish(NativeValidationResult.UNAVAILABLE)
        }
        true
    })

    /**
     * The AAR is added only to Debug builds through the checksum-gated Gradle opt-in.
     * Release builds do not package it and therefore fail closed (UNAVAILABLE).
     * JNI is invoked only inside this isolated, watchdog-protected process.
     */
    protected open fun validateForRequest(config: String): NativeValidationResult {
        if (EngineConfigPreflight.check(EngineConfiguration(config)) != PreflightResult.RequiresNativeValidation) {
            return NativeValidationResult.INVALID
        }
        return LibXrayValidationBridge(ReflectiveLibXrayInvoker()).validate(config)
    }

    private fun sendResult(reply: Messenger, result: NativeValidationResult) {
        try {
            reply.send(Message.obtain(null, RESPONSE).apply {
                data.putString(RESULT, result.name)
                data.putInt(WORKER_PID, Process.myPid())
            })
        } catch (_: android.os.RemoteException) {
            // Caller disconnected; never log configuration or native errors.
        }
    }

    override fun onBind(intent: Intent): IBinder = incoming.binder
    override fun onDestroy() {
        // Interrupt alone cannot stop JNI. Never leave an active call behind.
        if (busy.get()) Process.killProcess(Process.myPid())
        worker.shutdownNow()
        watchdog.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val REQUEST = 1
        const val RESPONSE = 2
        const val CONFIG = "config"
        const val RESULT = "result"
        const val WORKER_PID = "worker_pid"
        const val MAX_BYTES = 128 * 1024
        const val HARD_TIMEOUT_MS = 8_000L
    }
}
