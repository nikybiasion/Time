#include "cc_wifi.h"
#include "cc_storage.h"
#include <WiFi.h>
#include <ESPmDNS.h>

static bool s_mdnsStarted = false;

static void onWiFiEvent(WiFiEvent_t event) {
    switch (event) {
        case ARDUINO_EVENT_WIFI_STA_START:
            WiFi.setHostname("CoolClock");
            break;
        case ARDUINO_EVENT_WIFI_STA_DISCONNECTED:
            Serial.println("[WIFI] Disconnected, attempting reconnect...");
            WiFi.reconnect();
            break;
        default:
            break;
    }
}

bool wifiInit() {
    if (strlen(g_settings.wifiSSID) == 0) {
        Serial.println("[WIFI] No SSID configured.");
        return false;
    }

    WiFi.onEvent(onWiFiEvent);
    WiFi.mode(WIFI_STA);
    WiFi.setHostname("CoolClock");
    WiFi.begin(g_settings.wifiSSID, g_settings.wifiPASS);

    Serial.printf("[WIFI] Connecting to %s", g_settings.wifiSSID);
    const uint32_t startMs = millis();
    constexpr uint32_t TIMEOUT_MS = 20000;

    while (WiFi.status() != WL_CONNECTED) {
        if (millis() - startMs >= TIMEOUT_MS) {
            Serial.println("\n[WIFI] Connection timeout!");
            WiFi.disconnect(true, true);
            return false;
        }
        delay(250);
        Serial.print(".");
    }

    WiFi.setSleep(false);
    Serial.printf("\n[WIFI] Connected! IP: %s\n", WiFi.localIP().toString().c_str());

    if (MDNS.begin("CoolClock")) {
        MDNS.addService("http", "tcp", 80);
        MDNS.addServiceTxt("http", "tcp", "app", "coolclock");
        MDNS.addServiceTxt("http", "tcp", "ver", CC_FW_VERSION);
        s_mdnsStarted = true;
        Serial.println("[WIFI] mDNS started: http://coolclock.local");
    }
    return true;
}

bool wifiIsConnected() {
    return WiFi.status() == WL_CONNECTED;
}

String wifiGetIp() {
    return wifiIsConnected() ? WiFi.localIP().toString() : String("0.0.0.0");
}

int wifiGetRssi() {
    return wifiIsConnected() ? WiFi.RSSI() : -100;
}
