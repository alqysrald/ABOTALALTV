package com.abotalaltv.viewer.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.abotalaltv.viewer.R
import com.abotalaltv.viewer.ViewerMainActivity

object ViewerNotificationHelper {
    const val CHANNEL_LOUNGE = "abotalal_viewer_lounge_alerts"
    const val EXTRA_CONTENT_TYPE = "extra_notif_content_type"
    const val EXTRA_CONTENT_ID = "extra_notif_content_id"
    const val EXTRA_OPEN_NOTIFS = "extra_notif_open_list"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_LOUNGE,
                "إشعارات استراحة ابوطلال",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيهات المسلسلات والأفلام والحلقات الجديدة والرسائل المباشرة"
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun showLoungeNotification(
        context: Context,
        id: Int,
        title: String,
        body: String,
        targetContentType: String = "",
        targetContentId: Long = 0L
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }
        ensureChannels(context)
        val openIntent = Intent(context, ViewerMainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CONTENT_TYPE, targetContentType)
            putExtra(EXTRA_CONTENT_ID, targetContentId)
            putExtra(EXTRA_OPEN_NOTIFS, targetContentId <= 0L)
        }
        val pending = PendingIntent.getActivity(
            context,
            id,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_LOUNGE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notif) }
    }
}
