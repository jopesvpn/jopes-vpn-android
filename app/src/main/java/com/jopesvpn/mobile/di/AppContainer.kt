package com.jopesvpn.mobile.di

import android.content.Context
import com.jopesvpn.mobile.BuildConfig
import com.jopesvpn.network.AppSettingsStore
import com.jopesvpn.network.ConnectionStore
import com.jopesvpn.network.DeviceIdentity
import com.jopesvpn.network.JopesApi
import com.jopesvpn.network.SessionStore
import com.jopesvpn.network.ServerSpeedTester
import com.jopesvpn.network.SubscriptionCache
import com.jopesvpn.network.UpdateManager
import com.jopesvpn.subscription.SubscriptionParser
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val sessionStore: SessionStore by lazy { SessionStore(appContext) }
    val settingsStore: AppSettingsStore by lazy { AppSettingsStore(appContext) }
    val deviceIdentity: DeviceIdentity by lazy { DeviceIdentity(appContext) }
    val connectionStore: ConnectionStore by lazy { ConnectionStore(appContext) }
    val subscriptionCache: SubscriptionCache by lazy { SubscriptionCache(appContext) }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    val api: JopesApi = JopesApi(
        baseUrl = BuildConfig.API_BASE_URL,
        client = httpClient,
        sessionStore = sessionStore,
    )

    val subscriptionParser: SubscriptionParser = SubscriptionParser()

    private val speedPort = java.util.concurrent.atomic.AtomicInteger(10820)

    val speedTester: ServerSpeedTester = ServerSpeedTester(
        assetPath = appContext.applicationInfo.nativeLibraryDir,
        portProvider = { speedPort.getAndIncrement().let { port -> if (port > 10880) speedPort.set(10820); port } },
    )

    val updateManager: UpdateManager = UpdateManager(appContext, BuildConfig.API_BASE_URL)
}
