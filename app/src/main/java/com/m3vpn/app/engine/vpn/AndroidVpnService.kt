package com.m3vpn.app.engine.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import com.m3vpn.app.MainActivity
import com.m3vpn.app.R
import com.m3vpn.app.domain.engine.EngineConfiguration
import com.m3vpn.app.domain.engine.LibXrayRuntimeBridge
import com.m3vpn.app.domain.engine.ReflectiveLibXrayRuntimeInvoker
import com.m3vpn.app.domain.engine.XrayRuntimeStartResult
import com.m3vpn.app.domain.engine.XrayRuntimeStopResult
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runtime owner. Manifest places this service in :xray_runtime, separate from
 * both the UI process and the watchdog-protected :xray_validation process.
 */
class AndroidVpnService : VpnService() {
    private val worker = Executors.newSingleThreadExecutor()
    private val watchdog = Executors.newSingleThreadScheduledExecutor()
    private val runtime = LibXrayRuntimeBridge(ReflectiveLibXrayRuntimeInvoker())
    private val starting = AtomicBoolean(false)
    private val stopping = AtomicBoolean(false)

    @Volatile
    private var tunInterface: ParcelFileDescriptor? = null

    @Volatile
    private var runtimeStarted = false

    @Volatile
    private var nativeRuntimeTouched = false

    @Volatile
    private var latestStartId = 0

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        when (intent?.action) {
            ACTION_START -> startTunnel(intent.getStringExtra(EXTRA_CONFIGURATION), startId)
            ACTION_STOP -> stopTunnel(startId)
            else -> stopSelfResult(latestStartId)
        }
        return START_NOT_STICKY
    }

    private fun startTunnel(configurationJson: String?, startId: Int) {
        if (stopping.get() || !starting.compareAndSet(false, true)) return
        // A duplicate START must not create a second TUN and then close the
        // descriptor currently owned by an already-running Xray instance.
        if (runtimeStarted) {
            starting.set(false)
            return
        }
        if (configurationJson.isNullOrBlank() ||
            configurationJson.toByteArray(Charsets.UTF_8).size > AndroidVpnServiceCommands.MAX_CONFIG_BYTES
        ) {
            starting.set(false)
            stopSelfResult(startId)
            return
        }
        if (VpnService.prepare(this) != null) {
            starting.set(false)
            stopSelfResult(startId)
            return
        }

        val baseConfiguration = EngineConfiguration(configurationJson)
        val tunConfiguration = AndroidTunConfigurationBuilder.addAndroidTunInbound(baseConfiguration)
        if (tunConfiguration == null) {
            starting.set(false)
            stopSelfResult(startId)
            return
        }

        val descriptor = try {
            createTunnelInterface()
        } catch (_: Exception) {
            null
        }
        if (descriptor == null) {
            starting.set(false)
            stopSelfResult(startId)
            return
        }
        tunInterface = descriptor

        try {
            promoteToForeground(getString(R.string.vpn_notification_starting))
        } catch (_: RuntimeException) {
            closeTunInterface()
            starting.set(false)
            stopSelfResult(startId)
            return
        }

        worker.execute {
            val settled = AtomicBoolean(false)
            val deadline = watchdog.schedule({
                if (settled.compareAndSet(false, true)) {
                    // The runtime has its own process; killing it closes the TUN FD safely.
                    Process.killProcess(Process.myPid())
                }
            }, START_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            nativeRuntimeTouched = true
            val result = try {
                runtime.start(
                    configuration = tunConfiguration,
                    tunFileDescriptor = descriptor.fd,
                    protectFd = { fd ->
                        fd in 0L..Int.MAX_VALUE.toLong() && protect(fd.toInt())
                    },
                )
            } catch (_: Exception) {
                XrayRuntimeStartResult.Failed
            } catch (_: LinkageError) {
                XrayRuntimeStartResult.Unavailable
            }
            if (settled.compareAndSet(false, true)) {
                deadline.cancel(false)
                if (result == XrayRuntimeStartResult.Started) {
                    runtimeStarted = true
                    updateNotification(getString(R.string.vpn_notification_connected))
                } else {
                    // An unexpected pre-existing native instance cannot own this
                    // newly-created TUN descriptor. Stop it before tearing down.
                    if (result == XrayRuntimeStartResult.AlreadyRunning) {
                        val cleanup = runCatching { runtime.stop() }.getOrNull()
                        if (cleanup != XrayRuntimeStopResult.Stopped &&
                            cleanup != XrayRuntimeStopResult.AlreadyStopped
                        ) {
                            Process.killProcess(Process.myPid())
                            return@execute
                        }
                        nativeRuntimeTouched = false
                    }
                    closeTunInterface()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelfResult(startId)
                }
                starting.set(false)
            }
        }
    }

    private fun stopTunnel(startId: Int?) {
        if (!stopping.compareAndSet(false, true)) return
        worker.execute {
            if (runtimeStarted) {
                val settled = AtomicBoolean(false)
                val deadline = watchdog.schedule({
                    if (settled.compareAndSet(false, true)) {
                        Process.killProcess(Process.myPid())
                    }
                }, STOP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
                val result = try {
                    runtime.stop()
                } catch (_: Exception) {
                    XrayRuntimeStopResult.Failed
                } catch (_: LinkageError) {
                    XrayRuntimeStopResult.Unavailable
                }
                if (!settled.compareAndSet(false, true)) return@execute
                deadline.cancel(false)
                val stopped = result == XrayRuntimeStopResult.Stopped ||
                    result == XrayRuntimeStopResult.AlreadyStopped
                runtimeStarted = !stopped
                if (stopped) nativeRuntimeTouched = false
            }
            closeTunInterface()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopping.set(false)
            if (startId != null) stopSelfResult(startId) else stopSelf()
        }
    }

    private fun createTunnelInterface(): ParcelFileDescriptor? {
        return Builder()
            .setSession(getString(R.string.app_name))
            .setMtu(AndroidVpnTunnelSpec.MTU)
            .addAddress(AndroidVpnTunnelSpec.IPV4_ADDRESS, AndroidVpnTunnelSpec.IPV4_PREFIX)
            .addAddress(AndroidVpnTunnelSpec.IPV6_ADDRESS, AndroidVpnTunnelSpec.IPV6_PREFIX)
            .addRoute(AndroidVpnTunnelSpec.IPV4_ROUTE, AndroidVpnTunnelSpec.IPV4_ROUTE_PREFIX)
            .addRoute(AndroidVpnTunnelSpec.IPV6_ROUTE, AndroidVpnTunnelSpec.IPV6_ROUTE_PREFIX)
            .addDnsServer(AndroidVpnTunnelSpec.IPV4_DNS)
            .addDnsServer(AndroidVpnTunnelSpec.IPV6_DNS)
            .establish()
    }

    private fun promoteToForeground(content: String) {
        createNotificationChannel()
        val notification = buildNotification(content)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(content: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(content))
    }

    private fun buildNotification(content: String): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, NOTIFICATION_CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(content)
            .setContentIntent(openApp)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL,
            getString(R.string.vpn_notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun closeTunDescriptorOnly() {
        runCatching { tunInterface?.close() }
        tunInterface = null
    }

    private fun closeTunInterface() {
        closeTunDescriptorOnly()
        runtimeStarted = false
    }

    override fun onRevoke() {
        // Stop routing immediately, then let the runtime worker shut Xray down.
        closeTunDescriptorOnly()
        stopTunnel(startId = null)
        super.onRevoke()
    }

    override fun onDestroy() {
        val mustTerminateRuntime = nativeRuntimeTouched || starting.get()
        closeTunInterface()
        worker.shutdownNow()
        watchdog.shutdownNow()
        super.onDestroy()
        if (mustTerminateRuntime) {
            // The service owns this process; fail closed if teardown was not confirmed.
            Process.killProcess(Process.myPid())
        }
    }

    companion object {
        const val ACTION_START = "com.m3vpn.app.action.START_VPN"
        const val ACTION_STOP = "com.m3vpn.app.action.STOP_VPN"
        const val EXTRA_CONFIGURATION = "com.m3vpn.app.extra.XRAY_CONFIGURATION"
        private const val NOTIFICATION_CHANNEL = "m3vpn_vpn_status"
        private const val NOTIFICATION_ID = 3101
        private const val START_TIMEOUT_MS = 20_000L
        private const val STOP_TIMEOUT_MS = 10_000L
    }
}
