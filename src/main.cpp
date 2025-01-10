#include <Arduino.h>
#include "cc_settings.h"
#include "cc_wifi.h"
#include "cc_web.h"
#include "cc_time.h"
#include "cc_tm1637.h"
// #include <nvs_flash.h>
#include "cc_audio.h"
#include "cc_pir.h"
#include "cc_sdcard.h"

void setup()
{
  Serial.begin(115200);
  setupDisplay();
  delay(500);
  // nvs_flash_erase();      // erase the NVS partition and...
  // nvs_flash_init();
  cc_settings.setup();
  cc_settings.load();
  delay(500);
  initWifi();
  delay(500);
  initWebServer();
  delay(500);
  audioInit();
  delay(500);
  setupTime();
  delay(500);
  setupSD();
  alarmEnabled= true;
  alarmPlaying= false;
  // configTzTime(cc_settings.timeZone, ntpServer1, ntpServer2);
}

void loop()
{

  displayTime();
  vTaskDelay(5);
  checkAlarm();
  if (alarmTriggered && !alarmPlaying){
    //audioConnecttohost("http://icy.unitedradio.it/VirginRockClassics.mp3");
    audioConnecttoSD("alarm.mp3");
    alarmPlaying=true;
    setPIR();
  }
  if (alarmPlaying && !alarmEnabled){
    audioStop();
    alarmPlaying=false;
    alarmTriggered=false;
    Serial.println("stoppàveramente");
  }
  otaCheckReboot();
}