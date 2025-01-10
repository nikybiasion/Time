#include "cc_wifi.h"
#include "cc_settings.h"
#include "WiFi.h"

static void WiFiEvent(WiFiEvent_t event) {
  switch(event) {
    case ARDUINO_EVENT_WIFI_AP_START:
      WiFi.softAPsetHostname("CoolClockAP");
      break;
    case ARDUINO_EVENT_WIFI_STA_START:
      WiFi.setHostname("CoolClock");
      break;
    case ARDUINO_EVENT_WIFI_STA_DISCONNECTED:
      //WiFi.begin("", "");
      WiFi.reconnect();
    default:
      break;
  }
}

void initWifiAP(const char* wifiSSID,const char* wifiPASS) {
  WiFi.begin();
  delay( 500 );
  Serial.println("Init Wifi AP");
  WiFi.mode( WIFI_MODE_AP );

  WiFi.softAP(wifiSSID, wifiPASS);

}

bool initWifiClient() {
  uint32_t timeWaited = 0;

  WiFi.mode(WIFI_MODE_STA);

  Serial.println("Connecting to: " + String(cc_settings.wifiSSID));
  WiFi.begin(cc_settings.wifiSSID, cc_settings.wifiPASS);

  while(WiFi.status() != WL_CONNECTED) {
    if(timeWaited >= 30000) {
      Serial.println("Connection timeout");
      return false;
    }
    delay(5);
    timeWaited = timeWaited + 10;
  }
  WiFi.setSleep(false);
  Serial.println("WiFi connected");
  Serial.println("IP address: " + String(WiFi.localIP().toString().c_str()));

  return true;
}

void initWifi() {
  WiFi.onEvent(WiFiEvent);

  if (cc_settings.wifiMode == WIFI_MODE_AP)
	initWifiAP(cc_settings.wifiSSID,cc_settings.wifiPASS);
  else
    if(!initWifiClient()) {
      Serial.println("Failed to connect to WiFi Network");
      Serial.println("Starting up in AP mode instead!");
      initWifiAP(WIFI_AP_SSID,WIFI_AP_PWD);
    }

}