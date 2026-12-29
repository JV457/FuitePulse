package com.fuitepulse.android.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.fuitepulse.android.MainActivity
import com.fuitepulse.android.R
import com.fuitepulse.android.data.BreachItem
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object NotificationHelper {

    const val CHANNEL_ALERTS = "fuitepulse_alerts"
    const val CHANNEL_WATCHLIST = "fuitepulse_watchlist"

    private val imgClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Alertes fuites de données",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notifications en temps réel lors de nouvelles fuites de données."
        }

        val watchlistChannel = NotificationChannel(
            CHANNEL_WATCHLIST,
            "Alertes mots-clés surveillés",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertes prioritaires lorsqu'un mot-clé de votre liste apparaît dans une fuite."
        }

        nm.createNotificationChannel(alertsChannel)
        nm.createNotificationChannel(watchlistChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyBreach(
        context: Context,
        item: BreachItem,
        matchedKeyword: String? = null
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val channelId = if (matchedKeyword != null) CHANNEL_WATCHLIST else CHANNEL_ALERTS
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            item.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prefix = if (matchedKeyword != null) {
            "Surveillance [$matchedKeyword] • ${item.sourceShortName}"
        } else {
            "${item.severity.label} • ${item.sourceShortName}"
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_breach)
            .setContentTitle(item.title)
            .setContentText(item.summary)
            .setSubText(prefix)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)

        val bitmap = item.imageUrl?.let { downloadSmallBitmap(it) }
        if (bitmap != null) {
            builder.setLargeIcon(bitmap)
            builder.setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(bitmap)
                    .setSummaryText(item.summary)
            )
        } else {
            builder.setStyle(
                NotificationCompat.BigTextStyle().bigText(item.summary)
            )
        }

        try {
            NotificationManagerCompat.from(context).notify(item.id.hashCode(), builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun sendTestNotification(context: Context) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            9991,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_stat_breach)
            .setContentTitle("FuitePulse actif en temps réel")
            .setContentText("Vos 21 sources fiables sont surveillées. Vous serez alerté dès qu'une nouvelle fuite est détectée.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(9991, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun downloadSmallBitmap(url: String): Bitmap? {
        if (!url.startsWith("https://") || url.endsWith(".svg", ignoreCase = true)) return null
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "FuitePulse/1.0")
                .build()
            imgClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.size > 1_500_000) return null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (_: Exception) {
            null
        }
    }
}
