package com.example.service

import android.util.Log
import com.example.SaFFAtChAtApplication
import com.example.data.local.UserPreferences
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class SaFFAtFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val container = (applicationContext as? SaFFAtChAtApplication)?.container ?: return
        CoroutineScope(Dispatchers.IO).launch {
            container.realtimePresenceRepository.saveFcmToken(uid, token)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val data = message.data
        val type = data["type"] ?: if (data.containsKey("callId")) "call" else "message"
        val container = (applicationContext as? SaFFAtChAtApplication)?.container
        CoroutineScope(Dispatchers.Main).launch {
            val prefs = try {
                container?.preferencesRepository?.preferences?.firstOrNull() ?: UserPreferences()
            } catch (_: Exception) {
                UserPreferences()
            }
            when (type) {
                "call" -> {
                    val callId = data["callId"].orEmpty()
                    val chatId = data["chatId"].orEmpty()
                    val callerName = data["callerName"] ?: message.notification?.title ?: "Incoming call"
                    val callType = data["callType"] ?: "audio"
                    if (callId.isNotBlank()) {
                        CallAndNotificationHelper.showIncomingCallNotification(
                            context = applicationContext,
                            callId = callId,
                            chatId = chatId,
                            callerName = callerName,
                            callType = callType,
                            prefs = prefs
                        )
                        CallAndNotificationHelper.startIncomingRingtone(
                            context = applicationContext,
                            playSound = prefs.notifSound,
                            vibrate = prefs.notifVibrate
                        )
                    }
                }
                else -> {
                    val chatId = data["chatId"].orEmpty()
                    val title = data["title"] ?: message.notification?.title ?: "New message"
                    val body = data["body"] ?: message.notification?.body ?: "You have a new message"
                    val isGroup = data["isGroup"] == "true"
                    if (chatId.isNotBlank()) {
                        CallAndNotificationHelper.showIncomingMessageNotification(
                            context = applicationContext,
                            chatId = chatId,
                            senderOrChatTitle = title,
                            messageText = body,
                            isGroup = isGroup,
                            prefs = prefs
                        )
                    }
                }
            }
            Log.d("FCM", "Handled push message type=$type")
        }
    }
}
