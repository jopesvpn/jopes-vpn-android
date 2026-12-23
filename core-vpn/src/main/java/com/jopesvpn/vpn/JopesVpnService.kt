package com.jopesvpn.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale

enum class VpnPhase {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    STOPPING,
    ERROR,
}

data class VpnState(
    val phase: VpnPhase = VpnPhase.DISCONNECTED,
    val active: Boolean = false,
    val serverName: String? = null,
    val error: String? = null,
    val upBytes: Long = 0,
    val downBytes: Long = 0,
    val downMbps: Double = 0.0,
    val upMbps: Double = 0.0,
    val connectedAt: Long = 0L,
    val splitMode: String = "ALL",
    val splitPackages: Set<String> = emptySet(),
    val alwaysOn: Boolean = false,
    val lockdown: Boolean = false,
    val socksPort: Int = 10808,
)

class JopesVpnService : VpnService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tun: ParcelFileDescriptor? = null
    private val core = XrayCore()
    private var running = false
    private var statsJob: Job? = null
    private var previousStats: Stats? = null
    private var previousSampleNanos = 0L
    private var connectedAt = 0L
    private var activeServerName = ""
    @Volatile
    private var socksPort = DEFAULT_SOCKS_PORT
    @Volatile
    private var stopping = false
    @Volatile
    private var tunnelStarted = false
    @Volatile
    private var foregroundStarted = false
    private val cleanupLock = Any()
    private val notifyLock = Any()
    private val commandLock = Mutex()
    @Volatile
    private var nativeStopThread: Thread? = null
    @Volatile
    private var generation = 0
    private var lastStart: StartRequest? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var retryJob: Job? = null
    private var lastNotifyAt = 0L
    private val notifyInterval = 3000L

    private data class StartRequest(
        val outbound: String,
        val serverName: String,
        val dns: String,
        val splitMode: String,
        val splitPackages: Set<String>,
        val adBlock: Boolean,
        val lanBypass: Boolean,
        val ipv6Protection: Boolean,
    )

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val outbound = intent.getStringExtra(EXTRA_OUTBOUND)
                if (outbound.isNullOrBlank()) {
                    scope.launch { stopSequence() }
                    return START_NOT_STICKY
                }
                val request = StartRequest(
                    outbound = outbound,
                    serverName = intent.getStringExtra(EXTRA_SERVER_NAME).orEmpty(),
                    dns = intent.getStringExtra(EXTRA_DNS).orEmpty(),
                    splitMode = intent.getStringExtra(EXTRA_SPLIT_MODE) ?: SPLIT_ALL,
                    splitPackages = intent.getStringArrayExtra(EXTRA_SPLIT_PACKAGES)?.toSet().orEmpty(),
                    adBlock = intent.getBooleanExtra(EXTRA_AD_BLOCK, false),
                    lanBypass = intent.getBooleanExtra(EXTRA_LAN_BYPASS, true),
                    ipv6Protection = intent.getBooleanExtra(EXTRA_IPV6_PROTECTION, true),
                )
                lastStart = request
                startForegroundCompat(request.serverName)
                scope.launch { startSequence(request) }
            }
            ACTION_STOP -> scope.launch { stopSequence() }
            else -> scope.launch { stopSequence() }
        }
        return START_NOT_STICKY
    }

    private suspend fun startSequence(request: StartRequest) = commandLock.withLock {
        val currentGeneration = generation + 1
        generation = currentGeneration
        retryJob?.cancel()
        stopping = false
        _state.value = VpnState(
            phase = if (_state.value.active) VpnPhase.RECONNECTING else VpnPhase.CONNECTING,
            active = _state.value.active,
            serverName = request.serverName,
        )
        teardownNative()
        if (generation != currentGeneration) return@withLock
        var port = allocatePort()
        socksPort = port
        connect(request, currentGeneration, port)
        if (_state.value.phase == VpnPhase.ERROR && !stopping && generation == currentGeneration) {
            val retryPort = allocatePort()
            if (retryPort != port) {
                socksPort = retryPort
                stopping = false
                teardownNative()
                connect(request, currentGeneration, retryPort)
            }
        }
    }

    private suspend fun stopSequence() = commandLock.withLock {
        generation += 1
        stopping = true
        retryJob?.cancel()
        if (_state.value.phase != VpnPhase.ERROR) {
            _state.value = _state.value.copy(phase = VpnPhase.STOPPING, error = null)
        }
        teardownNative()
        _state.value = VpnState(phase = VpnPhase.DISCONNECTED, active = false, serverName = null)
        finishForeground()
    }

    private suspend fun teardownNative() {
        statsJob?.cancel()
        statsJob = null
        unregisterNetworkCallback()
        val fd: ParcelFileDescriptor?
        val shouldStopNative: Boolean
        synchronized(cleanupLock) {
            fd = tun
            tun = null
            shouldStopNative = running || tunnelStarted
            running = false
            tunnelStarted = false
            connectedAt = 0L
        }
        runCatching { fd?.close() }
        if (shouldStopNative) {
            val thread = Thread({
                runCatching { HevTunnel.TProxyStopService() }
                core.stop()
            }, "jopes-vpn-stop")
            nativeStopThread = thread
            thread.start()
            runCatching { thread.join(4000) }
        } else {
            runCatching { nativeStopThread?.join(4000) }
            core.stop()
        }
    }

    private fun allocatePort(): Int {
        repeat(20) {
            val candidate = runCatching {
                java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { it.localPort }
            }.getOrNull()
            if (candidate != null && candidate != SOCKS_PORT) return candidate
        }
        return SOCKS_PORT
    }

    private suspend fun connect(request: StartRequest, currentGeneration: Int, port: Int) {
        if (stopping || generation != currentGeneration) return
        try {
            runCatching { nativeStopThread?.join(4000) }
            if (stopping || generation != currentGeneration) return
            val plan = SplitTunnel.routingPlan(request.splitMode, request.splitPackages, packageName)
            if (plan.invalidSelection) {
                throw IllegalStateException("Выберите хотя бы одно приложение для раздельного туннеля")
            }
            val outbound = Json.parseToJsonElement(request.outbound) as JsonObject
            val dnsServers = request.dns.split(',').map(String::trim).filter(String::isNotBlank)
                .ifEmpty { DEFAULT_DNS }
            val assets = XrayAssets.ensure(applicationContext)
            val config = XrayConfig.build(
                outbound = outbound,
                socksPort = port,
                dns = dnsServers,
                adBlock = request.adBlock,
                lanBypass = request.lanBypass,
                geoReady = assets.geoReady,
                ipv6Blocked = request.ipv6Protection,
            )

            val builder = Builder()
                .setSession("Jopes VPN")
                .setMtu(MTU)
                .addAddress("198.18.0.1", 30)
                .addDnsServer("1.1.1.1")
                .addDnsServer("1.0.0.1")
            if (request.lanBypass) {
                SplitTunnel.publicIpv4Routes().forEach { (network, prefix) ->
                    builder.addRoute(network, prefix)
                }
            } else {
                builder.addRoute("0.0.0.0", 0)
            }
            if (request.ipv6Protection) {
                runCatching {
                    builder.addAddress("fdfe:dcba:9876::1", 126)
                    builder.addRoute("::", 0)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }
            applySplitRouting(builder, request.splitMode, request.splitPackages)
            dnsServers.forEach { runCatching { builder.addDnsServer(it) } }

            val fd = builder.establish() ?: throw IllegalStateException("VPN permission denied")
            if (stopping || generation != currentGeneration) {
                runCatching { fd.close() }
                return
            }
            tun = fd

            core.initEnv(assets.dir)
            core.stop()
            awaitPortFree(port, 1500L)
            core.start(config)
            if (!awaitSocks(port, 6000L)) {
                throw IllegalStateException("Xray core did not start")
            }
            val configFile = File(cacheDir, "hev-socks5-tunnel.yml")
            configFile.writeText(HevConfig.build(port))
            if (!HevTunnel.TProxyStartService(configFile.absolutePath, fd.fd)) {
                throw IllegalStateException("hev-socks5-tunnel failed to start")
            }
            tunnelStarted = true
            if (stopping || generation != currentGeneration) {
                runCatching { fd.close() }
                teardownNative()
                return
            }
            running = true
            connectedAt = System.currentTimeMillis()
            previousStats = null
            previousSampleNanos = System.nanoTime()
            activeServerName = request.serverName
            val flags = readAlwaysOnFlags()
            _state.value = VpnState(
                phase = VpnPhase.CONNECTED,
                active = true,
                serverName = request.serverName,
                connectedAt = connectedAt,
                splitMode = request.splitMode,
                splitPackages = request.splitPackages,
                alwaysOn = flags.first,
                lockdown = flags.second,
                socksPort = port,
            )
            registerNetworkCallback()
            notifyNow()
            startStatsPolling()
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) {
                runCatching { tun?.close() }
                tun = null
                core.stop()
                return
            }
            val rawMessage = error.message ?: error.javaClass.simpleName
            val message = if (rawMessage.contains("failed to listen", ignoreCase = true)) "Не удалось запустить VPN-ядро. Попробуйте ещё раз." else rawMessage
            runCatching { tun?.close() }
            tun = null
            runCatching { HevTunnel.TProxyStopService() }
            core.stop()
            _state.value = VpnState(phase = VpnPhase.ERROR, active = false, serverName = request.serverName, error = message)
            stopping = true
            teardownNative()
            finishForeground()
        }
    }

    private fun readAlwaysOnFlags(): Pair<Boolean, Boolean> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false to false
        return runCatching { isAlwaysOn to isLockdownEnabled }.getOrDefault(false to false)
    }

    private fun registerNetworkCallback() {
        unregisterNetworkCallback()
        val manager = getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                runCatching { setUnderlyingNetworks(arrayOf(network)) }
            }

            override fun onLost(network: Network) {
                if (!running || stopping) return
                scheduleReconnect("Сеть потеряна. Переподключение…")
            }
        }
        networkCallback = callback
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            manager.registerNetworkCallback(request, callback)
            manager.activeNetwork?.let { setUnderlyingNetworks(arrayOf(it)) }
        }
    }

    private fun unregisterNetworkCallback() {
        val callback = networkCallback ?: return
        networkCallback = null
        runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(callback) }
    }

    private fun scheduleReconnect(reason: String) {
        val request = lastStart ?: return
        if (retryJob?.isActive == true) return
        _state.value = _state.value.copy(phase = VpnPhase.RECONNECTING, error = reason)
        retryJob = scope.launch {
            var attempt = 0
            while (attempt < 3 && !stopping) {
                delay(1500L * (attempt + 1))
                if (stopping) return@launch
                val result = commandLock.withLock {
                    if (stopping) return@withLock false
                    val currentGeneration = generation + 1
                    generation = currentGeneration
                    teardownNative()
                    _state.value = _state.value.copy(phase = VpnPhase.RECONNECTING, error = reason)
                    val port = allocatePort()
                    socksPort = port
                    connect(request, currentGeneration, port)
                    _state.value.phase == VpnPhase.CONNECTED
                }
                if (result) return@launch
                attempt += 1
            }
        }
    }

    private fun awaitPortFree(port: Int, timeoutMs: Long) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val busy = runCatching {
                java.net.ServerSocket(port, 1, java.net.InetAddress.getByName("127.0.0.1")).use { true }
            }.getOrDefault(false)
            if (busy) return
            runCatching { Thread.sleep(60L) }
        }
    }

    private fun awaitSocks(port: Int, timeoutMs: Long): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (stopping) return false
            val ok = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("127.0.0.1", port), 250)
                }
                true
            }.getOrDefault(false)
            if (ok) return true
            runCatching { Thread.sleep(80L) }
        }
        return false
    }

    private fun applySplitRouting(
        builder: Builder,
        mode: String,
        packages: Set<String>,
    ) {
        val plan = SplitTunnel.routingPlan(mode, packages, packageName)
        plan.allowed.forEach { pkg ->
            runCatching { builder.addAllowedApplication(pkg) }
                .onFailure { error ->
                    if (error !is PackageManager.NameNotFoundException) {
                        android.util.Log.w(TAG, "addAllowedApplication failed", error)
                    }
                }
        }
        plan.disallowed.forEach { pkg ->
            runCatching { builder.addDisallowedApplication(pkg) }
                .onFailure { error ->
                    if (error !is PackageManager.NameNotFoundException) {
                        android.util.Log.w(TAG, "addDisallowedApplication failed", error)
                    }
                }
        }
    }

    private fun startStatsPolling() {
        statsJob?.cancel()
        statsJob = scope.launch {
            var tunnelMisses = 0
            while (running) {
                val alive = runCatching { HevTunnel.TProxyIsRunning() }.getOrDefault(true)
                if (!alive) {
                    tunnelMisses += 1
                    if (tunnelMisses >= 2) {
                        _state.value = _state.value.copy(phase = VpnPhase.ERROR, active = false, error = "Соединение с сервером потеряно")
                        stopSequence()
                        break
                    }
                } else {
                    tunnelMisses = 0
                }
                val array = runCatching { HevTunnel.TProxyGetStats() }.getOrNull()
                if (array != null && array.size >= 4) {
                    val now = System.nanoTime()
                    val current = Stats(upBytes = array[1], downBytes = array[3])
                    val previous = previousStats
                    val elapsed = (now - previousSampleNanos).coerceAtLeast(1L) / 1_000_000_000.0
                    val downMbps = if (previous != null) {
                        ((current.downBytes - previous.downBytes).coerceAtLeast(0L) * 8.0 / 1_000_000.0) / elapsed
                    } else 0.0
                    val upMbps = if (previous != null) {
                        ((current.upBytes - previous.upBytes).coerceAtLeast(0L) * 8.0 / 1_000_000.0) / elapsed
                    } else 0.0
                    previousStats = current
                    previousSampleNanos = now
                    _state.value = _state.value.copy(
                        upBytes = current.upBytes,
                        downBytes = current.downBytes,
                        downMbps = downMbps,
                        upMbps = upMbps,
                    )
                }
                val screenOn = runCatching {
                    (getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isInteractive
                }.getOrDefault(true)
                if (screenOn && System.currentTimeMillis() - lastNotifyAt >= notifyInterval) {
                    notifyNow()
                    lastNotifyAt = System.currentTimeMillis()
                }
                delay(STATS_INTERVAL_MS)
            }
        }
    }

    private fun notifyNow() {
        synchronized(notifyLock) {
            if (stopping || !running) return
            val state = _state.value
            val manager = getSystemService(NotificationManager::class.java)
            runCatching { manager.notify(NOTIFICATION_ID, buildNotification(state)) }
        }
    }

    private fun cancelNotification() {
        synchronized(notifyLock) {
            val manager = getSystemService(NotificationManager::class.java)
            runCatching { manager.cancel(NOTIFICATION_ID) }
        }
    }

    private fun finishForeground() {
        cancelNotification()
        if (foregroundStarted) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            foregroundStarted = false
        }
        stopSelf()
    }

    override fun onRevoke() {
        stopping = true
        scope.launch { stopSequence() }
        super.onRevoke()
    }

    override fun onDestroy() {
        unregisterNetworkCallback()
        if (!stopping && (running || tunnelStarted)) {
            runCatching { HevTunnel.TProxyStopService() }
            runCatching { core.stop() }
            runCatching { tun?.close() }
            tun = null
            running = false
            tunnelStarted = false
            if (_state.value.phase == VpnPhase.CONNECTED) {
                _state.value = _state.value.copy(phase = VpnPhase.DISCONNECTED, active = false, serverName = null)
            }
        }
        scope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(serverName: String) {
        val notification = buildNotification(_state.value.copy(serverName = serverName))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        foregroundStarted = true
    }

    private fun buildNotification(state: VpnState): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Jopes VPN", NotificationManager.IMPORTANCE_LOW).apply {
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        val open = packageManager.getLaunchIntentForPackage(packageName)
        val contentPending = open?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val stopIntent = Intent(this, JopesVpnService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(this, 1, stopIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val views = RemoteViews(packageName, R.layout.notification_vpn_big)
        val stopViews = RemoteViews(packageName, R.layout.notification_vpn_small)

        val elapsedSeconds = if (state.active && connectedAt > 0L) {
            ((System.currentTimeMillis() - connectedAt) / 1000L).coerceAtLeast(0L)
        } else 0L
        val timerText = formatTimer(elapsedSeconds)
        val serverText = state.serverName.orEmpty().ifBlank { "Подключение…" }
        val downText = String.format(Locale.US, "%.1f Мбит/с", state.downMbps)
        val upText = String.format(Locale.US, "%.1f Мбит/с", state.upMbps)
        val trafficText = "За сессию: ↓ ${formatBytes(state.downBytes)} · ↑ ${formatBytes(state.upBytes)}"

        views.setTextViewText(R.id.notif_title, "Jopes VPN")
        views.setTextViewText(R.id.notif_timer, timerText)
        views.setTextViewText(R.id.notif_server, serverText)
        views.setTextViewText(R.id.notif_down, downText)
        views.setTextViewText(R.id.notif_up, upText)
        views.setTextViewText(R.id.notif_traffic, trafficText)

        stopViews.setTextViewText(R.id.notif_title, "Jopes VPN")
        stopViews.setTextViewText(R.id.notif_subtitle, "$serverText · $timerText")

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentTitle("Jopes VPN")
            .setContentText(serverText)
            .setContentIntent(contentPending)
            .addAction(Notification.Action.Builder(null, "Отключить", stopPending).build())
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(stopViews)
            .setCustomBigContentView(views)
        return builder.build()
    }

    private fun formatTimer(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes Б"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f КБ", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f МБ", mb)
        return String.format(Locale.US, "%.2f ГБ", mb / 1024.0)
    }

    private data class Stats(val upBytes: Long = 0, val downBytes: Long = 0)

    companion object {
        private val _state = MutableStateFlow(VpnState())
        val state: StateFlow<VpnState> = _state.asStateFlow()

        const val ACTION_START = "com.jopesvpn.vpn.action.START"
        const val ACTION_STOP = "com.jopesvpn.vpn.action.STOP"
        const val EXTRA_OUTBOUND = "outbound"
        const val EXTRA_SERVER_NAME = "server_name"
        const val EXTRA_DNS = "dns"
        const val EXTRA_SPLIT_MODE = "split_mode"
        const val EXTRA_SPLIT_PACKAGES = "split_packages"
        const val EXTRA_AD_BLOCK = "ad_block"
        const val EXTRA_LAN_BYPASS = "lan_bypass"
        const val EXTRA_IPV6_PROTECTION = "ipv6_protection"
        const val SPLIT_ALL = "ALL"
        const val SPLIT_ONLY_SELECTED = "ONLY_SELECTED"
        const val SPLIT_EXCLUDE_SELECTED = "EXCLUDE_SELECTED"
        const val SOCKS_PORT = 10808
        private const val DEFAULT_SOCKS_PORT = 10808
        private const val MTU = 1380
        private const val STATS_INTERVAL_MS = 1000L
        private const val CHANNEL_ID = "jopes_vpn"
        private const val NOTIFICATION_ID = 1001
        private const val TAG = "JopesVpnService"
        private val DEFAULT_DNS = listOf("1.1.1.1", "1.0.0.1")

        fun syncSystemVpn(context: Context): Boolean {
            val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
            val active = manager.activeNetwork ?: return false
            val caps = manager.getNetworkCapabilities(active) ?: return false
            return caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        }

        fun start(
            context: Context,
            outbound: String,
            serverName: String,
            dns: String = "",
            splitMode: String = SPLIT_ALL,
            splitPackages: Set<String> = emptySet(),
            adBlock: Boolean = false,
            lanBypass: Boolean = true,
            ipv6Protection: Boolean = true,
        ) {
            _state.value = VpnState(
                phase = VpnPhase.CONNECTING,
                active = false,
                serverName = serverName,
            )
            val intent = Intent(context, JopesVpnService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_OUTBOUND, outbound)
                .putExtra(EXTRA_SERVER_NAME, serverName)
                .putExtra(EXTRA_DNS, dns)
                .putExtra(EXTRA_SPLIT_MODE, splitMode)
                .putExtra(EXTRA_SPLIT_PACKAGES, splitPackages.toTypedArray())
                .putExtra(EXTRA_AD_BLOCK, adBlock)
                .putExtra(EXTRA_LAN_BYPASS, lanBypass)
                .putExtra(EXTRA_IPV6_PROTECTION, ipv6Protection)
            context.startForegroundService(intent)
        }

        fun markExternalActive() {
            if (_state.value.phase == VpnPhase.DISCONNECTED) {
                _state.value = VpnState(
                    phase = VpnPhase.CONNECTED,
                    active = true,
                    serverName = null,
                    error = null,
                )
            }
        }

        fun stop(context: Context) {
            if (_state.value.phase != VpnPhase.DISCONNECTED) {
                _state.value = _state.value.copy(phase = VpnPhase.STOPPING)
            }
            val intent = Intent(context, JopesVpnService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
                .onFailure { runCatching { context.stopService(intent) } }
        }
    }
}
