package com.jopesvpn.mobile.di

import android.content.Context
import com.jopesvpn.mobile.BuildConfig
import com.jopesvpn.network.AppSettingsStore
import com.jopesvpn.network.DeviceIdentity
import com.jopesvpn.network.JopesApi
import com.jopesvpn.network.SessionStore
import com.jopesvpn.network.SpeedTester
import com.jopesvpn.network.UpdateManager
import com.jopesvpn.subscription.SubscriptionParser
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val sessionStore: SessionStore = SessionStore(appContext)
    val settingsStore: AppSettingsStore = AppSettingsStore(appContext)
    val deviceIdentity: DeviceIdentity = DeviceIdentity(appContext)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    val api: JopesApi = JopesApi(
        baseUrl = BuildConfig.API_BASE_URL,
        client = httpClient,
        sessionStore = sessionStore,
    )

    val subscriptionParser: SubscriptionParser = SubscriptionParser()

    val speedTester: SpeedTester = SpeedTester()

    val updateManager: UpdateManager = UpdateManager(appContext, BuildConfig.API_BASE_URL)
}
