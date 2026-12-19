package com.example.data.notifications

import android.annotation.SuppressLint
import android.provider.Settings
import android.util.Log
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class ElfayoumiFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (token.isBlank()) return
        serviceScope.launch {
            syncFcmToken(
                db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id)),
                uid = uid,
                token = token,
                deviceId = resolveDeviceId()
            )
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val type = data["type"].orEmpty()
        val rideId = data["rideId"].orEmpty()
        val rideOwnerUid = data["rideOwnerUid"].orEmpty()
        val senderId = data["senderId"].orEmpty()
        val currentUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()

        val title = remoteMessage.notification?.title?.takeIf { it.isNotBlank() }
            ?: data["title"]?.takeIf { it.isNotBlank() }
            ?: "الفيومي ترانسبورت"
        val body = remoteMessage.notification?.body?.takeIf { it.isNotBlank() }
            ?: data["body"]?.takeIf { it.isNotBlank() }
            ?: return

        if (type == "ride_chat_message") {
            if (senderId.isNotBlank() && senderId == currentUid) return
            if (ActiveChatTracker.isViewingChat(rideId)) return
            val notificationId = 7000 + ((rideId.hashCode() and 0x7FFF) % 5000)
            ShuttleNotificationHelper.showChatNotification(
                context = applicationContext,
                notificationId = notificationId,
                title = title,
                body = body,
                rideId = rideId,
                rideOwnerUid = rideOwnerUid
            )
        } else {
            val notificationId = 6000 + ((title.hashCode() and 0x7FFF) % 1000)
            ShuttleNotificationHelper.showRideNotification(
                context = applicationContext,
                notificationId = notificationId,
                title = title,
                body = body
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    @SuppressLint("HardwareIds")
    private fun resolveDeviceId(): String {
        val raw = runCatching {
            Settings.Secure.getString(applicationContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()
        return raw.ifBlank { "android_device" }.take(120)
    }

    companion object {
        private const val TAG = "ElfayoumiFcmService"

        fun tokenDocId(token: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(token.toByteArray(Charsets.UTF_8))
            return digest.take(16).joinToString("") { "%02x".format(it) }
        }

        suspend fun syncFcmToken(
            db: FirebaseFirestore,
            uid: String,
            token: String,
            deviceId: String? = null
        ) {
            if (uid.isBlank() || token.length < 20) return
            runCatching {
                val docId = tokenDocId(token)
                val payload = hashMapOf<String, Any>(
                    "token" to token,
                    "platform" to "android",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!deviceId.isNullOrBlank()) {
                    payload["deviceId"] = deviceId.take(128)
                }
                db.collection("users").document(uid)
                    .collection("fcmTokens").document(docId)
                    .set(payload, SetOptions.merge())
                    .await()
            }.onFailure { err ->
                Log.w(TAG, "Failed to sync FCM token for $uid", err)
            }
        }
    }
}
