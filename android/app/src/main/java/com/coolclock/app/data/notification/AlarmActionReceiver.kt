package com.coolclock.app.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.coolclock.app.data.network.ApiClient
import com.coolclock.app.data.prefs.AppPreferences
import com.coolclock.app.ui.screens.computeNextAlarm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = AppPreferences(context)
                val host = prefs.getDeviceHostSync()
                val enabled = prefs.alarmNotificationsEnabled.first()
                val api = ApiClient.create(host)
                when (action) {
                    AlarmNotificationManager.ACTION_STOP_ALARM -> {
                        api.stopAlarm()
                        AlarmNotificationManager.cancelRingingNotification(context)
                        try {
                            val alarms = api.getAlarms()
                            AlarmNotificationManager.updateNextAlarmNotification(
                                context = context,
                                nextAlarm = computeNextAlarm(alarms),
                                enabled = enabled
                            )
                        } catch (_: Exception) {
                            // Ignore if alarm list refresh fails right after stop
                        }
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
                            AlarmNotificationManager.scheduleSnoozeCheck(context, st.snoozeRemainingSec)
                        } else {
                            AlarmNotificationManager.cancelRingingNotification(context)
                        }
                    }
                    AlarmNotificationManager.ACTION_SKIP_NEXT_ALARM -> {
                        val alarmId = intent.getLongExtra(AlarmNotificationManager.EXTRA_ALARM_ID, -1L)
                        val skipDate = intent.getStringExtra(AlarmNotificationManager.EXTRA_SKIP_DATE).orEmpty()
                        if (alarmId > 0L) {
                            val alarms = api.getAlarms()
                            val target = alarms.firstOrNull { it.id == alarmId }
                            if (target != null) {
                                val updatedAlarm = if (target.daysMask == 0) {
                                    target.copy(enabled = false)
                                } else {
                                    target.copy(skipDate = skipDate)
                                }
                                api.updateAlarm(target.id, updatedAlarm)
                                val refreshed = api.getAlarms()
                                AlarmNotificationManager.updateNextAlarmNotification(
                                    context = context,
                                    nextAlarm = computeNextAlarm(refreshed),
                                    enabled = enabled
                                )
                            }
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
