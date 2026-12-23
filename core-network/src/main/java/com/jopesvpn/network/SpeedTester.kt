package com.jopesvpn.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

enum class SpeedPhase { Ping, Download, Upload, Done }

data class SpeedProgress(
    val phase: SpeedPhase = SpeedPhase.Ping,
    val fraction: Float = 0f,
    val pingMs: Int? = null,
    val jitterMs: Int? = null,
    val lossPercent: Int? = null,
    val downloadMbps: Double = 0.0,
    val uploadMbps: Double = 0.0,
)

data class SpeedResult(
    val pingMs: Int,
    val jitterMs: Int = 0,
    val lossPercent: Int = 0,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val measuredAt: Long = System.currentTimeMillis(),
)

class SpeedTester(
    private val baseUrl: String = DEFAULT_URL,
    private val fallbackUrl: String = FALLBACK_URL,
    proxyPort: Int? = null,
    private val downloadSeconds: Double = DEFAULT_DOWNLOAD_SECONDS,
    private val uploadSeconds: Double = DEFAULT_UPLOAD_SECONDS,
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .writeTimeout(9, TimeUnit.SECONDS)
        .callTimeout(14, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .apply {
            if (proxyPort != null) {
                proxy(java.net.Proxy(java.net.Proxy.Type.SOCKS, java.net.InetSocketAddress("127.0.0.1", proxyPort)))
            }
        }
        .build()

    private var endpoint = baseUrl

    suspend fun measure(onProgress: suspend (SpeedProgress) -> Unit = {}): SpeedResult =
        withContext(Dispatchers.IO) {
            var lastError: Throwable? = null
            repeat(2) {
                try {
                    return@withContext measureOn(baseUrl, onProgress)
                } catch (error: kotlinx.coroutines.CancellationException) {
                    throw error
                } catch (primary: Exception) {
                    lastError = primary
                }
            }
            if (fallbackUrl == baseUrl) throw lastError ?: IOException("Не удалось выполнить замер")
            measureOn(fallbackUrl, onProgress)
        }

    private suspend fun measureOn(url: String, onProgress: suspend (SpeedProgress) -> Unit): SpeedResult {
        endpoint = url.trimEnd('/')
        val ping = measurePing(onProgress)
        val download = measureDownload(ping, onProgress)
        val upload = measureUpload(ping, download, onProgress)
        onProgress(SpeedProgress(SpeedPhase.Done, 1f, ping.pingMs, ping.jitterMs, ping.lossPercent, download, upload))
        return SpeedResult(
            pingMs = ping.pingMs,
            jitterMs = ping.jitterMs,
            lossPercent = ping.lossPercent,
            downloadMbps = download,
            uploadMbps = upload,
        )
    }

    private data class PingStats(val pingMs: Int, val jitterMs: Int, val lossPercent: Int)

    private suspend fun measurePing(onProgress: suspend (SpeedProgress) -> Unit): PingStats {
        onProgress(SpeedProgress(SpeedPhase.Ping, 0f))
        val samples = mutableListOf<Long>()
        var failed = 0
        runCatching {
            val request = Request.Builder().url("$endpoint/__down?bytes=1").get().build()
            client.newCall(request).execute().use { it.body?.bytes() }
        }
        repeat(6) { index ->
            coroutineContext.ensureActive()
            val started = System.nanoTime()
            val ok = runCatching {
                val request = Request.Builder().url("$endpoint/__down?bytes=1").get().build()
                client.newCall(request).execute().use { it.body?.bytes() }
                true
            }.getOrDefault(false)
            if (ok) {
                samples += (System.nanoTime() - started) / 1_000_000L
            } else {
                failed += 1
            }
            onProgress(
                SpeedProgress(
                    SpeedPhase.Ping,
                    (index + 1) / 6f,
                    pingMs = samples.minOrNull()?.toInt(),
                    lossPercent = (failed * 100 / (index + 1)),
                )
            )
        }
        val ping = samples.sorted().getOrNull(samples.size / 2)?.toInt()?.coerceAtLeast(1) ?: 0
        val jitter = if (samples.size >= 2) {
            val diffs = samples.zipWithNext { a, b -> kotlin.math.abs(a - b) }
            (diffs.sum() / diffs.size).toInt().coerceAtLeast(0)
        } else 0
        val loss = (failed * 100 / 6)
        return PingStats(ping, jitter, loss)
    }

    private suspend fun measureDownload(ping: PingStats, onProgress: suspend (SpeedProgress) -> Unit): Double {
        val started = System.nanoTime()
        var total = 0L
        var windowStart = started
        var windowBytes = 0L
        var best = 0.0
        val buffer = ByteArray(64 * 1024)
        var done = false
        while (!done) {
            coroutineContext.ensureActive()
            val request = Request.Builder()
                .url("$endpoint/__down?bytes=$STREAM_BYTES")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val stream = response.body?.byteStream() ?: throw IOException("Пустой ответ")
                while (true) {
                    coroutineContext.ensureActive()
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    total += read
                    windowBytes += read
                    val now = System.nanoTime()
                    val phaseElapsed = (now - started) / 1_000_000_000.0
                    val windowElapsed = (now - windowStart) / 1_000_000_000.0
                    if (windowElapsed >= SAMPLE_SECONDS) {
                        val mbps = bitsPerSecond(windowBytes, windowElapsed)
                        if (mbps > best) best = mbps
                        windowStart = now
                        windowBytes = 0L
                        onProgress(
                            SpeedProgress(
                                phase = SpeedPhase.Download,
                                fraction = (phaseElapsed / downloadSeconds).toFloat().coerceIn(0f, 1f),
                                pingMs = ping.pingMs,
                                jitterMs = ping.jitterMs,
                                lossPercent = ping.lossPercent,
                                downloadMbps = best,
                            )
                        )
                    }
                    if (phaseElapsed >= downloadSeconds) {
                        done = true
                        break
                    }
                }
            }
            if ((System.nanoTime() - started) / 1_000_000_000.0 >= downloadSeconds) done = true
        }
        val elapsed = (System.nanoTime() - started) / 1_000_000_000.0
        val overall = naiveMbps(total, elapsed)
        return (if (best > 0) best else overall).coerceAtLeast(0.0)
    }

    private suspend fun measureUpload(ping: PingStats, download: Double, onProgress: suspend (SpeedProgress) -> Unit): Double {
        val started = System.nanoTime()
        var total = 0L
        var totalBefore = 0L
        var windowStart = started
        var windowBytes = 0L
        var best = 0.0
        val chunk = ByteArray(CHUNK_BYTES)
        val workers = 3
        val stop = java.util.concurrent.atomic.AtomicBoolean(false)
        val totalRef = java.util.concurrent.atomic.AtomicLong(0)
        val done = kotlinx.coroutines.CompletableDeferred<Unit>()
        val jobs = (1..workers).map {
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                while (!stop.get()) {
                    coroutineContext.ensureActive()
                    val request = Request.Builder()
                        .url("$endpoint/__up")
                        .post(chunk.toRequestBody(OCTET))
                        .build()
                    runCatching {
                        client.newCall(request).execute().use { response ->
                            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                            response.body?.bytes()
                        }
                    }.getOrElse { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                    }
                    totalRef.addAndGet(CHUNK_BYTES.toLong())
                }
            }
        }
        while (true) {
            coroutineContext.ensureActive()
            val now = System.nanoTime()
            val phaseElapsed = (now - started) / 1_000_000_000.0
            val windowElapsed = (now - windowStart) / 1_000_000_000.0
            total = totalRef.get()
            if (windowElapsed >= SAMPLE_SECONDS) {
                val delta = total - (windowBytes + totalBefore)
                val mbps = bitsPerSecond(delta, windowElapsed)
                if (mbps > best) best = mbps
                totalBefore = total
                windowStart = now
                windowBytes = 0L
                onProgress(
                    SpeedProgress(
                        phase = SpeedPhase.Upload,
                        fraction = (phaseElapsed / uploadSeconds).toFloat().coerceIn(0f, 1f),
                        pingMs = ping.pingMs,
                        jitterMs = ping.jitterMs,
                        lossPercent = ping.lossPercent,
                        downloadMbps = download,
                        uploadMbps = best,
                    )
                )
            }
            if (phaseElapsed >= uploadSeconds) break
            kotlinx.coroutines.delay(50L)
        }
        stop.set(true)
        jobs.forEach { it.cancel() }
        val elapsed = (System.nanoTime() - started) / 1_000_000_000.0
        if (total <= 0L || elapsed <= 0.0) return 0.0
        val overall = naiveMbps(total, elapsed)
        val measured = if (best > 0) best else overall
        onProgress(
            SpeedProgress(
                phase = SpeedPhase.Upload,
                fraction = 1f,
                pingMs = ping.pingMs,
                jitterMs = ping.jitterMs,
                lossPercent = ping.lossPercent,
                downloadMbps = download,
                uploadMbps = measured,
            )
        )
        return measured.coerceAtLeast(0.0)
    }

    private fun bitsPerSecond(bytes: Long, seconds: Double): Double {
        if (seconds <= 0.0) return 0.0
        return bytes * 8.0 / 1_000_000.0 / seconds
    }

    private fun naiveMbps(bytes: Long, seconds: Double): Double = bitsPerSecond(bytes, seconds.coerceAtLeast(MIN_ELAPSED))

    companion object {
        private const val DEFAULT_URL = "https://speed.cloudflare.com"
        private const val FALLBACK_URL = "http://speed.cloudflare.com"
        const val STREAM_BYTES = 50_000_000
        const val CHUNK_BYTES = 256 * 1024
        const val DEFAULT_DOWNLOAD_SECONDS = 2.5
        const val DEFAULT_UPLOAD_SECONDS = 2.0
        const val SAMPLE_SECONDS = 0.25
        const val MIN_ELAPSED = 0.05
        const val MAX_UPLOAD_CHUNKS = 64
        val OCTET = "application/octet-stream".toMediaType()
    }
}
