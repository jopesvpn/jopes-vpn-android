package com.jopesvpn.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

class ApiException(
    val status: Int,
    message: String,
) : IOException(message)

data class SubscriptionResponse(
    val body: String,
    val userInfo: String? = null,
    val updateInterval: Int? = null,
    val title: String? = null,
)

class JopesApi(
    baseUrl: String,
    private val client: OkHttpClient,
    private val sessionStore: SessionStore,
) {
    private val root = baseUrl.trimEnd('/')
    private val json = MobileWire.json

    suspend fun login(key: String): MobileWire.LoginResponse = withContext(Dispatchers.IO) {
        val payload = json.encodeToString(
            MobileWire.LoginBody.serializer(),
            MobileWire.LoginBody(key.trim()),
        )
        val request = Request.Builder()
            .url("$root/api/mobile/login")
            .post(payload.toRequestBody(JSON_MEDIA))
            .build()
        client.newCall(request).execute().use { response ->
            ensureSuccess(response)
            json.decodeFromString(MobileWire.LoginResponse.serializer(), response.body!!.string())
                .also {
                    sessionStore.save(it.token, it.telegramId, it.name, it.username)
                }
        }
    }

    suspend fun subscription(): MobileWire.SubscriptionDto = withContext(Dispatchers.IO) {
        val request = authorized("$root/api/mobile/subscription").get().build()
        client.newCall(request).execute().use { response ->
            ensureSuccess(response)
            json.decodeFromString(MobileWire.SubscriptionDto.serializer(), response.body!!.string())
        }
    }

    suspend fun plans(): MobileWire.PlansDto = withContext(Dispatchers.IO) {
        val request = authorized("$root/api/mobile/plans").get().build()
        client.newCall(request).execute().use { response ->
            ensureSuccess(response)
            json.decodeFromString(MobileWire.PlansDto.serializer(), response.body!!.string())
        }
    }

    suspend fun version(): MobileWire.VersionDto = withContext(Dispatchers.IO) {
        val request = authorized("$root/api/mobile/version").get().build()
        client.newCall(request).execute().use { response ->
            ensureSuccess(response)
            json.decodeFromString(MobileWire.VersionDto.serializer(), response.body!!.string())
        }
    }

    suspend fun fetchText(
        url: String,
        deviceHeaders: Map<String, String> = emptyMap(),
    ): String = fetchSubscription(url, deviceHeaders).body

    suspend fun fetchSubscription(
        url: String,
        deviceHeaders: Map<String, String> = emptyMap(),
    ): SubscriptionResponse = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url)
        deviceHeaders.forEach { (name, value) -> builder.header(name, value) }
        val request = builder.get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ApiException(response.code, "Не удалось загрузить подписку (${response.code}).")
            }
            SubscriptionResponse(
                body = response.body?.string().orEmpty(),
                userInfo = response.header("subscription-userinfo"),
                updateInterval = response.header("profile-update-interval")?.toIntOrNull(),
                title = response.header("profile-title"),
            )
        }
    }

    suspend fun avatar(): ByteArray? = withContext(Dispatchers.IO) {
        val token = sessionStore.token ?: return@withContext null
        val request = Request.Builder()
            .url("$root/api/mobile/avatar")
            .header("X-Mobile-Token", token)
            .get()
            .build()
        runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null
                else response.body?.bytes()?.takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        val token = sessionStore.token ?: return@withContext
        val request = Request.Builder()
            .url("$root/api/mobile/logout")
            .header("X-Mobile-Token", token)
            .post("{}".toRequestBody(JSON_MEDIA))
            .build()
        runCatching { client.newCall(request).execute().close() }
        sessionStore.clear()
    }

    private fun authorized(url: String): Request.Builder {
        val token = sessionStore.token ?: throw ApiException(401, "Требуется вход в приложение.")
        return Request.Builder().url(url).header("X-Mobile-Token", token)
    }

    private fun ensureSuccess(response: Response) {
        if (response.isSuccessful) return
        val raw = response.body?.string().orEmpty()
        val parsed = runCatching {
            json.decodeFromString(MobileWire.ErrorDto.serializer(), raw)
        }.getOrNull()
        throw ApiException(
            response.code,
            parsed?.detail ?: parsed?.error ?: "Сервис временно недоступен.",
        )
    }

    private companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
