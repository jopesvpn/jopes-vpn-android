package com.jopesvpn.mobile

import android.content.Context
import androidx.work.Constraints
import com.jopesvpn.network.ApiException
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

class SubscriptionRefreshWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? com.jopesvpn.mobile.JopesApp ?: return Result.success()
        val container = app.container
        return runCatching {
            val sub = container.api.subscription()
            val url = sub.url ?: return@runCatching Result.success()
            val response = container.api.fetchSubscription(url, container.deviceIdentity.remnawaveHeaders())
            container.subscriptionParser.parseDetailed(response.body)
            container.subscriptionCache.save(sub, response.body)
            container.settingsStore.setLastSubscriptionUpdatedAt(System.currentTimeMillis())
            response.updateInterval?.let { hours ->
                if (hours in 1..24) container.settingsStore.setRefreshInterval(hours)
            }
            Result.success()
        }.getOrElse { error ->
            if (error is ApiException && error.status == 401) Result.failure() else Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "jopes_subscription_refresh"

        fun schedule(context: Context, enabled: Boolean, hours: Int) {
            val manager = WorkManager.getInstance(context)
            if (!enabled) {
                manager.cancelUniqueWork(WORK_NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<SubscriptionRefreshWorker>(
                hours.coerceIn(1, 24).toLong(),
                TimeUnit.HOURS,
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            manager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
