package com.jopesvpn.mobile.ui

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jopesvpn.network.ApiException
import com.jopesvpn.network.AppPreferences
import com.jopesvpn.network.AppSettingsStore
import com.jopesvpn.network.DeviceIdentity
import com.jopesvpn.network.JopesApi
import com.jopesvpn.network.MobileWire
import com.jopesvpn.network.SessionStore
import com.jopesvpn.network.SplitTunnelMode
import com.jopesvpn.network.SpeedPhase
import com.jopesvpn.network.SpeedProgress
import com.jopesvpn.network.SpeedResult
import com.jopesvpn.network.ServerSpeedTester
import com.jopesvpn.network.PendingUpdate
import com.jopesvpn.network.UpdateManager
import com.jopesvpn.subscription.ServerProfile
import com.jopesvpn.subscription.pingPorts
import com.jopesvpn.subscription.SubscriptionException
import com.jopesvpn.subscription.SubscriptionParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

@Immutable
data class ServerSpeedResult(
    val serverIndex: Int,
    val serverName: String,
    val pingMs: Int? = null,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
    val status: String = "Ожидание",
    val failed: Boolean = false,
)

@Immutable
data class SpeedUiState(
    val running: Boolean = false,
    val phase: SpeedPhase = SpeedPhase.Done,
    val progress: Float = 0f,
    val pingMs: Int? = null,
    val liveDownloadMbps: Double = 0.0,
    val liveUploadMbps: Double = 0.0,
    val result: SpeedResult? = null,
    val error: String? = null,
    val currentIndex: Int = -1,
    val currentName: String? = null,
    val completed: Int = 0,
    val total: Int = 0,
    val results: List<ServerSpeedResult> = emptyList(),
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
)

class AppViewModel(
    private val api: JopesApi,
    private val sessionStore: SessionStore,
    private val parser: SubscriptionParser,
    private val settingsStore: AppSettingsStore,
    private val speedTester: ServerSpeedTester,
    private val deviceIdentity: DeviceIdentity,
    private val updateManager: UpdateManager,
) : ViewModel() {
    private val _state = MutableStateFlow(
        AppUiState(
            loggedIn = sessionStore.token != null,
            preferences = settingsStore.preferences.value,
            telegramId = sessionStore.telegramId,
            username = sessionStore.username,
        )
    )
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var pingsJob: kotlinx.coroutines.Job? = null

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
                val subscription = api.subscription()
                val url = subscription.url
                    ?: throw SubscriptionException("В подписке нет ссылки на серверы.")
                val servers = parser.parse(api.fetchText(url, deviceIdentity.remnawaveHeaders()))
                val plans = runCatching { api.plans() }.getOrNull()
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = null,
                        subscription = subscription,
                        servers = servers,
                        plans = plans?.plans ?: it.plans,
                        botUrl = plans?.botUrl ?: subscription.botUrl ?: it.botUrl,
                        selectedServer = it.selectedServer.coerceIn(0, servers.lastIndex),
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
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error = friendly(error),
                        )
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
                        error = "Не удалось обновить подписку. Проверь соединение.",
                    )
                }
            }
        }
    }

    fun selectServer(index: Int) {
        _state.update { it.copy(selectedServer = index) }
    }

    fun markConnected(serverName: String?) {
        _state.update { it.copy(connectedServer = serverName) }
    }

    fun setSplitMode(mode: SplitTunnelMode) {
        settingsStore.setSplitMode(mode)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setSplitPackages(packages: Set<String>) {
        settingsStore.setSplitPackages(packages)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setCustomDns(value: String) {
        settingsStore.setCustomDns(value)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun setAutoRefresh(enabled: Boolean) {
        settingsStore.setAutoRefresh(enabled)
        _state.update { it.copy(preferences = settingsStore.preferences.value) }
    }

    fun measureSpeed() {
        val servers = _state.value.servers
        if (_state.value.speed.running || servers.isEmpty()) return
        viewModelScope.launch {
            _state.update {
                it.copy(
                    speed = SpeedUiState(
                        running = true,
                        phase = SpeedPhase.Ping,
                        total = servers.size,
                        results = servers.mapIndexed { index, server ->
                            ServerSpeedResult(index, server.name, status = "Ожидание")
                        },
                    )
                )
            }
            val ordered = servers.withIndex().map { it.index to it.value }
            try {
                for ((index, server) in ordered) {
                    _state.update { current ->
                        current.copy(
                            speed = current.speed.copy(
                                currentIndex = index,
                                currentName = server.name,
                                phase = SpeedPhase.Ping,
                                progress = 0f,
                                pingMs = null,
                                liveDownloadMbps = 0.0,
                                liveUploadMbps = 0.0,
                                results = current.speed.results.map {
                                    if (it.serverIndex == index) it.copy(status = "Проверка…") else it
                                },
                            )
                        )
                    }
                    val json = kotlinx.serialization.json.Json.encodeToString(
                        kotlinx.serialization.json.JsonObject.serializer(),
                        server.outbound,
                    )
                    val result = speedTester.measure(json) { progress ->
                        _state.update { current ->
                            current.copy(
                                speed = current.speed.copy(
                                    running = true,
                                    phase = progress.phase,
                                    progress = progress.fraction,
                                    pingMs = progress.pingMs ?: current.speed.pingMs,
                                    liveDownloadMbps = progress.downloadMbps,
                                    liveUploadMbps = progress.uploadMbps,
                                )
                            )
                        }
                    }
                    _state.update { current ->
                        val updated = current.speed.results.map {
                            if (it.serverIndex != index) it
                            else if (result == null) {
                                it.copy(status = "Недоступен", failed = true)
                            } else {
                                it.copy(
                                    pingMs = result.pingMs,
                                    downloadMbps = result.downloadMbps,
                                    uploadMbps = result.uploadMbps,
                                    status = "Готово",
                                    failed = false,
                                )
                            }
                        }
                        current.copy(
                            speed = current.speed.copy(
                                completed = current.speed.completed + 1,
                                results = updated,
                                result = if (result != null && current.speed.result == null) result else current.speed.result,
                                error = null,
                            )
                        )
                    }
                }
                _state.update { current ->
                    current.copy(
                        speed = current.speed.copy(
                            running = false,
                            phase = SpeedPhase.Done,
                            currentIndex = -1,
                            currentName = null,
                        )
                    )
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        speed = it.speed.copy(
                            running = false,
                            phase = SpeedPhase.Done,
                            error = "Не удалось выполнить замер. Проверь соединение и повтори.",
                        )
                    )
                }
            }
        }
    }

    fun measurePings() {
        val servers = _state.value.servers
        if (servers.isEmpty()) return
        pingsJob?.cancel()
        pingsJob = viewModelScope.launch {
            val measured = servers.map { server ->
                async(Dispatchers.IO) {
                    server.name to ping(server)
                }
            }.awaitAll().toMap()
            _state.update { it.copy(pings = measured) }
        }
    }

    private suspend fun ping(server: ServerProfile): Int? = withContext(Dispatchers.IO) {
        for (port in server.pingPorts()) {
            val started = System.nanoTime()
            val result = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(server.address, port), 1500)
                }
                ((System.nanoTime() - started) / 1_000_000L).toInt()
            }.getOrNull()
            if (result != null) return@withContext result
        }
        null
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
        val result = updateManager.install(java.io.File(path))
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
            _state.value = AppUiState(
                loggedIn = false,
                preferences = settingsStore.preferences.value,
            )
        }
    }

    private fun friendly(error: ApiException): String = when (error.status) {
        401 -> "Сессия истекла. Войди заново по новому ключу."
        403 -> "Ключ уже использован или устарел. Получи новый в боте."
        404 -> "Аккаунт не найден. Напиши в бота, чтобы получить доступ."
        400 -> error.message.orEmpty()
        else -> error.message?.takeIf { it.isNotBlank() } ?: "Сервис временно недоступен. Попробуй позже."
    }
}
