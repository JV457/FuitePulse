package com.fuitepulse.android.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fuitepulse.android.FuitePulseApp
import com.fuitepulse.android.data.BreachRepository
import com.fuitepulse.android.data.BreachSeverity
import com.fuitepulse.android.data.BreachSources
import com.fuitepulse.android.data.FrenchTranslator
import com.fuitepulse.android.data.PreferencesStore
import java.util.Locale
import java.util.concurrent.TimeUnit

class BreachCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        BreachSources.init(applicationContext)
        val prefs = PreferencesStore(applicationContext)
        if (!prefs.isBackgroundMonitoringEnabled()) return Result.success()

        return try {
            val repo = BreachRepository()
            val result = repo.fetchAll(prefs.getDisabledSourceIds())
            if (result.liveItems.isEmpty()) return Result.success()

            prefs.saveCachedItems(result.liveItems)

            val seen = prefs.getSeenIds()
            val watchlist = prefs.getWatchlist()

            // On first ever run, seed seen IDs without spamming old notifications
            if (seen.isEmpty()) {
                prefs.markSeenIds(result.liveItems.map { it.id })
                return Result.success()
            }

            val fresh = result.liveItems.filter { it.id !in seen }
            if (fresh.isNotEmpty()) {
                val translator = (applicationContext as? FuitePulseApp)?.translator
                    ?: FrenchTranslator(applicationContext)

                val toNotify = fresh.filter { item ->
                    val match = findWatchlistMatch(item.title + " " + item.summary, watchlist)
                    match != null || (item.isDirectBreach && item.severity.priority >= BreachSeverity.HIGH.priority)
                }.take(3)

                for (item in toNotify) {
                    val frItem = translator.translateBreach(item)
                    val match = findWatchlistMatch(
                        frItem.title + " " + frItem.summary + " " + item.title,
                        watchlist
                    )
                    NotificationHelper.notifyBreach(applicationContext, frItem, match)
                }
                translator.persistCache()
                prefs.markSeenIds(fresh.map { it.id })
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun findWatchlistMatch(text: String, watchlist: List<String>): String? {
        val lower = text.lowercase(Locale.ROOT)
        return watchlist.firstOrNull { kw ->
            kw.length >= 2 && lower.contains(kw.lowercase(Locale.ROOT))
        }
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "fuitepulse_periodic_monitor"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val req = PeriodicWorkRequestBuilder<BreachCheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
