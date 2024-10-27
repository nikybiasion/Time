#include <Arduino.h>
#include "cc_settings.h"
#include "cc_wifi.h"
#include "cc_web.h"
#include "cc_time.h"
#include "cc_tm1637.h"
//#include <nvs_flash.h>


void setup() {
  Serial.begin (115200);
  //while (!Serial) { ; }
  delay(500);
  //nvs_flash_erase();      // erase the NVS partition and...
  //nvs_flash_init();       
  cc_settings.setup();
  cc_settings.load();
  delay(500);
  initWifi();
  initWebServer();
  setupTime();
  setupDisplay();
  //configTzTime(cc_settings.timeZone, ntpServer1, ntpServer2);

}

void loop() {

  displayTime();
  delay(5);
}