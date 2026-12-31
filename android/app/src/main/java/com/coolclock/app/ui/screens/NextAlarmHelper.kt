package com.coolclock.app.ui.screens

import com.coolclock.app.data.model.AlarmDto
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

data class NextAlarmInfo(
    val alarm: AlarmDto,
    val triggerAt: LocalDateTime
)

private fun dayOfWeekToFirmwareBit(dow: DayOfWeek): Int = when (dow) {
    DayOfWeek.SUNDAY -> 0
    DayOfWeek.MONDAY -> 1
    DayOfWeek.TUESDAY -> 2
    DayOfWeek.WEDNESDAY -> 3
    DayOfWeek.THURSDAY -> 4
    DayOfWeek.FRIDAY -> 5
    DayOfWeek.SATURDAY -> 6
}

private fun italianDayShort(dow: DayOfWeek): String = when (dow) {
    DayOfWeek.MONDAY -> "Lun"
    DayOfWeek.TUESDAY -> "Mar"
    DayOfWeek.WEDNESDAY -> "Mer"
    DayOfWeek.THURSDAY -> "Gio"
    DayOfWeek.FRIDAY -> "Ven"
    DayOfWeek.SATURDAY -> "Sab"
    DayOfWeek.SUNDAY -> "Dom"
}

fun computeNextAlarm(
    alarms: List<AlarmDto>,
    now: LocalDateTime = LocalDateTime.now()
): NextAlarmInfo? {
    var best: NextAlarmInfo? = null

    for (alarm in alarms) {
        if (!alarm.enabled) continue

        val candidate: LocalDateTime? = when {
            alarm.date.isNotBlank() -> {
                try {
                    val dt = LocalDate.parse(alarm.date).atTime(alarm.hour, alarm.minute)
                    if (dt.isAfter(now) && dt.toLocalDate().toString() != alarm.skipDate) dt else null
                } catch (_: Exception) {
                    null
                }
            }
            alarm.daysMask == 0 -> {
                val today = now.toLocalDate().atTime(alarm.hour, alarm.minute)
                val first = if (today.isAfter(now)) today else today.plusDays(1)
                if (first.toLocalDate().toString() == alarm.skipDate) null else first
            }
            else -> {
                (0L..7L).asSequence()
                    .map { offset -> now.toLocalDate().plusDays(offset).atTime(alarm.hour, alarm.minute) }
                    .firstOrNull { dt ->
                        val bit = dayOfWeekToFirmwareBit(dt.dayOfWeek)
                        (alarm.daysMask and (1 shl bit)) != 0 &&
                            dt.isAfter(now) &&
                            dt.toLocalDate().toString() != alarm.skipDate
                    }
            }
        }

        if (candidate != null && (best == null || candidate.isBefore(best.triggerAt))) {
            best = NextAlarmInfo(alarm, candidate)
        }
    }

    return best
}

fun formatNextAlarmStatic(info: NextAlarmInfo, now: LocalDateTime = LocalDateTime.now()): String {
    val today = now.toLocalDate()
    val targetDate = info.triggerAt.toLocalDate()
    val timeStr = "%02d:%02d".format(info.triggerAt.hour, info.triggerAt.minute)

    val dayStr = when (targetDate) {
        today -> "Oggi"
        today.plusDays(1) -> "Domani"
        else -> "${italianDayShort(info.triggerAt.dayOfWeek)} ${targetDate.dayOfMonth}/${targetDate.monthValue}"
    }

    return "$dayStr alle $timeStr"
}

fun formatNextAlarmSummary(info: NextAlarmInfo, now: LocalDateTime = LocalDateTime.now()): String {
    val totalMinutes = Duration.between(now, info.triggerAt).toMinutes().coerceAtLeast(1)
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    val mins = totalMinutes % 60

    val countdown = when {
        days > 0 -> "tra ${days}g ${hours}h"
        hours > 0 -> "tra ${hours}h ${mins}m"
        else -> "tra ${mins}m"
    }

    return "${formatNextAlarmStatic(info, now)} ($countdown)"
}
