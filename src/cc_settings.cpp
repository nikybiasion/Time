#include "cc_settings.h"
#include "Preferences.h"
#include "ArduinoJson.h"
#include "FS.h"
#include "SPIFFS.h"

#include "cc_wifi.h"

bool alarmEnabled;
bool alarmTriggered;
bool alarmPlaying;
struct cc_SettingStruct cc_settings;
Preferences cc_prefs;

bool getTZcode(char *tzCode)
{
    Serial.println("Mounting FS...");
    if (!SPIFFS.begin())
    {
        Serial.println("Failed to mount file system");
        return false;
    }
    File tzFile = SPIFFS.open("/tz.json", "r");
    if (!tzFile)
    {
        Serial.println("Failed to open TimeZone file");
        return false;
    }
    JsonDocument doc;
    DeserializationError error = deserializeJson(doc, tzFile);
    if (error)
    {
        Serial.println(F("Failed to read file, using default configuration"));
        return false;
    }
    strlcpy(tzCode,                         // <- destination
            doc[cc_settings.timeZone] | "", // <- source
            MAX_TZ_STR);
    tzFile.close();
    return true;
}

void cc_SettingStruct::setup()
{
    Serial.println("Setup NVS");
    cc_prefs.begin("cc_prefs", RO_MODE);
    bool tpInit = cc_prefs.isKey("nvsInit");
    if (tpInit == false)
    {
        Serial.println("Init NVS");
        cc_prefs.end();
        cc_prefs.begin("cc_prefs", RW_MODE);
        cc_prefs.putUInt("wifiMode", WIFI_MODE_AP);
        cc_prefs.putString("wifiSSID", WIFI_AP_SSID);
        cc_prefs.putString("wifiPASS", WIFI_AP_PWD);
        cc_prefs.putString("timeZone", "");
        cc_prefs.putString("tzCode", "");
        cc_prefs.putUInt("version", 0);
        cc_prefs.putBool("nvsInit", true);
    }
    cc_prefs.end();
}

void cc_SettingStruct::load()
{
    Serial.println("Load NVS");
    cc_prefs.begin("cc_prefs", RO_MODE);
    cc_settings.version = cc_prefs.getUInt("version");
    switch (cc_settings.version)
    {
    case 0:
        cc_settings.wifiMode = cc_prefs.getUInt("wifiMode");
        cc_prefs.getString("wifiSSID", cc_settings.wifiSSID, MAX_WIFI_STR);
        cc_prefs.getString("wifiPASS", cc_settings.wifiPASS, MAX_WIFI_STR);
        cc_prefs.getString("timeZone", cc_settings.timeZone, MAX_TZ_STR);
        cc_prefs.getString("tzCode", cc_settings.tzCode, MAX_TZ_STR);
        /*Serial.println(cc_settings.wifiMode);
        Serial.println(cc_settings.wifiSSID);
        Serial.println(cc_settings.wifiPASS);
        Serial.println(cc_settings.timeZone);*/
        break;
        ;
    default:
        Serial.println("Load NVS failed: wrong version");
    }
    cc_prefs.end();
}

void cc_SettingStruct::save()
{
    Serial.println("Save NVS");
    cc_prefs.begin("cc_prefs", RW_MODE);
    cc_settings.version = cc_prefs.getUInt("version");
    switch (cc_settings.version)
    {
    case 0:
        cc_prefs.putUInt("wifiMode", cc_settings.wifiMode);
        cc_prefs.putString("wifiSSID", cc_settings.wifiSSID);
        cc_prefs.putString("wifiPASS", cc_settings.wifiPASS);
        cc_prefs.putString("timeZone", cc_settings.timeZone);
        getTZcode(cc_settings.tzCode);
        cc_prefs.putString("tzCode", cc_settings.tzCode);
        /*Serial.println(cc_settings.wifiMode);
        Serial.println(cc_settings.wifiSSID);
        Serial.println(cc_settings.wifiPASS);
        Serial.println(cc_settings.timeZone);
        Serial.println(cc_settings.tzCode);*/
        break;
        ;
    default:
        Serial.println("Save NVS failed: wrong version");
    }
    cc_prefs.end();
}
