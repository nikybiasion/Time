package com.coolclock.app.data.notification

import android.Manifest
import android.app.AlarmManager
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
import com.coolclock.app.MainActivity
import com.coolclock.app.R
import com.coolclock.app.ui.screens.NextAlarmInfo
import com.coolclock.app.ui.screens.formatNextAlarmStatic
import java.time.ZoneId

object AlarmNotificationManager {
    const val CHANNEL_NEXT_ALARM = "coolclock_next_alarm"
    const val CHANNEL_RINGING = "coolclock_ringing_alarm"

    const val NOTIF_ID_NEXT = 1001
    const val NOTIF_ID_RINGING = 1002

    const val ACTION_STOP_ALARM = "com.coolclock.app.ACTION_STOP_ALARM"
    const val ACTION_SNOOZE_ALARM = "com.coolclock.app.ACTION_SNOOZE_ALARM"
    const val ACTION_SKIP_NEXT_ALARM = "com.coolclock.app.ACTION_SKIP_NEXT_ALARM"

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_SKIP_DATE = "extra_skip_date"

    private const val REQ_CODE_TRIGGER = 2001
    private const val REQ_CODE_OPEN_APP = 2002
    private const val REQ_CODE_STOP = 2003
    private const val REQ_CODE_SNOOZE = 2004
    private const val REQ_CODE_SNOOZE_TRIGGER = 2005
    private const val REQ_CODE_SKIP_NEXT = 2006

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val nextChannel = NotificationChannel(
                CHANNEL_NEXT_ALARM,
                "Prossima sveglia",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Icona silenziosa nella barra di stato con la prossima sveglia attiva"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }

            val ringingChannel = NotificationChannel(
                CHANNEL_RINGING,
                "Sveglia attiva",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifica con pulsanti Snooze e Stop quando la sveglia suona"
            }

            nm.createNotificationChannel(nextChannel)
            nm.createNotificationChannel(ringingChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun updateNextAlarmNotification(
        context: Context,
        nextAlarm: NextAlarmInfo?,
        enabled: Boolean
    ) {
        ensureChannels(context)
        val nm = NotificationManagerCompat.from(context)

        if (!enabled || nextAlarm == null || !hasNotificationPermission(context)) {
            nm.cancel(NOTIF_ID_NEXT)
            cancelScheduledTrigger(context)
            return
        }

        val staticSummary = formatNextAlarmStatic(nextAlarm)
        val text = if (nextAlarm.alarm.label.isNotBlank()) {
            "${nextAlarm.alarm.label} · $staticSummary"
        } else {
            staticSummary
        }

        val openPending = buildOpenAppPendingIntent(context)
        val skipDate = nextAlarm.triggerAt.toLocalDate().toString()
        val skipPending = PendingIntent.getBroadcast(
            context,
            REQ_CODE_SKIP_NEXT,
            Intent(context, AlarmActionReceiver::class.java)
                .setAction(ACTION_SKIP_NEXT_ALARM)
                .putExtra(EXTRA_ALARM_ID, nextAlarm.alarm.id)
                .putExtra(EXTRA_SKIP_DATE, skipDate),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_NEXT_ALARM)
            .setSmallIcon(R.drawable.ic_stat_coolclock)
            .setContentTitle("CoolClock · Prossima sveglia")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .addAction(0, "Salta questa", skipPending)
            .build()

        try {
            nm.notify(NOTIF_ID_NEXT, notif)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }

        scheduleAlarmTrigger(context, nextAlarm)
    }

    private fun buildOpenAppPendingIntent(context: Context): PendingIntent {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQ_CODE_OPEN_APP,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleExactOrIdle(
        context: Context,
        triggerAtMillis: Long,
        requestCode: Int
    ) {
        if (triggerAtMillis <= System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            Intent(context, AlarmTriggerReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canUseExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canUseExact) {
            val info = AlarmManager.AlarmClockInfo(triggerAtMillis, buildOpenAppPendingIntent(context))
            alarmManager.setAlarmClock(info, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    private fun scheduleAlarmTrigger(context: Context, nextAlarm: NextAlarmInfo) {
        val triggerMillis = nextAlarm.triggerAt
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli() + 2500L
        scheduleExactOrIdle(context, triggerMillis, REQ_CODE_TRIGGER)
    }

    fun scheduleSnoozeCheck(context: Context, delaySeconds: Long) {
        val safeDelayMs = (delaySeconds.coerceAtLeast(10L) * 1000L) + 2000L
        scheduleExactOrIdle(context, System.currentTimeMillis() + safeDelayMs, REQ_CODE_SNOOZE_TRIGGER)
    }

    private fun cancelScheduledTrigger(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context,
            REQ_CODE_TRIGGER,
            Intent(context, AlarmTriggerReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pending)
    }

    fun showRingingNotification(
        context: Context,
        label: String?,
        snoozed: Boolean,
        snoozeRemainingSec: Long
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val openPending = buildOpenAppPendingIntent(context)

        val stopPending = PendingIntent.getBroadcast(
            context,
            REQ_CODE_STOP,
            Intent(context, AlarmActionReceiver::class.java).setAction(ACTION_STOP_ALARM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozePending = PendingIntent.getBroadcast(
            context,
            REQ_CODE_SNOOZE,
            Intent(context, AlarmActionReceiver::class.java).setAction(ACTION_SNOOZE_ALARM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (snoozed) "CoolClock · In Snooze" else "CoolClock · Sveglia attiva!"
        val text = if (snoozed) {
            label?.takeIf { it.isNotBlank() } ?: "Snooze in corso"
        } else {
            label?.takeIf { it.isNotBlank() } ?: "Sveglia in riproduzione"
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_RINGING)
            .setSmallIcon(R.drawable.ic_stat_coolclock)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(snoozed)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)

        if (snoozed && snoozeRemainingSec > 0) {
            builder
                .setWhen(System.currentTimeMillis() + snoozeRemainingSec * 1000L)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        } else if (!snoozed) {
            builder.addAction(0, "Snooze", snoozePending)
        }
        builder.addAction(0, "Stop", stopPending)

        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_RINGING, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    fun cancelRingingNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIF_ID_RINGING)
    }
}
