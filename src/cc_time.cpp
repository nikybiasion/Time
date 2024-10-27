#include "cc_time.h"
#include "cc_settings.h"
#include "time.h"
#include "esp_sntp.h"

void timeavailable(struct timeval *t) {
  Serial.println("Got time adjustment from NTP!");
  getLocalTime();
}

void setupTime() {
   Serial.println(cc_settings.tzCode);
   sntp_set_sync_interval(5 * 60 * 1000UL); // 12 hours 12 * 60 * 60 * 1000UL
   sntp_set_time_sync_notification_cb(timeavailable);
   configTzTime(cc_settings.tzCode, "pool.ntp.org", "time.nist.gov");
}

void getLocalTime() {
  struct tm timeinfo;
  if (!getLocalTime(&timeinfo)) {
    Serial.println("No time available (yet)");
    return;
  }
  //Serial.println(&timeinfo, "%A, %B %d %Y %H:%M:%S");
}