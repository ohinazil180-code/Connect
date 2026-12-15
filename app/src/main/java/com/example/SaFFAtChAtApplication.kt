package com.example

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import coil.Coil
import coil.ImageLoader
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.AiRepository
import com.example.data.remote.AuthRepository
import com.example.data.remote.CallRepository
import com.example.data.remote.ChatRepository
import com.example.data.remote.MediaTransferRepository
import com.example.data.remote.RealtimePresenceRepository
import com.example.data.remote.UserRepository
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val roomDb: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(appContext) }
    val realtimePresenceRepository: RealtimePresenceRepository by lazy { RealtimePresenceRepository() }
    val mediaTransferRepository: MediaTransferRepository by lazy {
        MediaTransferRepository(appContext, firestore)
    }
    val authRepository: AuthRepository by lazy {
        AuthRepository(appContext, firestore, roomDb, preferencesRepository, realtimePresenceRepository)
    }
    val userRepository: UserRepository by lazy {
        UserRepository(firestore, roomDb.userCacheDao())
    }
    val chatRepository: ChatRepository by lazy {
        ChatRepository(
            firestore,
            roomDb.chatCacheDao(),
            roomDb.messageCacheDao(),
            roomDb.draftDao()
        )
    }
    val callRepository: CallRepository by lazy {
        CallRepository(
            appContext,
            firestore,
            roomDb.callHistoryCacheDao(),
            chatRepository
        )
    }
    val aiRepository: AiRepository by lazy {
        AiRepository(
            appContext,
            roomDb.aiMessageDao()
        )
    }
}

class SaFFAtChAtApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .components {
                    add(container.mediaTransferRepository.SaffatMediaFetcherFactory())
                }
                .crossfade(true)
                .build()
        )
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val callChannel = NotificationChannel("calls", "Calls", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Incoming audio and video calls"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                enableVibration(true)
                vibrationPattern = longArrayOf(0L, 600L, 600L)
                setBypassDnd(true)
                if (ringtoneUri != null) {
                    setSound(
                        ringtoneUri,
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                }
            }
            val messagesChannel = NotificationChannel("messages", "Messages", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Direct chat message alerts"
                enableVibration(true)
            }
            val groupsChannel = NotificationChannel("groups", "Groups", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Group chat alerts"
            }
            val otherChannel = NotificationChannel("other", "Other", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannels(listOf(messagesChannel, groupsChannel, callChannel, otherChannel))
        }
    }
}
