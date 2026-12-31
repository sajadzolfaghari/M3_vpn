package com.m3vpn.app.engine.ipc

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import com.m3vpn.app.domain.engine.EngineConfigPreflight
import com.m3vpn.app.domain.engine.EngineConfiguration
import com.m3vpn.app.domain.engine.PreflightResult
import com.m3vpn.app.domain.engine.NativeValidationResult
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import java.util.concurrent.atomic.AtomicBoolean

/** Timeout bounds caller wait, not native execution. Never log payloads. */
class IsolatedNativeValidationClient(context: Context) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    suspend fun validate(config: String, timeoutMs: Long = 10_000): NativeValidationResult {
        if (config.isBlank()) return NativeValidationResult.INVALID
        if (EngineConfigPreflight.check(EngineConfiguration(config)) != PreflightResult.RequiresNativeValidation) {
            return NativeValidationResult.INVALID
        }
        if (config.toByteArray(Charsets.UTF_8).size > NativeValidationService.MAX_BYTES ||
            timeoutMs <= 0) return NativeValidationResult.UNAVAILABLE
        return mutex.withLock {
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine { continuation ->
                    val completed = AtomicBoolean(false)
                    val bound = AtomicBoolean(false)
                    val unbound = AtomicBoolean(false)
                    lateinit var connection: ServiceConnection
                    fun cleanup() {
                        if (bound.get() && unbound.compareAndSet(false, true)) safeUnbind(connection)
                    }
                    fun finish(result: NativeValidationResult) {
                        if (completed.compareAndSet(false, true)) {
                            cleanup()
                            continuation.resume(result)
                        }
                    }
                    val replies = Messenger(Handler(Looper.getMainLooper()) { message ->
                        if (message.what != NativeValidationService.RESPONSE) return@Handler false
                        val result = NativeValidationResult.entries.firstOrNull {
                            it.name == message.data.getString(NativeValidationService.RESULT)
                        } ?: NativeValidationResult.UNAVAILABLE
                        finish(result)
                        true
                    })
                    connection = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                            if (!continuation.isActive) return
                            try {
                                Messenger(binder).send(Message.obtain(null, NativeValidationService.REQUEST).apply {
                                    data.putString(NativeValidationService.CONFIG, config)
                                    replyTo = replies
                                })
                            } catch (_: Exception) {
                                finish(NativeValidationResult.UNAVAILABLE)
                            }
                        }
                        override fun onServiceDisconnected(name: ComponentName) = fail()
                        override fun onBindingDied(name: ComponentName) = fail()
                        override fun onNullBinding(name: ComponentName) = fail()
                        private fun fail() {
                            finish(NativeValidationResult.UNAVAILABLE)
                        }
                    }
                    try {
                        if (appContext.bindService(
                            Intent(appContext, NativeValidationService::class.java),
                            connection, Context.BIND_AUTO_CREATE
                        )) {
                            bound.set(true)
                            continuation.invokeOnCancellation { cleanup() }
                            if (completed.get() || !continuation.isActive) cleanup()
                        } else {
                            finish(NativeValidationResult.UNAVAILABLE)
                        }
                    } catch (_: Exception) {
                        finish(NativeValidationResult.UNAVAILABLE)
                    }
                }
            } ?: NativeValidationResult.UNAVAILABLE
        }
    }

    private fun safeUnbind(connection: ServiceConnection) {
        try { appContext.unbindService(connection) } catch (_: IllegalArgumentException) { }
    }
}
