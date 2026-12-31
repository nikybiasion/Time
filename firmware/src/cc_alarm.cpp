#include "cc_alarm.h"
#include "cc_storage.h"
#include "cc_time.h"
#include "cc_audio.h"
#include "cc_pir.h"
#include "cc_display.h"

static AlarmRunState s_state = AlarmRunState::IDLE;
static AlarmItem s_activeAlarm;
static uint32_t s_ringStartMs = 0;
static uint32_t s_snoozeUntilMs = 0;
static int32_t s_lastTriggerMinuteKey = -1;
static uint32_t s_lastCheckMs = 0;

// Manual player sleep timer
static uint32_t s_sleepTimerEndMs = 0;

static void startRinging(const AlarmItem& alarm) {
    s_activeAlarm = alarm;
    s_state = AlarmRunState::RINGING;
    s_ringStartMs = millis();
    s_sleepTimerEndMs = 0; // cancel any manual sleep timer

    displaySetMode(DisplayMode::ALARM);
    pirArm();

    if (alarm.sourceType == AudioSourceType::WEB_RADIO) {
        audioPlayUrl(alarm.sourcePath, alarm.fallbackPath, alarm.volume, alarm.fadeInSec, true);
    } else {
        audioPlaySD(alarm.sourcePath, alarm.volume, alarm.fadeInSec, true);
    }
    Serial.printf("[ALARM] Ringing: id=%lu label=%s\n", (unsigned long)alarm.id, alarm.label);
}

void alarmInit() {
    s_state = AlarmRunState::IDLE;
}

void alarmStop() {
    if (s_state == AlarmRunState::IDLE) return;
    Serial.println("[ALARM] Stopped");
    audioStop();
    pirDisarm();
    s_state = AlarmRunState::IDLE;
    s_snoozeUntilMs = 0;
    displaySetMode(DisplayMode::CLOCK);
}

void alarmSnooze() {
    if (s_state != AlarmRunState::RINGING) return;
    Serial.printf("[ALARM] Snoozed for %u min\n", g_settings.snoozeMinutes);
    audioStop();
    pirDisarm();
    s_state = AlarmRunState::SNOOZED;
    s_snoozeUntilMs = millis() + (uint32_t)g_settings.snoozeMinutes * 60000UL;
    displaySetMode(DisplayMode::CLOCK);
    displayShowSnoozeBrief();
}

static bool matchesAlarm(const AlarmItem& a, const struct tm& t) {
    if (!a.enabled) return false;
    if (a.hour != t.tm_hour || a.minute != t.tm_min) return false;

    char today[11];
    snprintf(today, sizeof(today), "%04d-%02d-%02d", t.tm_year + 1900, t.tm_mon + 1, t.tm_mday);

    if (strlen(a.skipDate) == 10 && strcmp(a.skipDate, today) == 0) {
        return false;
    }

    if (strlen(a.date) == 10) {
        return strcmp(a.date, today) == 0;
    }

    if (a.daysMask == 0) {
        // One-shot alarm without explicit date -> fires at next matching HH:MM
        return true;
    }

    uint8_t dayBit = (1 << t.tm_wday); // tm_wday: 0=Sun .. 6=Sat
    return (a.daysMask & dayBit) != 0;
}

void alarmLoop() {
    uint32_t now = millis();

    // 1. Sleep timer check (manual playback)
    if (s_sleepTimerEndMs > 0 && (int32_t)(now - s_sleepTimerEndMs) >= 0) {
        Serial.println("[PLAYER] Sleep timer expired, stopping audio");
        s_sleepTimerEndMs = 0;
        if (s_state == AlarmRunState::IDLE) {
            audioStop();
        }
    }

    // 2. Active ringing state
    if (s_state == AlarmRunState::RINGING) {
        if (pirConsumeTrigger()) {
            PirMode effectiveMode = (s_activeAlarm.pirMode == PirMode::DEFAULT_MODE)
                                    ? g_settings.defaultPirMode
                                    : s_activeAlarm.pirMode;
            if (effectiveMode == PirMode::SNOOZE) {
                alarmSnooze();
            } else {
                alarmStop();
            }
            return;
        }
        uint32_t autoStopMs = (uint32_t)g_settings.autoStopMinutes * 60000UL;
        if (autoStopMs > 0 && (now - s_ringStartMs >= autoStopMs)) {
            Serial.println("[ALARM] Auto-stop timeout reached");
            alarmStop();
        }
        return;
    }

    // 3. Snoozed state
    if (s_state == AlarmRunState::SNOOZED) {
        if ((int32_t)(now - s_snoozeUntilMs) >= 0) {
            Serial.println("[ALARM] Snooze expired, ringing again!");
            startRinging(s_activeAlarm);
        }
        return;
    }

    // 4. Idle: check schedule once per second
    if (now - s_lastCheckMs < 1000) return;
    s_lastCheckMs = now;

    struct tm t;
    if (!timeGetLocal(t)) return;

    int32_t minuteKey = t.tm_yday * 1440 + t.tm_hour * 60 + t.tm_min;
    if (minuteKey == s_lastTriggerMinuteKey) return;

    for (auto& a : g_alarms) {
        if (matchesAlarm(a, t)) {
            s_lastTriggerMinuteKey = minuteKey;
            bool isOneShot = (a.daysMask == 0);
            AlarmItem copy = a;
            if (isOneShot) {
                a.enabled = false;
                alarmsSave();
            }
            startRinging(copy);
            break;
        }
    }
}

AlarmRunState alarmGetState() {
    return s_state;
}

const AlarmItem* alarmGetActive() {
    return (s_state == AlarmRunState::IDLE) ? nullptr : &s_activeAlarm;
}

uint32_t alarmSnoozeRemainingSec() {
    if (s_state != AlarmRunState::SNOOZED) return 0;
    int32_t rem = (int32_t)(s_snoozeUntilMs - millis());
    return (rem > 0) ? (uint32_t)(rem / 1000) : 0;
}

void playerStartManual(AudioSourceType type, const char* source, uint8_t volume, uint16_t sleepTimerMin) {
    if (s_state != AlarmRunState::IDLE) {
        alarmStop();
    }
    if (type == AudioSourceType::WEB_RADIO) {
        audioPlayUrl(source, "", volume, 0, false);
    } else {
        audioPlaySD(source, volume, 0, false);
    }
    if (sleepTimerMin > 0) {
        s_sleepTimerEndMs = millis() + (uint32_t)sleepTimerMin * 60000UL;
    } else {
        s_sleepTimerEndMs = 0;
    }
}

void playerStopManual() {
    s_sleepTimerEndMs = 0;
    if (s_state == AlarmRunState::IDLE) {
        audioStop();
    }
}

uint32_t playerSleepTimerRemainingSec() {
    if (s_sleepTimerEndMs == 0) return 0;
    int32_t rem = (int32_t)(s_sleepTimerEndMs - millis());
    return (rem > 0) ? (uint32_t)(rem / 1000) : 0;
}
