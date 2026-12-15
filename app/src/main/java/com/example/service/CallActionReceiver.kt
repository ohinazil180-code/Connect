package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.SaFFAtChAtApplication
import com.example.data.model.CallStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.getStringExtra(CallAndNotificationHelper.EXTRA_CALL_ACTION) ?: return
        val callId = intent.getStringExtra(CallAndNotificationHelper.EXTRA_CALL_ID) ?: ""
        CallAndNotificationHelper.stopIncomingRingtone(context)
        CallAndNotificationHelper.cancelIncomingCallNotification(context)

        if (action == CallAndNotificationHelper.ACTION_DECLINE && callId.isNotBlank()) {
            val pendingResult = goAsync()
            val container = (context.applicationContext as? SaFFAtChAtApplication)?.container
            if (container != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        container.callRepository.updateCallStatus(callId, CallStatus.DECLINED, 0L)
                    } catch (_: Exception) {
                    } finally {
                        pendingResult.finish()
                    }
                }
            } else {
                pendingResult.finish()
            }
        }
    }
}
