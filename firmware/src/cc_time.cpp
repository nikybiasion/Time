#include "cc_time.h"
#include "cc_storage.h"
#include <Arduino.h>
#include <esp_sntp.h>

static volatile bool s_timeSynced = false;

static void onTimeSync(struct timeval* t) {
    s_timeSynced = true;
    Serial.println("[TIME] NTP synchronized!");
}

void timeSetup() {
    sntp_set_sync_interval(18000000UL); // 5 hours
    sntp_set_time_sync_notification_cb(onTimeSync);
    timeApplyTimezone();
}

void timeApplyTimezone() {
    const char* tz = (strlen(g_settings.tzCode) > 0) ? g_settings.tzCode : "UTC0";
    Serial.printf("[TIME] Applying TZ: %s (%s)\n", g_settings.timeZone, tz);
    configTzTime(tz, "pool.ntp.org", "time.nist.gov");
}

bool timeGetLocal(struct tm& out) {
    if (!getLocalTime(&out, 10)) {
        return false;
    }
    return (out.tm_year + 1900) >= 2024;
}

bool timeIsValid() {
    struct tm t;
    return s_timeSynced || timeGetLocal(t);
}
