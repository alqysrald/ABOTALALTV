package com.example.notifications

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
import com.example.MainActivity
import com.example.R

object AppNotificationHelper {
    const val CHANNEL_CONTENT_ALERTS = "abotalal_content_alerts"
    const val CHANNEL_CHAT_ALERTS = "abotalal_chat_alerts"

    const val EXTRA_NOTIF_CONTENT_TYPE = "notif_target_type"
    const val EXTRA_NOTIF_CONTENT_ID = "notif_target_id"
    const val EXTRA_NOTIF_OPEN_CHAT = "notif_open_chat"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val contentChannel = NotificationChannel(
                CHANNEL_CONTENT_ALERTS,
                "إشعارات المحتوى الجديد",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيهات إضافة المسلسلات والأفلام والحلقات والتحديثات"
            }
            val chatChannel = NotificationChannel(
                CHANNEL_CHAT_ALERTS,
                "رسائل ودردشة المشاهدين",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "تنبيهات رسائل المشاهدين المباشرة عبر الشبكة"
            }
            nm.createNotificationChannel(contentChannel)
            nm.createNotificationChannel(chatChannel)
        }
    }

    fun postContentNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        targetContentType: String = "",
        targetContentId: Long = 0L
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIF_CONTENT_TYPE, targetContentType)
            putExtra(EXTRA_NOTIF_CONTENT_ID, targetContentId)
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_CONTENT_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notif) }
    }

    fun postViewerChatNotification(
        context: Context,
        senderName: String,
        messageBody: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notifId = (System.currentTimeMillis() % 100_000L).toInt() + 8100
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIF_OPEN_CHAT, true)
        }
        val pending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, CHANNEL_CHAT_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("رسالة جديدة من $senderName")
            .setContentText(messageBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(messageBody))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notifId, notif) }
    }

    fun postSubscriptionRequestNotification(
        context: Context,
        applicantName: String,
        phoneNumber: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notifId = (System.currentTimeMillis() % 100_000L).toInt() + 9200
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = "طلب اشتراك جديد من $applicantName ($phoneNumber) بانتظار موافقة الإدارة وتحديد الصلاحيات"
        val notif = NotificationCompat.Builder(context, CHANNEL_CONTENT_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("طلب اشتراك جديد في الاستراحة")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notifId, notif) }
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
