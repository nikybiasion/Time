#include "cc_time.h"
#include "cc_settings.h"
#include "time.h"
#include "esp_sntp.h"
#include "cc_audio.h"
#include "cc_tm1637.h"

extern int hours=-1;
extern int minutes=-1;

void timeavailable(struct timeval *t)
{
  Serial.println("Got time adjustment from NTP!");
  getLocalTime();
}

void setupTime()
{
  Serial.println(cc_settings.tzCode);
  sntp_set_sync_interval(18000000UL); // 5 hours 5 * 60 * 60 * 1000UL
  sntp_set_time_sync_notification_cb(timeavailable);
  configTzTime(cc_settings.tzCode, "pool.ntp.org", "time.nist.gov");
}

void getLocalTime()
{
  struct tm timeinfo;
  if (!getLocalTime(&timeinfo))
  {
    Serial.println("No time available (yet)");
    return;
  }
  // Serial.println(&timeinfo, "%A, %B %d %Y %H:%M:%S");
}

void setAlarm(int h, int m){
  hours=h;
  minutes=m;
}

void checkAlarm()
{
  struct tm timeinfo;
  if (getLocalTime(&timeinfo))
  {
    if (alarmEnabled && !alarmTriggered && timeinfo.tm_min == minutes && timeinfo.tm_hour == hours)
    {
      alarmTriggered=true;
      Serial.println("alarm triggered");
    }
  }
}