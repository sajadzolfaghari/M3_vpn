package com.m3vpn.app.engine.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import android.os.SystemClock
import com.m3vpn.app.MainActivity
import com.m3vpn.app.R
import com.m3vpn.app.domain.model.AppError
import com.m3vpn.app.domain.engine.EngineConfiguration
import com.m3vpn.app.domain.engine.LibXrayRuntimeBridge
import com.m3vpn.app.domain.engine.ReflectiveLibXrayRuntimeInvoker
import com.m3vpn.app.domain.engine.XrayRuntimeStartResult
import com.m3vpn.app.domain.engine.XrayRuntimeStopResult
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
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

    @Volatile
    private var activeServerId: String? = null

    @Volatile
    private var activeConfigurationJson: String? = null

    @Volatile
    private var paused = false

    @Volatile
    private var underlyingNetwork: Network? = null

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                applyUnderlyingNetwork(network)
            }

            override fun onLost(network: Network) {
                // Ignore a late loss callback for a network already replaced by a newer one.
                if (underlyingNetwork == network) applyUnderlyingNetwork(null)
            }
        }
        networkCallback = callback
        runCatching { manager.registerDefaultNetworkCallback(callback) }
            .onFailure { Log.w(TAG, "Unable to register default network callback", it) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        when (intent?.action) {
            ACTION_START -> startTunnel(
                intent.getStringExtra(EXTRA_CONFIGURATION),
                intent.getStringExtra(EXTRA_SERVER_ID),
                startId
            )
            ACTION_STOP -> stopTunnel(startId)
            ACTION_PAUSE -> pauseTunnel()
            ACTION_RESUME -> resumeTunnel(startId)
            ACTION_PING -> pingServer(
                intent.getStringExtra(EXTRA_SERVER_ID),
                intent.getStringExtra(EXTRA_PING_HOST),
                intent.getIntExtra(EXTRA_PING_PORT, -1)
            )
            ACTION_QUERY_STATE -> {
                val state = when {
                    runtimeStarted -> VpnConnectionEvents.STATE_CONNECTED
                    paused -> VpnConnectionEvents.STATE_PAUSED
                    starting.get() -> VpnConnectionEvents.STATE_CONNECTING
                    stopping.get() -> VpnConnectionEvents.STATE_DISCONNECTING
                    else -> VpnConnectionEvents.STATE_IDLE
                }
                VpnConnectionEvents.publish(this, state, activeServerId)
                if (!runtimeStarted && !paused && !starting.get() && !stopping.get()) stopSelfResult(startId)
            }
            else -> stopSelfResult(latestStartId)
        }
        return START_NOT_STICKY
    }

    private fun startTunnel(configurationJson: String?, serverId: String?, startId: Int) {
        if (stopping.get() || !starting.compareAndSet(false, true)) return
        // A duplicate START must not create a second TUN and then close the
        // descriptor currently owned by an already-running Xray instance.
        if (runtimeStarted) {
            VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_CONNECTED, activeServerId)
            starting.set(false)
            return
        }
        if (serverId.isNullOrBlank() || configurationJson.isNullOrBlank() ||
            configurationJson.toByteArray(Charsets.UTF_8).size > AndroidVpnServiceCommands.MAX_CONFIG_BYTES
        ) {
            VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_ERROR, errorCode = AppError.InvalidInput.name)
            starting.set(false)
            stopSelfResult(startId)
            return
        }
        if (VpnService.prepare(this) != null) {
            VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_ERROR, serverId, AppError.PermissionDenied.name)
            starting.set(false)
            stopSelfResult(startId)
            return
        }
        activeServerId = serverId
        activeConfigurationJson = configurationJson
        paused = false
        applyUnderlyingNetwork(getSystemService(ConnectivityManager::class.java).activeNetwork)
        VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_CONNECTING, serverId)

        val baseConfiguration = EngineConfiguration(configurationJson)
        val tunConfiguration = AndroidTunConfigurationBuilder.addAndroidTunInbound(baseConfiguration)
        if (tunConfiguration == null) {
            VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_ERROR, serverId, AppError.InvalidInput.name)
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
            VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_ERROR, serverId, AppError.EngineFailure.name)
            starting.set(false)
            stopSelfResult(startId)
            return
        }
        tunInterface = descriptor

        try {
            promoteToForeground(getString(R.string.vpn_notification_starting))
        } catch (_: RuntimeException) {
            closeTunInterface()
            VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_ERROR, serverId, AppError.EngineFailure.name)
            starting.set(false)
            stopSelfResult(startId)
            return
        }

        worker.execute {
            val settled = AtomicBoolean(false)
            val deadline = watchdog.schedule({
                if (settled.compareAndSet(false, true)) {
                    VpnConnectionEvents.publish(
                        this,
                        VpnConnectionEvents.STATE_ERROR,
                        serverId,
                        AppError.Timeout.name
                    )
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
                    dnsEndpoint = "${AndroidVpnTunnelSpec.IPV4_DNS}:53",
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
                    // A network callback may have arrived while Xray was starting.
                    applyUnderlyingNetwork(underlyingNetwork)
                    updateNotification(getString(R.string.vpn_notification_connected))
                    VpnConnectionEvents.publish(
                        this,
                        VpnConnectionEvents.STATE_CONNECTED,
                        serverId,
                        connectedAt = System.currentTimeMillis()
                    )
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
                    val error = when (result) {
                        XrayRuntimeStartResult.InvalidConfiguration -> AppError.InvalidInput
                        XrayRuntimeStartResult.Unavailable -> AppError.EngineUnavailable
                        else -> AppError.EngineFailure
                    }
                    VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_ERROR, serverId, error.name)
                    stopSelfResult(startId)
                }
                starting.set(false)
            }
        }
    }

    private fun stopTunnel(startId: Int?) {
        if (!stopping.compareAndSet(false, true)) return
        VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_DISCONNECTING, activeServerId)
        worker.execute {
            var stopSucceeded = true
            if (runtimeStarted) {
                val settled = AtomicBoolean(false)
                val deadline = watchdog.schedule({
                    if (settled.compareAndSet(false, true)) {
                        VpnConnectionEvents.publish(
                            this,
                            VpnConnectionEvents.STATE_ERROR,
                            activeServerId,
                            AppError.Timeout.name
                        )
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
                stopSucceeded = stopped
                if (stopped) nativeRuntimeTouched = false
            }
            closeTunInterface()
            stopForeground(STOP_FOREGROUND_REMOVE)
            if (stopSucceeded) {
                activeServerId = null
                activeConfigurationJson = null
                paused = false
                applyUnderlyingNetwork(null)
                VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_IDLE)
            } else {
                VpnConnectionEvents.publish(
                    this,
                    VpnConnectionEvents.STATE_ERROR,
                    activeServerId,
                    AppError.EngineFailure.name
                )
            }
            stopping.set(false)
            if (startId != null) stopSelfResult(startId) else stopSelf()
        }
    }

    private fun pingServer(serverId: String?, host: String?, port: Int) {
        if (serverId.isNullOrBlank() || host.isNullOrBlank() || port !in 1..65535) return
        worker.execute {
            val latency = if (!runtimeStarted || paused || activeServerId != serverId) {
                null
            } else {
                runCatching {
                    // Resolve on the physical network captured before TUN establishment.
                    // Resolving through the VPN itself can deadlock the probe on tunnel DNS.
                    val probeNetwork = checkNotNull(underlyingNetwork) { "ping_no_physical_network" }
                    Log.i(TAG, "TCP ping physical network acquired")
                    val endpoint = probeNetwork.getAllByName(host).first()
                    Log.i(TAG, "TCP ping DNS resolved; family=${if (endpoint is java.net.Inet6Address) "IPv6" else "IPv4"}")
                    check(underlyingNetwork == probeNetwork) { "ping_network_changed_during_dns" }
                    // Diagnostic only: compare the same endpoint on an explicitly protected
                    // socket and the existing network-bound socket. Do not change displayed
                    // ping or trust policy until the device results are reviewed.
                    // Diagnostic only. Materialize the descriptor before protect:
                    // a newly constructed java.net.Socket may not yet own a valid fd.
                    fun diagnosticProbe(mode: String): Long? = runCatching {
                        val socket = if (mode == "factory") probeNetwork.socketFactory.createSocket() else Socket()
                        socket.use {
                            when (mode) {
                                "protect_after_bind" -> {
                                    it.bind(InetSocketAddress(0))
                                    check(protect(it)) { "ping_diagnostic_protect_after_bind_failed" }
                                    probeNetwork.bindSocket(it)
                                }
                                "network_then_protect" -> {
                                    probeNetwork.bindSocket(it)
                                    check(protect(it)) { "ping_diagnostic_network_then_protect_failed" }
                                }
                                "protect_only" -> {
                                    it.bind(InetSocketAddress(0))
                                    check(protect(it)) { "ping_diagnostic_protect_only_failed" }
                                    // No Network.bindSocket after protect: preserve VPN bypass mark.
                                }
                                "factory" -> Unit
                                else -> probeNetwork.bindSocket(it)
                            }
                            val start = SystemClock.elapsedRealtimeNanos()
                            it.connect(InetSocketAddress(endpoint, port), PING_TIMEOUT_MS)
                            val elapsedNanos = SystemClock.elapsedRealtimeNanos() - start
                            Log.i(TAG, "TCP ping diagnostic mode=$mode localAddress=${it.localAddress?.hostAddress} localPort=${it.localPort} elapsedUs=${elapsedNanos / 1_000L}")
                            elapsedNanos / 1_000_000L
                        }
                    }.onFailure { error ->
                        Log.w(TAG, "TCP ping diagnostic mode=$mode failed", error)
                    }.getOrNull()
                    val protectedMs = diagnosticProbe("protect_after_bind")
                    val reverseMs = diagnosticProbe("network_then_protect")
                    val protectOnlyMs = diagnosticProbe("protect_only")
                    val factoryMs = diagnosticProbe("factory")
                    val unprotectedMs = diagnosticProbe("network_bind")
                    Log.i(TAG, "TCP ping diagnostic protectedAfterBindMs=$protectedMs networkThenProtectMs=$reverseMs protectOnlyMs=$protectOnlyMs factoryMs=$factoryMs unprotectedMs=$unprotectedMs networkUnchanged=${underlyingNetwork == probeNetwork}")
                    check(underlyingNetwork == probeNetwork) { "ping_network_changed_during_diagnostic" }
                    val samples = (0 until 3).map { index ->
                        runCatching {
                            Socket().use { socket ->
                                probeNetwork.bindSocket(socket)
                                val target = InetSocketAddress(endpoint, port)
                                val startedAt = SystemClock.elapsedRealtimeNanos()
                                socket.connect(target, PING_TIMEOUT_MS)
                                val elapsedNanos = SystemClock.elapsedRealtimeNanos() - startedAt
                                val elapsed = elapsedNanos / 1_000_000L
                                val sample = TcpProbeSample(elapsed, underlyingNetwork == probeNetwork, socket.isConnected && socket.remoteSocketAddress == target)
                                Log.i(TAG, "TCP ping sample=${index + 1} localPort=${socket.localPort} elapsedUs=${elapsedNanos / 1_000L} elapsedMs=$elapsed networkUnchanged=${sample.networkUnchanged} endpointVerified=${sample.endpointVerified} trusted=${TcpProbePolicy.isTrusted(sample)}")
                                sample
                            }
                        }.onFailure { error ->
                            Log.w(TAG, "TCP ping sample=${index + 1} failed", error)
                        }.getOrNull() ?: TcpProbeSample(0, false, false)
                    }
                    check(underlyingNetwork == probeNetwork) { "ping_network_changed_during_probe" }
                    val result = TcpProbePolicy.aggregate(samples)
                    Log.i(TAG, "TCP ping aggregate trusted=${samples.count(TcpProbePolicy::isTrusted)} total=${samples.size} resultMs=$result")
                    result
                }.onFailure { error ->
                    Log.w(TAG, "TCP ping probe failed: $host:$port", error)
                }.getOrNull()
            }
            VpnConnectionEvents.publishPing(this, serverId, latency)
        }
    }

    private fun pauseTunnel() {
        if (!runtimeStarted || paused || !stopping.compareAndSet(false, true)) return
        worker.execute {
            val settled = AtomicBoolean(false)
            val deadline = watchdog.schedule({
                if (settled.compareAndSet(false, true)) {
                    VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_ERROR, activeServerId, AppError.Timeout.name)
                    Process.killProcess(Process.myPid())
                }
            }, STOP_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            val result = runCatching { runtime.stop() }.getOrElse { XrayRuntimeStopResult.Failed }
            if (!settled.compareAndSet(false, true)) return@execute
            deadline.cancel(false)
            if (result == XrayRuntimeStopResult.Stopped || result == XrayRuntimeStopResult.AlreadyStopped) {
                nativeRuntimeTouched = false
                closeTunInterface()
                applyUnderlyingNetwork(null)
                paused = true
                updateNotification(getString(R.string.vpn_notification_paused))
                VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_PAUSED, activeServerId)
            } else {
                VpnConnectionEvents.publish(this, VpnConnectionEvents.STATE_CONNECTED, activeServerId)
            }
            stopping.set(false)
        }
    }

    private fun resumeTunnel(startId: Int) {
        if (!paused || starting.get() || stopping.get()) return
        val config = activeConfigurationJson
        val serverId = activeServerId
        if (config.isNullOrBlank() || serverId.isNullOrBlank()) {
            stopTunnel(startId)
            return
        }
        paused = false
        startTunnel(config, serverId, startId)
    }

    private fun createTunnelInterface(): ParcelFileDescriptor? {
        return Builder()
            // The physical network is known before TUN establishment; Builder is the API
            // that declares it at this point (VpnService.setUnderlyingNetworks requires
            // an already-established VPN interface).
            .setUnderlyingNetworks(underlyingNetwork?.let { arrayOf(it) } ?: emptyArray())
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
        val pauseOrResume = Intent(this, AndroidVpnService::class.java)
            .setAction(if (paused) ACTION_RESUME else ACTION_PAUSE)
        val pauseOrResumePending = PendingIntent.getService(
            this, 2, pauseOrResume,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopPending = PendingIntent.getService(
            this, 3,
            Intent(this, AndroidVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, NOTIFICATION_CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
            .setSmallIcon(R.drawable.ic_vpn_notification)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(content)
            .setContentIntent(openApp)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (runtimeStarted || paused) {
            builder.addAction(
                if (paused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                getString(if (paused) R.string.vpn_notification_resume else R.string.vpn_notification_pause),
                pauseOrResumePending
            )
            builder.addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.vpn_notification_stop),
                stopPending
            )
        }
        return builder.build()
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

    /**
     * Keep the selected physical network synchronized with Android's VPN routing metadata.
     * An empty array means no upstream exists; null would mean "use the system default".
     */
    private fun applyUnderlyingNetwork(network: Network?) {
        underlyingNetwork = network
        if (runtimeStarted && tunInterface != null) {
            val networks = network?.let { arrayOf(it) } ?: emptyArray()
            val applied = runCatching { setUnderlyingNetworks(networks) }.getOrDefault(false)
            if (!applied) Log.w(TAG, "Android rejected underlying network update")
        }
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
        networkCallback?.let { callback ->
            runCatching { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(callback) }
        }
        networkCallback = null
        applyUnderlyingNetwork(null)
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
        const val ACTION_QUERY_STATE = "com.m3vpn.app.action.QUERY_VPN_STATE"
        const val ACTION_PAUSE = "com.m3vpn.app.action.PAUSE_VPN"
        const val ACTION_RESUME = "com.m3vpn.app.action.RESUME_VPN"
        const val ACTION_PING = "com.m3vpn.app.action.PING_SERVER"
        const val EXTRA_SERVER_ID = "com.m3vpn.app.extra.SERVER_ID"
        const val EXTRA_CONFIGURATION = "com.m3vpn.app.extra.XRAY_CONFIGURATION"
        const val EXTRA_PING_HOST = "com.m3vpn.app.extra.PING_HOST"
        const val EXTRA_PING_PORT = "com.m3vpn.app.extra.PING_PORT"
        private const val TAG = "M3VpnVpnService"
        private const val PING_TIMEOUT_MS = 3_500
        private const val NOTIFICATION_CHANNEL = "m3vpn_vpn_status"
        private const val NOTIFICATION_ID = 3101
        private const val START_TIMEOUT_MS = 20_000L
        private const val STOP_TIMEOUT_MS = 10_000L
    }
}
