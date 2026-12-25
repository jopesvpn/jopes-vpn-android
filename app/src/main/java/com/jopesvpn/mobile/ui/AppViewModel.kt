package com.jopesvpn.mobile.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jopesvpn.network.ApiException
import com.jopesvpn.network.AppPreferences
import com.jopesvpn.network.AppSettingsStore
import com.jopesvpn.network.ConnectionStore
import com.jopesvpn.network.DeviceIdentity
import com.jopesvpn.network.JopesApi
import java.io.File
import com.jopesvpn.network.MobileWire
import com.jopesvpn.network.ServerSpeedTester
import com.jopesvpn.network.SessionStore
import com.jopesvpn.network.SubscriptionCache
import com.jopesvpn.network.SpeedPhase
import com.jopesvpn.network.SplitTunnelMode
import com.jopesvpn.network.PendingUpdate
import com.jopesvpn.network.UpdateManager
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.SubscriptionException
import com.jopesvpn.subscription.SubscriptionParser
import com.jopesvpn.subscription.pingPorts
import com.jopesvpn.vpn.JopesVpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

@Immutable
data class ServerSpeedResult(
    val serverIndex: Int,
    val serverName: String,
    val pingMs: Int? = null,
    val jitterMs: Int? = null,
    val lossPercent: Int? = null,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val measuredAt: Long = 0L,
    val status: String = "Ожидание",
    val failed: Boolean = false,
)

@Immutable
data class SpeedUiState(
    val running: Boolean = false,
    val phase: SpeedPhase = SpeedPhase.Done,
    val progress: Float = 0f,
    val pingMs: Int? = null,
    val jitterMs: Int? = null,
    val lossPercent: Int? = null,
    val liveDownloadMbps: Double = 0.0,
    val liveUploadMbps: Double = 0.0,
    val result: com.jopesvpn.network.SpeedResult? = null,
    val error: String? = null,
    val currentIndex: Int = -1,
    val currentName: String? = null,
    val completed: Int = 0,
    val total: Int = 0,
    val results: List<ServerSpeedResult> = emptyList(),
    val pendingConfirmIndex: Int? = null,
    val pendingMeasureAll: Boolean = false,
)

@Immutable
data class AppUiState(
    val loggedIn: Boolean = false,
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val error: String? = null,
    val subscription: MobileWire.SubscriptionDto? = null,
    val servers: List<ServerProfile> = emptyList(),
    val plans: List<MobileWire.PlanDto> = emptyList(),
    val botUrl: String? = null,
    val selectedServer: Int = 0,
    val connectedServer: String? = null,
    val preferences: AppPreferences = AppPreferences(),
    val pings: Map<String, Int?> = emptyMap(),
    val pingSamples: Map<String, List<Int>> = emptyMap(),
    val pingUnreachable: Set<String> = emptySet(),
    val pingRefreshing: Boolean = false,
    val speed: SpeedUiState = SpeedUiState(),
    val update: MobileWire.VersionDto? = null,
    val updateChecking: Boolean = false,
    val updateError: String? = null,
    val pendingUpdate: PendingUpdate? = null,
    val updateDownloading: Boolean = false,
    val updateProgress: Float = 0f,
    val updateReadyFile: String? = null,
    val updateDismissed: Boolean = false,
    val updateNeedsPermission: Boolean = false,
    val telegramId: Long? = null,
    val username: String? = null,
    val displayName: String? = null,
    val avatarUrl: String? = null,
    val skippedNodes: Int = 0,
)

class AppViewModel(
    private val api: JopesApi,
    private val sessionStore: SessionStore,
    private val parser: SubscriptionParser,
    private val settingsStore: AppSettingsStore,
    private val speedTester: ServerSpeedTester,
    private val deviceIdentity: DeviceIdentity,
    private val updateManager: UpdateManager,
    private val connectionStore: ConnectionStore,
    private val subscriptionCache: SubscriptionCache,
) : ViewModel() {
    private val _state = MutableStateFlow(
        run {
            val cached = if (sessionStore.token != null) subscriptionCache.load() else null
            val parsed = cached?.let { runCatching { parser.parseDetailed(it.payload) }.getOrNull() }
            AppUiState(
                loggedIn = sessionStore.token != null,
                subscription = cached?.subscription,
                servers = parsed?.profiles.orEmpty(),
                skippedNodes = parsed?.skipped ?: 0,
                preferences = settingsStore.preferences.value,
                telegramId = sessionStore.telegramId,
                username = sessionStore.username,
                displayName = sessionStore.displayName,
                avatarUrl = avatarUrlFor(sessionStore.username),
            )
        }
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var pingsJob: Job? = null
    private var activePingJob: Job? = null
    private var idlePingJob: Job? = null
    private var speedJob: Job? = null
    private var monitoring = false
    private val pingSamples = mutableMapOf<String, MutableList<Int>>()
    private val pingFailures = mutableMapOf<String, Int>()
    private val probeLocks = ConcurrentHashMap<String, Mutex>()

    init {
        if (sessionStore.token != null) {
            refresh(initial = true)
            checkUpdate(silent = true)
        }
    }

    fun login(key: String) {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                api.login(key)
                _state.update {
                    it.copy(
                        loggedIn = true,
                        loading = false,
                        telegramId = sessionStore.telegramId,
                        username = sessionStore.username,
                        displayName = sessionStore.displayName,
                        avatarUrl = avatarUrlFor(sessionStore.username),
                    )
                }
                refresh(initial = true)
            } catch (error: ApiException) {
                _state.update {
                    it.copy(
                        loading = false,
                        error = if (error.status == 401) "Не удалось войти. Проверь ключ и повтори."
                        else friendly(error),
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(loading = false, error = "Не удалось связаться с сервисом. Проверь соединение.")
                }
            }
        }
    }

    fun refresh(initial: Boolean = false) {
        if (_state.value.refreshing) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = initial,
                    refreshing = true,
                    error = if (initial) null else it.error,
                )
            }
            try {
                val subscription = retryIo { api.subscription() }
                val url = subscription.url
                    ?: throw SubscriptionException("В подписке нет ссылки на серверы.")
                val response = retryIo { api.fetchSubscription(url, deviceIdentity.remnawaveHeaders()) }
                val parsed = parser.parseDetailed(response.body)
                val servers = parsed.profiles
                val plans = runCatching { api.plans() }.getOrNull()
                subscriptionCache.save(subscription, response.body)
                settingsStore.setLastSubscriptionUpdatedAt(System.currentTimeMillis())
                response.updateInterval?.let { hours ->
                    if (hours in 1..24) settingsStore.setRefreshInterval(hours)
                }
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = null,
                        subscription = subscription,
                        servers = servers,
                        skippedNodes = parsed.skipped,
                        plans = plans?.plans ?: it.plans,
                        botUrl = plans?.botUrl ?: subscription.botUrl ?: it.botUrl,
                        preferences = settingsStore.preferences.value,
                        selectedServer = run {
                            val preferred = servers.indexOfFirst { server -> server.id == settingsStore.preferences.value.lastGoodServerId }
                            if (preferred >= 0) preferred else it.selectedServer.coerceIn(0, servers.lastIndex)
                        },
                        pingSamples = it.pingSamples.filterKeys { name -> servers.any { server -> server.name == name } },
                        pingUnreachable = it.pingUnreachable.filterTo(mutableSetOf()) { name -> servers.any { server -> server.name == name } },
                    )
                }
            } catch (error: ApiException) {
                if (error.status == 401) {
                    sessionStore.clear()
                    _state.update {
                        AppUiState(
                            loggedIn = false,
                            error = "Сессия истекла. Войди заново по новому ключу.",
                            preferences = settingsStore.preferences.value,
                        )
                    }
                } else {
                    _state.update {
                        it.copy(loading = false, refreshing = false, error = friendly(error))
                    }
                }
            } catch (error: SubscriptionException) {
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = error.message ?: "Не удалось разобрать подписку.",
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = if (it.servers.isEmpty()) "Не удалось обновить подписку. Проверь соединение." else null,
                    )
                }
            }
        }
    }

    private suspend fun <T> retryIo(block: suspend () -> T): T {
        var last: Throwable? = null
        repeat(4) { attempt ->
            try {
                return block()
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (error: ApiException) {
                if (error.status in 400..499 && error.status != 408 && error.status != 429) throw error
                last = error
            } catch (error: Exception) {
                last = error
            }
            if (attempt < 3) kotlinx.coroutines.delay(600L * (attempt + 1) + (attempt * 250L))
        }
        throw last ?: IllegalStateException("network")
    }

    fun selectServer(index: Int) {
        val servers = _state.value.servers
        if (index !in servers.indices) return
        _state.update { it.copy(selectedServer = index) }
        if (monitoring) {
            restartActivePing()
            restartIdlePing()
        }
    }

    fun pickFastestServer(): Int? {
        val current = _state.value
        val best = current.servers.withIndex()
            .filter { (_, server) -> current.pings[server.name] != null && server.name !in current.pingUnreachable }
            .minByOrNull { (_, server) -> current.pings[server.name] ?: Int.MAX_VALUE }
            ?.index ?: return null
        selectServer(best)
        return best
    }

    fun toggleFavorite(id: String) {
        settingsStore.toggleFavorite(id)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun startPingMonitoring() {
        if (monitoring) return
        monitoring = true
        restartActivePing()
        restartIdlePing()
    }

    fun stopPingMonitoring() {
        monitoring = false
        activePingJob?.cancel()
        activePingJob = null
        idlePingJob?.cancel()
        idlePingJob = null
    }

    private fun restartActivePing() {
        activePingJob?.cancel()
        activePingJob = viewModelScope.launch {
            while (isActive) {
                val server = _state.value.servers.getOrNull(_state.value.selectedServer)
                if (server == null) {
                    delay(ACTIVE_PING_INTERVAL_MS)
                    continue
                }
                val ms = probeLocked(server)
                recordPing(server.name, ms)
                delay(ACTIVE_PING_INTERVAL_MS)
            }
        }
    }

    private fun restartIdlePing() {
        idlePingJob?.cancel()
        idlePingJob = viewModelScope.launch {
            while (isActive) {
                val current = _state.value
                val selectedIndex = current.selectedServer
                val others = current.servers.withIndex()
                    .filter { it.index != selectedIndex }
                    .map { it.value }
                if (others.isNotEmpty()) {
                    others.map { server ->
                        async(Dispatchers.IO) { server.name to probeLocked(server) }
                    }.awaitAll().forEach { (name, ms) -> recordPing(name, ms) }
                }
                delay(IDLE_PING_INTERVAL_MS)
            }
        }
    }

    private fun recordPing(name: String, ms: Int?) {
        val samples = pingSamples.getOrPut(name) { mutableListOf() }
        if (ms != null) {
            samples += ms
            if (samples.size > MAX_PING_SAMPLES) samples.removeAt(0)
            pingFailures[name] = 0
        } else {
            pingFailures[name] = (pingFailures[name] ?: 0) + 1
        }
        val failures = pingFailures[name] ?: 0
        val unreachable = failures >= UNREACHABLE_FAILURES
        val window = samples.takeLast(SMOOTH_WINDOW).sorted()
        val median = if (window.isNotEmpty() && !unreachable) window[window.size / 2] else null
        _state.update { state ->
            val pings = when {
                unreachable -> state.pings + (name to null)
                median != null -> state.pings + (name to median)
                else -> state.pings
            }
            state.copy(
                pings = pings,
                pingSamples = state.pingSamples + (name to samples.toList()),
                pingUnreachable = if (unreachable) state.pingUnreachable + name else state.pingUnreachable - name,
            )
        }
    }

    private suspend fun probeLocked(server: ServerProfile): Int? =
        probeLocks.getOrPut(server.name) { Mutex() }.withLock { probe(server) }

    private suspend fun probe(server: ServerProfile): Int? = withContext(Dispatchers.IO) {
        for (port in server.pingPorts()) {
            val started = System.nanoTime()
            val result = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(server.address, port), PING_TIMEOUT_MS)
                }
                ((System.nanoTime() - started) / 1_000_000L).toInt()
            }.getOrNull()
            if (result != null) return@withContext result
        }
        null
    }

    fun markConnected(serverName: String?) {
        _state.update { it.copy(connectedServer = serverName) }
        if (!serverName.isNullOrBlank()) {
            val server = _state.value.servers.firstOrNull { it.name == serverName }
            if (server != null) settingsStore.setLastGoodServer(server.id, server.name)
            settingsStore.setLastConnectedAt(System.currentTimeMillis())
        }
    }

    fun loadAvatar(context: android.content.Context) {
        val app = context.applicationContext
        viewModelScope.launch {
            val bytes = api.avatar()
            if (bytes != null) {
                val file = File(app.cacheDir, "avatar.jpg")
                runCatching {
                    file.writeBytes(bytes)
                    _state.update { it.copy(avatarUrl = "file://${file.absolutePath}") }
                }
            }
        }
    }

    private fun avatarUrlFor(username: String?): String? {
        val clean = username?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() } ?: return null
        return "https://t.me/i/userpic/320/$clean.jpg"
    }

    fun setShowIp(enabled: Boolean) {
        settingsStore.setShowIp(enabled)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setSplitMode(mode: SplitTunnelMode) {
        settingsStore.setSplitMode(mode)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setSplitPackages(packages: Set<String>) {
        settingsStore.setSplitPackages(packages)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setCustomDns(value: String, preset: com.jopesvpn.network.DnsPreset) {
        settingsStore.setCustomDns(value, preset)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setAutoRefresh(enabled: Boolean) {
        settingsStore.setAutoRefresh(enabled)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setRefreshInterval(hours: Int) {
        settingsStore.setRefreshInterval(hours)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setTheme(mode: com.jopesvpn.network.ThemeMode) {
        settingsStore.setTheme(mode)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setLanguage(language: com.jopesvpn.network.AppLanguage) {
        settingsStore.setLanguage(language)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setAdBlock(enabled: Boolean) {
        settingsStore.setAdBlock(enabled)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setLanBypass(enabled: Boolean) {
        settingsStore.setLanBypass(enabled)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setIpv6Protection(enabled: Boolean) {
        settingsStore.setIpv6Protection(enabled)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setAutoConnectOnBoot(enabled: Boolean) {
        settingsStore.setAutoConnectOnBoot(enabled)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setNotificationSpeed(enabled: Boolean) {
        settingsStore.setNotificationSpeed(enabled)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setAppIcon(mode: com.jopesvpn.network.AppIconMode) {
        settingsStore.setAppIcon(mode)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun requestMeasure(serverIndex: Int, onDisconnect: () -> Unit = {}) {
        val servers = _state.value.servers
        if (_state.value.speed.running || servers.isEmpty()) return
        val index = serverIndex.coerceIn(0, servers.lastIndex)
        val vpn = JopesVpnService.state.value
        val needStop = vpn.active && vpn.serverName != servers[index].name
        if (needStop) {
            onDisconnect()
            viewModelScope.launch {
                kotlinx.coroutines.delay(900L)
                startMeasure(index)
            }
            return
        }
        startMeasure(index)
    }

    fun requestMeasureAll(onDisconnect: () -> Unit = {}) {
        val current = _state.value
        if (current.speed.running || current.servers.isEmpty()) return
        if (JopesVpnService.state.value.active) {
            onDisconnect()
            viewModelScope.launch {
                kotlinx.coroutines.delay(900L)
                startMeasureAll()
            }
            return
        }
        startMeasureAll()
    }

    fun cancelMeasure() {
        speedJob?.cancel()
        speedJob = null
        _state.update {
            it.copy(
                speed = it.speed.copy(
                    running = false,
                    phase = SpeedPhase.Done,
                    pendingConfirmIndex = null,
                    pendingMeasureAll = false,
                    results = it.speed.results.map { r ->
                        if (r.status == "Проверка…") r.copy(status = "Отменено") else r
                    },
                )
            )
        }
    }

    private fun startMeasure(index: Int) {
        val servers = _state.value.servers
        val server = servers.getOrNull(index) ?: return
        speedJob?.cancel()
        speedJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    speed = SpeedUiState(
                        running = true,
                        phase = SpeedPhase.Ping,
                        total = 1,
                        currentIndex = index,
                        currentName = server.name,
                        results = listOf(ServerSpeedResult(index, server.name, status = "Проверка…")),
                    )
                )
            }
            runSingleMeasure(index, server)
        }
    }

    private fun startMeasureAll() {
        val servers = _state.value.servers
        if (servers.isEmpty()) return
        speedJob?.cancel()
        speedJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    speed = SpeedUiState(
                        running = true,
                        phase = SpeedPhase.Ping,
                        total = servers.size,
                        completed = 0,
                        results = servers.mapIndexed { idx, s -> ServerSpeedResult(idx, s.name, status = "Ожидание") },
                    )
                )
            }
            servers.forEachIndexed { index, server ->
                if (!isActive) return@launch
                _state.update { it.copy(speed = it.speed.copy(currentIndex = index, currentName = server.name, phase = SpeedPhase.Ping, progress = 0f, liveDownloadMbps = 0.0, liveUploadMbps = 0.0, pingMs = null)) }
                runSingleMeasure(index, server, updateSummary = false)
                _state.update { it.copy(speed = it.speed.copy(completed = index + 1)) }
            }
            _state.update { it.copy(speed = it.speed.copy(running = false, phase = SpeedPhase.Done)) }
        }
    }

    private suspend fun runSingleMeasure(index: Int, server: ServerProfile, updateSummary: Boolean = true) {
        try {
            val json = XrayConfigEncoder.encode(server)
            val prefs = _state.value.preferences
            val accurate = prefs.speedMode == "accurate"
            val downloadSeconds = if (accurate) 5.0 else 2.5
            val uploadSeconds = if (accurate) 4.0 else 2.0
            val vpn = JopesVpnService.state.value
            val activePort = if (vpn.active && vpn.serverName == server.name) vpn.socksPort else null
            val outcome = speedTester.measure(
                outboundJson = json,
                activeProxyPort = activePort,
                adBlock = prefs.adBlock,
                lanBypass = prefs.lanBypass,
                downloadSeconds = downloadSeconds,
                uploadSeconds = uploadSeconds,
            ) { progress ->
                _state.update { current ->
                    current.copy(
                        speed = current.speed.copy(
                            running = true,
                            phase = progress.phase,
                            progress = progress.fraction,
                            pingMs = progress.pingMs ?: current.speed.pingMs,
                            jitterMs = progress.jitterMs ?: current.speed.jitterMs,
                            lossPercent = progress.lossPercent ?: current.speed.lossPercent,
                            liveDownloadMbps = progress.downloadMbps,
                            liveUploadMbps = progress.uploadMbps,
                        )
                    )
                }
            }
            val result = outcome.result
            _state.update { current ->
                val updated = current.speed.results.map {
                    if (it.serverIndex != index) it
                    else if (result == null) {
                        it.copy(status = outcome.error ?: "Сервер недоступен", failed = true)
                    } else {
                        it.copy(
                            pingMs = result.pingMs,
                            jitterMs = result.jitterMs,
                            lossPercent = result.lossPercent,
                            downloadMbps = result.downloadMbps,
                            uploadMbps = result.uploadMbps,
                            measuredAt = result.measuredAt,
                            status = "Готово",
                            failed = false,
                        )
                    }
                }
                current.copy(
                    speed = current.speed.copy(
                        running = if (updateSummary) false else current.speed.running,
                        phase = if (updateSummary) SpeedPhase.Done else current.speed.phase,
                        completed = if (updateSummary) 1 else current.speed.completed,
                        results = updated,
                        result = if (updateSummary) (result ?: current.speed.result) else current.speed.result,
                        error = if (updateSummary && result == null) outcome.error ?: "Не удалось выполнить замер." else current.speed.error,
                    )
                )
            }
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            _state.update {
                it.copy(
                    speed = it.speed.copy(
                        running = if (updateSummary) false else it.speed.running,
                        phase = if (updateSummary) SpeedPhase.Done else it.speed.phase,
                        error = "Не удалось выполнить замер. Проверь соединение и повтори.",
                    )
                )
            }
        }
    }

    fun measurePings() {
        val servers = _state.value.servers
        if (servers.isEmpty() || _state.value.pingRefreshing) return
        pingsJob?.cancel()
        pingsJob = viewModelScope.launch {
            _state.update { it.copy(pingRefreshing = true) }
            try {
                servers.map { server ->
                    async(Dispatchers.IO) { server.name to probeLocked(server) }
                }.awaitAll().forEach { (name, ms) -> recordPing(name, ms) }
            } finally {
                _state.update { it.copy(pingRefreshing = false) }
            }
        }
    }

    fun checkUpdate(silent: Boolean = false) {
        if (_state.value.updateChecking) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    updateChecking = true,
                    updateError = null,
                    updateDismissed = if (silent) it.updateDismissed else false,
                )
            }
            try {
                val version = api.version()
                val currentCode = updateManager.currentVersionCode()
                val pending = updateManager.pendingUpdate(version, currentCode)
                _state.update {
                    it.copy(
                        updateChecking = false,
                        update = version,
                        pendingUpdate = pending,
                        updateDismissed = if (pending == null) true else it.updateDismissed,
                    )
                }
            } catch (error: ApiException) {
                _state.update {
                    it.copy(
                        updateChecking = false,
                        updateError = if (silent) it.updateError else friendly(error),
                    )
                }
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        updateChecking = false,
                        updateError = if (silent) it.updateError else "Не удалось проверить обновления. Проверь соединение.",
                    )
                }
            }
        }
    }

    fun downloadUpdate() {
        val pending = _state.value.pendingUpdate ?: return
        if (_state.value.updateDownloading) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    updateDownloading = true,
                    updateProgress = 0f,
                    updateError = null,
                    updateReadyFile = null,
                )
            }
            val result = updateManager.download(pending) { progress ->
                _state.update { it.copy(updateProgress = progress) }
            }
            result.fold(
                onSuccess = { file ->
                    _state.update {
                        it.copy(
                            updateDownloading = false,
                            updateProgress = 1f,
                            updateReadyFile = file.absolutePath,
                        )
                    }
                },
                onFailure = { error ->
                    _state.update {
                        it.copy(
                            updateDownloading = false,
                            updateError = error.message ?: "Не удалось скачать обновление.",
                        )
                    }
                },
            )
        }
    }

    fun installUpdate() {
        val path = _state.value.updateReadyFile ?: return
        val expected = _state.value.pendingUpdate?.sha256.orEmpty()
        val result = updateManager.install(java.io.File(path), expected)
        if (result.isFailure) {
            _state.update { it.copy(updateNeedsPermission = true) }
        }
    }

    fun requestInstallPermission(context: android.content.Context) {
        _state.update { it.copy(updateNeedsPermission = updateManager.canInstallPackages()) }
        runCatching { context.startActivity(updateManager.installPermissionsIntent()) }
    }

    fun dismissUpdate() {
        if (_state.value.pendingUpdate?.mandatory == true) return
        _state.update { it.copy(updateDismissed = true) }
    }

    fun logout() {
        viewModelScope.launch {
            runCatching { api.logout() }
            sessionStore.clear()
            connectionStore.clear()
            subscriptionCache.clear()
            _state.value = AppUiState(
                loggedIn = false,
                preferences = settingsStore.preferences.value,
            )
        }
    }

    private companion object {
        const val ACTIVE_PING_INTERVAL_MS = 6000L
        const val IDLE_PING_INTERVAL_MS = 30000L
        const val PING_TIMEOUT_MS = 1800
        const val MAX_PING_SAMPLES = 20
        const val SMOOTH_WINDOW = 3
        const val UNREACHABLE_FAILURES = 3
    }

    private fun friendly(error: ApiException): String = when (error.status) {
        401 -> "Сессия истекла. Войди заново по новому ключу."
        403 -> "Ключ уже использован или устарел. Получи новый в боте."
        404 -> "Аккаунт не найден. Напиши в бота, чтобы получить доступ."
        400 -> error.message.orEmpty()
        502, 503, 504 -> "Сервер подписки временно не отвечает. Сохранённые серверы остались, попробуй обновить ещё раз."
        else -> error.message?.takeIf { it.isNotBlank() } ?: "Сервис временно недоступен. Попробуй позже."
    }
}

object XrayConfigEncoder {
    fun encode(server: ServerProfile): String =
        kotlinx.serialization.json.Json.encodeToString(
            kotlinx.serialization.json.JsonObject.serializer(),
            server.outbound,
        )
}
