package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.UserPreferences
import java.util.Calendar

object CallAndNotificationHelper {
    const val EXTRA_OPEN_CHAT_ID = "extra_open_chat_id"
    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALL_CHAT_ID = "extra_call_chat_id"
    const val EXTRA_CALL_ACTION = "extra_call_action"
    const val EXTRA_CALLER_NAME = "extra_caller_name"
    const val EXTRA_CALL_TYPE = "extra_call_type"

    const val ACTION_ACCEPT = "accept"
    const val ACTION_DECLINE = "decline"

    private const val INCOMING_CALL_NOTIF_ID = 9001

    @Volatile
    private var activeRingtone: Ringtone? = null

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun isInQuietHours(prefs: UserPreferences): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = prefs.quietStartMinutes
        val end = prefs.quietEndMinutes
        return if (start <= end) {
            nowMinutes in start until end
        } else {
            nowMinutes >= start || nowMinutes < end
        }
    }

    fun showIncomingMessageNotification(
        context: Context,
        chatId: String,
        senderOrChatTitle: String,
        messageText: String,
        isGroup: Boolean,
        prefs: UserPreferences
    ) {
        if (!hasNotificationPermission(context)) return
        if (isGroup && !prefs.notifGroups) return
        if (!isGroup && !prefs.notifMessages) return
        if (isInQuietHours(prefs)) return

        val channelId = if (isGroup) "groups" else "messages"
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_CHAT_ID, chatId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            chatId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = if (prefs.notifLockPreview) messageText else "New message"
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_saffatchat_logo)
            .setContentTitle(senderOrChatTitle.ifBlank { context.getString(R.string.app_name) })
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(pendingIntent)

        if (!prefs.notifSound) {
            builder.setSilent(true)
        }
        if (prefs.notifVibrate) {
            builder.setVibrate(longArrayOf(0L, 180L, 100L, 180L))
        }

        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(chatId.hashCode(), builder.build())
        } catch (e: Exception) {
            Log.w("NotifHelper", "Failed to post message notification: ${e.message}")
        }
    }

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        chatId: String,
        callerName: String,
        callType: String,
        prefs: UserPreferences? = null
    ) {
        if (prefs != null && !prefs.notifCalls) return
        if (!hasNotificationPermission(context)) return

        val fullScreenIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_CHAT_ID, chatId)
            putExtra(EXTRA_CALLER_NAME, callerName)
            putExtra(EXTRA_CALL_TYPE, callType)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            (callId + "_fs").hashCode(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val acceptIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_CHAT_ID, chatId)
            putExtra(EXTRA_CALL_ACTION, ACTION_ACCEPT)
            putExtra(EXTRA_CALLER_NAME, callerName)
            putExtra(EXTRA_CALL_TYPE, callType)
        }
        val acceptPendingIntent = PendingIntent.getActivity(
            context,
            (callId + "_accept").hashCode(),
            acceptIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallActionReceiver::class.java).apply {
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_CHAT_ID, chatId)
            putExtra(EXTRA_CALL_ACTION, ACTION_DECLINE)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            context,
            (callId + "_decline").hashCode(),
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val typeLabel = if (callType == "video") "Incoming video call" else "Incoming audio call"
        val notification = NotificationCompat.Builder(context, "calls")
            .setSmallIcon(R.drawable.ic_saffatchat_logo)
            .setContentTitle(callerName.ifBlank { "Friend" })
            .setContentText(typeLabel)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Decline", declinePendingIntent)
            .addAction(android.R.drawable.ic_menu_call, "Answer", acceptPendingIntent)
            .build().apply {
                flags = flags or Notification.FLAG_INSISTENT
            }

        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(INCOMING_CALL_NOTIF_ID, notification)
        } catch (e: Exception) {
            Log.w("NotifHelper", "Failed to show incoming call notification: ${e.message}")
        }
    }

    fun cancelIncomingCallNotification(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(INCOMING_CALL_NOTIF_ID)
        } catch (_: Exception) {
        }
    }

    fun startIncomingRingtone(context: Context, playSound: Boolean = true, vibrate: Boolean = true) {
        stopIncomingRingtone(context)
        if (playSound) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone?.isLooping = true
                }
                ringtone?.audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                ringtone?.play()
                activeRingtone = ringtone
            } catch (e: Exception) {
                Log.w("Ringtone", "Unable to start ringtone: ${e.message}")
            }
        }
        if (vibrate) {
            try {
                val pattern = longArrayOf(0L, 600L, 600L)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vib?.vibrate(VibrationEffect.createWaveform(pattern, 0))
                    } else {
                        @Suppress("DEPRECATION")
                        vib?.vibrate(pattern, 0)
                    }
                }
            } catch (e: Exception) {
                Log.w("Ringtone", "Unable to vibrate: ${e.message}")
            }
        }
    }

    fun stopIncomingRingtone(context: Context) {
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
        }
        activeRingtone = null
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.cancel()
            } else {
                @Suppress("DEPRECATION")
                val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                vib?.cancel()
            }
        } catch (_: Exception) {
        }
    }
}
