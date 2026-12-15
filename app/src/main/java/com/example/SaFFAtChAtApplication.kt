package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.AiRepository
import com.example.data.remote.AuthRepository
import com.example.data.remote.CallRepository
import com.example.data.remote.ChatRepository
import com.example.data.remote.UserRepository
import com.google.firebase.firestore.FirebaseFirestore

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }
    val roomDb: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(appContext) }
    val authRepository: AuthRepository by lazy {
        AuthRepository(appContext, firestore, roomDb, preferencesRepository)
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
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel("messages", "Messages", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel("groups", "Groups", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel("calls", "Calls", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel("other", "Other", NotificationManager.IMPORTANCE_LOW)
            )
            nm.createNotificationChannels(channels)
        }
    }
}
