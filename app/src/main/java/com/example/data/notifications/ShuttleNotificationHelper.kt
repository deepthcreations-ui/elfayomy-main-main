package com.example.data.notifications

import android.Manifest
import android.app.Notification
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

data class ChatDeepLinkTarget(
    val openChat: Boolean,
    val rideId: String = "",
    val rideOwnerUid: String = ""
)

object ShuttleNotificationHelper {
    private const val CHANNEL_ID = "shuttle_ride_updates"
    private const val CHANNEL_NAME = "تحديثات رحلات الفيومي"
    const val CHAT_CHANNEL_ID = "shuttle_chat_messages"
    private const val CHAT_CHANNEL_NAME = "رسائل المحادثة المباشرة"

    const val EXTRA_OPEN_CHAT = "extra_open_chat"
    const val EXTRA_RIDE_ID = "extra_ride_id"
    const val EXTRA_RIDE_OWNER_UID = "extra_ride_owner_uid"

    fun parseChatDeepLink(intent: Intent?): ChatDeepLinkTarget? {
        if (intent == null) return null
        val fromAppExtra = intent.getBooleanExtra(EXTRA_OPEN_CHAT, false)
        val fromFcmExtra = intent.getStringExtra("openChat") == "true" ||
            intent.getStringExtra("type") == "ride_chat_message"
        if (!fromAppExtra && !fromFcmExtra) return null
        val rideId = intent.getStringExtra(EXTRA_RIDE_ID)
            ?: intent.getStringExtra("rideId")
            ?: ""
        val rideOwnerUid = intent.getStringExtra(EXTRA_RIDE_OWNER_UID)
            ?: intent.getStringExtra("rideOwnerUid")
            ?: ""
        return ChatDeepLinkTarget(
            openChat = true,
            rideId = rideId,
            rideOwnerUid = rideOwnerUid
        )
    }

    fun consumeChatDeepLink(intent: Intent?) {
        intent?.removeExtra(EXTRA_OPEN_CHAT)
        intent?.removeExtra("openChat")
        intent?.removeExtra("type")
        intent?.removeExtra(EXTRA_RIDE_ID)
        intent?.removeExtra("rideId")
        intent?.removeExtra(EXTRA_RIDE_OWNER_UID)
        intent?.removeExtra("rideOwnerUid")
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "إشعارات اقتراب السائق ووصول الشاتل"
                    enableVibration(true)
                    enableLights(true)
                }
                manager.createNotificationChannel(channel)
            }
            if (manager.getNotificationChannel(CHAT_CHANNEL_ID) == null) {
                val chatChannel = NotificationChannel(
                    CHAT_CHANNEL_ID,
                    CHAT_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "إشعارات فورية لرسائل الراكب والكابتن أثناء الرحلة"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 120L, 70L, 120L)
                    enableLights(true)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                manager.createNotificationChannel(chatChannel)
            }
        }
    }

    fun showRideNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        postNotification(
            context = context,
            channelId = CHANNEL_ID,
            notificationId = notificationId,
            title = title,
            body = body,
            category = NotificationCompat.CATEGORY_STATUS
        )
    }

    fun showChatNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        rideId: String = "",
        rideOwnerUid: String = ""
    ) {
        val extrasIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT, true)
            if (rideId.isNotBlank()) putExtra(EXTRA_RIDE_ID, rideId)
            if (rideOwnerUid.isNotBlank()) putExtra(EXTRA_RIDE_OWNER_UID, rideOwnerUid)
        }
        postNotification(
            context = context,
            channelId = CHAT_CHANNEL_ID,
            notificationId = notificationId,
            title = title,
            body = body,
            category = NotificationCompat.CATEGORY_MESSAGE,
            launchIntent = extrasIntent
        )
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        category: String,
        launchIntent: Intent? = null
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)
        val intent = launchIntent ?: Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_shuttle)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(category)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
