package com.coolclock.app.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.coolclock.app.data.network.ApiClient
import com.coolclock.app.data.prefs.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val host = AppPreferences(context).getDeviceHostSync()
                val api = ApiClient.create(host)
                when (action) {
                    AlarmNotificationManager.ACTION_STOP_ALARM -> {
                        api.stopAlarm()
                        AlarmNotificationManager.cancelRingingNotification(context)
                    }
                    AlarmNotificationManager.ACTION_SNOOZE_ALARM -> {
                        api.snoozeAlarm()
                        val st = api.getStatus()
                        if (st.alarmState == "snoozed") {
                            AlarmNotificationManager.showRingingNotification(
                                context = context,
                                label = st.activeAlarmLabel,
                                snoozed = true,
                                snoozeRemainingSec = st.snoozeRemainingSec
                            )
                        } else {
                            AlarmNotificationManager.cancelRingingNotification(context)
                        }
                    }
                }
            } catch (_: Exception) {
                // Keep quiet on transient error
            } finally {
                pending.finish()
            }
        }
    }
}
