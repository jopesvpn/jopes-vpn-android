package com.jopesvpn.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.widget.RemoteViews
import com.jopesvpn.vpn.R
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale

class JopesVpnService : VpnService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tun: ParcelFileDescriptor? = null
    private val core = XrayCore()
    private var running = false
    private var connectJob: Job? = null
    private var statsJob: Job? = null
    private var previousStats: Stats? = null
    private var previousSampleNanos = 0L
    private var connectedAt = 0L
    private var activeServerName = ""
    @Volatile
    private var stopping = false
    private val cleanupLock = Any()
    private val notifyLock = Any()
    @Volatile
    private var cleaned = false
    @Volatile
    private var foregroundStarted = false
    @Volatile
    private var tunnelStarted = false
    @Volatile
    private var nativeStopThread: Thread? = null
    @Volatile
    private var generation = 0

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        android.util.Log.i(TAG, "onStartCommand action=${intent?.action} startId=$startId running=$running stopping=$stopping cleaned=$cleaned tunnelStarted=$tunnelStarted fg=$foregroundStarted")
        when (intent?.action) {
            ACTION_START -> {
                val outbound = intent.getStringExtra(EXTRA_OUTBOUND)
                if (outbound.isNullOrBlank()) {
                    stopVpn()
                    return START_NOT_STICKY
                }
                val serverName = intent.getStringExtra(EXTRA_SERVER_NAME).orEmpty()
                val dns = intent.getStringExtra(EXTRA_DNS).orEmpty()
                val splitMode = intent.getStringExtra(EXTRA_SPLIT_MODE) ?: SPLIT_ALL
                val splitPackages = intent.getStringArrayExtra(EXTRA_SPLIT_PACKAGES)?.toSet().orEmpty()
                val currentGeneration = generation + 1
                generation = currentGeneration
                stopping = false
                cleaned = false
                tunnelStarted = false
                foregroundStarted = false
                activeServerName = serverName
                startForegroundCompat(serverName)
                connectJob?.cancel()
                connectJob = scope.launch {
                    prepareForStart()
                    connect(outbound, serverName, dns, splitMode, splitPackages)
                }
            }
            ACTION_STOP -> {
                stopping = true
                connectJob?.cancel()
                connectJob = null
                stopVpn()
            }
            else -> {
                stopping = true
                stopVpn()
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun prepareForStart() {
        stopping = true
        statsJob?.cancel()
        statsJob = null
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
            }, "jopes-vpn-restart")
            nativeStopThread = thread
            thread.start()
            runCatching { thread.join(4000) }
        } else {
            runCatching { nativeStopThread?.join(4000) }
            core.stop()
        }
        stopping = false
    }

    private fun connect(
        outboundJson: String,
        serverName: String,
        dns: String,
        splitMode: String,
        splitPackages: Set<String>,
    ) {
        android.util.Log.i(TAG, "connect begin server=$serverName running=$running stopping=$stopping cleaned=$cleaned")
        if (running || stopping) return
        try {
            runCatching { nativeStopThread?.join(4000) }
            if (running || stopping) return
            val outbound = Json.parseToJsonElement(outboundJson) as JsonObject
            val dnsServers = dns.split(',').map(String::trim).filter(String::isNotBlank)
                .ifEmpty { DEFAULT_DNS }
            val config = XrayConfig.build(outbound, SOCKS_PORT, dns = dnsServers)

            val builder = Builder()
                .setSession("Jopes VPN")
                .setMtu(MTU)
                .addAddress("198.18.0.1", 30)
                .addDnsServer("1.1.1.1")
                .addDnsServer("1.0.0.1")
            builder.addRoute("0.0.0.0", 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false)
            }
            applySplitRouting(builder, splitMode, splitPackages)
            dnsServers.forEach { runCatching { builder.addDnsServer(it) } }

            val fd = builder.establish() ?: throw IllegalStateException("VPN permission denied")
            if (stopping) {
                runCatching { fd.close() }
                return
            }
            tun = fd

            core.initEnv(applicationInfo.nativeLibraryDir)
            core.start(config)
            if (!awaitSocks(SOCKS_PORT, 6000L)) {
                throw IllegalStateException("Xray core did not start")
            }
            val configFile = File(cacheDir, "hev-socks5-tunnel.yml")
            configFile.writeText(HevConfig.build(SOCKS_PORT))
            if (!HevTunnel.TProxyStartService(configFile.absolutePath, fd.fd)) {
                throw IllegalStateException("hev-socks5-tunnel failed to start")
            }
            tunnelStarted = true
            if (stopping) {
                runCatching { fd.close() }
                stopNative()
                return
            }
            running = true
            android.util.Log.i(TAG, "connect success")
            connectedAt = System.currentTimeMillis()
            previousStats = null
            previousSampleNanos = System.nanoTime()
            activeServerName = serverName
            _state.value = VpnState(
                active = true,
                serverName = serverName,
                connectedAt = connectedAt,
                splitMode = splitMode,
                splitPackages = splitPackages,
            )
            android.util.Log.i(TAG, "state set active=true")
            notifyNow()
            startStatsPolling()
        } catch (error: Throwable) {
            if (error is kotlinx.coroutines.CancellationException) {
                runCatching { tun?.close() }
                tun = null
                core.stop()
                return
            }
            android.util.Log.e(TAG, "VPN start failed", error)
            val message = error.message ?: error.javaClass.simpleName
            _state.value = VpnState(active = false, serverName = null, error = message)
            stopping = true
            teardown(keepError = true)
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
        android.util.Log.i(TAG, "split routing mode=$mode allowed=${plan.allowed} disallowed=${plan.disallowed}")
        plan.allowed.forEach { pkg ->
            runCatching { builder.addAllowedApplication(pkg) }
                .onFailure { error ->
                    if (error !is PackageManager.NameNotFoundException) {
                        android.util.Log.w(TAG, "addAllowedApplication failed for $pkg", error)
                    }
                }
        }
        plan.disallowed.forEach { pkg ->
            runCatching { builder.addDisallowedApplication(pkg) }
                .onFailure { error ->
                    if (error !is PackageManager.NameNotFoundException) {
                        android.util.Log.w(TAG, "addDisallowedApplication failed for $pkg", error)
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
                        _state.value = VpnState(active = false, serverName = null, error = "Соединение с сервером потеряно")
                        stopVpn(keepError = true)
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
                notifyNow()
                delay(STATS_INTERVAL_MS)
            }
        }
    }

    private fun notifyNow() {
        synchronized(notifyLock) {
            if (stopping || !running) return
            val state = _state.value
            val manager = getSystemService(NotificationManager::class.java)
            runCatching {
                manager.notify(NOTIFICATION_ID, buildNotification(state))
            }
        }
    }

    private fun cancelNotification() {
        synchronized(notifyLock) {
            val manager = getSystemService(NotificationManager::class.java)
            runCatching { manager.cancel(NOTIFICATION_ID) }
        }
    }

    private fun stopNative() {
        val thread = Thread({
            runCatching { HevTunnel.TProxyStopService() }
            core.stop()
        }, "jopes-vpn-teardown")
        nativeStopThread = thread
        thread.start()
    }

    private fun stopVpn(keepError: Boolean = false) {
        android.util.Log.i(TAG, "stopVpn keepError=$keepError running=$running tunnelStarted=$tunnelStarted cleaned=$cleaned")
        stopping = true
        if (!keepError) {
            _state.value = VpnState(active = false, serverName = null)
            android.util.Log.i(TAG, "state set active=false in stopVpn")
        }
        teardown(keepError)
    }

    private fun teardown(keepError: Boolean) {
        val stopGeneration = generation
        android.util.Log.i(TAG, "teardown enter keepError=$keepError running=$running tunnelStarted=$tunnelStarted cleaned=$cleaned")
        val fd: ParcelFileDescriptor?
        val shouldStopNative: Boolean
        synchronized(cleanupLock) {
            if (cleaned) return
            cleaned = true
            statsJob?.cancel()
            statsJob = null
            shouldStopNative = running || tunnelStarted
            running = false
            tunnelStarted = false
            connectedAt = 0L
            fd = tun
            tun = null
        }
        android.util.Log.i(TAG, "teardown closing fd=$fd stopNative=$shouldStopNative")
        runCatching { fd?.close() }
        if (stopGeneration == generation) {
            cancelNotification()
            if (foregroundStarted) {
                runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
                foregroundStarted = false
            }
            stopSelf()
        }
        if (shouldStopNative) {
            stopNative()
        } else {
            core.stop()
        }
    }

    override fun onRevoke() {
        android.util.Log.i(TAG, "onRevoke called running=$running stopping=$stopping")
        stopping = true
        connectJob?.cancel()
        _state.value = VpnState(active = false, serverName = null)
        teardown(keepError = false)
        super.onRevoke()
    }

    override fun onDestroy() {
        android.util.Log.i(TAG, "onDestroy running=$running tunnelStarted=$tunnelStarted")
        if (!stopping && (running || connectJob?.isActive == true)) {
            super.onDestroy()
            return
        }
        stopping = true
        teardown(keepError = false)
        scope.cancel()
        super.onDestroy()
    }

    private fun startForegroundCompat(serverName: String) {
        val notification = buildNotification(_state.value.copy(serverName = serverName))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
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
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
        val stopIntent = Intent(this, JopesVpnService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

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
            .addAction(
                Notification.Action.Builder(
                    null,
                    "Отключить",
                    stopPending,
                ).build()
            )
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

    data class VpnState(
        val active: Boolean = false,
        val serverName: String? = null,
        val error: String? = null,
        val upBytes: Long = 0,
        val downBytes: Long = 0,
        val downMbps: Double = 0.0,
        val upMbps: Double = 0.0,
        val connectedAt: Long = 0L,
        val splitMode: String = SPLIT_ALL,
        val splitPackages: Set<String> = emptySet(),
    )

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
        const val SPLIT_ALL = "ALL"
        const val SPLIT_ONLY_SELECTED = "ONLY_SELECTED"
        const val SPLIT_EXCLUDE_SELECTED = "EXCLUDE_SELECTED"
        const val SOCKS_PORT = 10808
        private const val MTU = 1420
        private const val STATS_INTERVAL_MS = 1000L
        private const val CHANNEL_ID = "jopes_vpn"
        private const val NOTIFICATION_ID = 1001
        private const val TAG = "JopesVpnService"
        private val DEFAULT_DNS = listOf("1.1.1.1", "1.0.0.1")

        fun start(
            context: Context,
            outbound: String,
            serverName: String,
            dns: String = "",
            splitMode: String = SPLIT_ALL,
            splitPackages: Set<String> = emptySet(),
        ) {
            _state.value = VpnState(active = false, serverName = serverName)
            val intent = Intent(context, JopesVpnService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_OUTBOUND, outbound)
                .putExtra(EXTRA_SERVER_NAME, serverName)
                .putExtra(EXTRA_DNS, dns)
                .putExtra(EXTRA_SPLIT_MODE, splitMode)
                .putExtra(EXTRA_SPLIT_PACKAGES, splitPackages.toTypedArray())
            context.startForegroundService(intent)
        }

        fun isRunning(): Boolean = _state.value.active

        fun stop(context: Context) {
            android.util.Log.i("JopesVpnService", "companion stop called")
            _state.value = VpnState(active = false, serverName = null)
            android.util.Log.i("JopesVpnService", "state set active=false in companion stop")
            runCatching {
                context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
            }
            val intent = Intent(context, JopesVpnService::class.java)
            runCatching { context.startService(intent.setAction(ACTION_STOP)) }
                .onFailure { runCatching { context.stopService(intent) } }
        }
    }
}
