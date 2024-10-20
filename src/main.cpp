#include <Arduino.h>
#include "cc_settings.h"
#include "cc_wifi.h"
#include "cc_web.h"

void setup() {

  cc_settings.setup();
  cc_settings.load();
  Serial.begin (115200);
  initWifi();
  initWebServer();

}

void loop() {

  Serial.println(cc_settings.wifiMode);
  Serial.println(cc_settings.timeZone);
  Serial.println(cc_settings.wifiPASS);
  Serial.println(cc_settings.wifiSSID);

  sleep(5);
}