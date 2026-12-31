#include "cc_storage.h"
#include <Preferences.h>
#include <LittleFS.h>
#include <ArduinoJson.h>

DeviceSettings g_settings;
std::vector<AlarmItem> g_alarms;
std::vector<RadioStation> g_radios;

static Preferences s_prefs;
static const char* NVS_NS      = "cc_v2";
static const char* ALARMS_FILE = "/alarms.json";
static const char* RADIOS_FILE = "/radios.json";
static const char* TZ_FILE     = "/tz.json";

bool storageInit() {
    if (!LittleFS.begin(true)) {
        Serial.println("[STORAGE] LittleFS mount failed!");
        return false;
    }
    settingsLoad();
    alarmsLoad();
    radiosLoad();
    return true;
}

bool lookupTzCode(const char* tzName, char* outCode, size_t maxLen) {
    if (!tzName || strlen(tzName) == 0) return false;
    File f = LittleFS.open(TZ_FILE, "r");
    if (!f) {
        Serial.println("[STORAGE] Failed to open /tz.json");
        return false;
    }
    JsonDocument doc;
    DeserializationError err = deserializeJson(doc, f);
    f.close();
    if (err) {
        Serial.printf("[STORAGE] tz.json parse error: %s\n", err.c_str());
        return false;
    }
    const char* code = doc[tzName];
    if (!code || strlen(code) == 0) return false;
    strlcpy(outCode, code, maxLen);
    return true;
}

void settingsLoad() {
    s_prefs.begin(NVS_NS, true);
    s_prefs.getString("ssid", g_settings.wifiSSID, CC_MAX_SSID_LEN);
    s_prefs.getString("pass", g_settings.wifiPASS, CC_MAX_PASS_LEN);
    if (s_prefs.isKey("tz")) {
        s_prefs.getString("tz", g_settings.timeZone, CC_MAX_TZ_LEN);
    }
    if (s_prefs.isKey("tzCode")) {
        s_prefs.getString("tzCode", g_settings.tzCode, CC_MAX_TZ_LEN);
    }
    g_settings.defaultPirMode    = static_cast<PirMode>(s_prefs.getUChar("pirMode", static_cast<uint8_t>(PirMode::SNOOZE)));
    g_settings.snoozeMinutes     = s_prefs.getUChar("snoozeMin", 5);
    g_settings.autoStopMinutes   = s_prefs.getUChar("autoStop", 15);
    g_settings.defaultVolume     = s_prefs.getUChar("defVol", 10);
    g_settings.displayBrightness = s_prefs.getUChar("bright", 3);
    g_settings.blinkColon        = s_prefs.getBool("blinkCol", false);
    g_settings.forceBle          = s_prefs.getBool("forceBle", false);
    s_prefs.end();

    if (g_settings.defaultPirMode == PirMode::DEFAULT_MODE) {
        g_settings.defaultPirMode = PirMode::SNOOZE;
    }
    if (g_settings.snoozeMinutes == 0) g_settings.snoozeMinutes = 5;
    if (g_settings.autoStopMinutes == 0) g_settings.autoStopMinutes = 15;
    if (g_settings.defaultVolume > 21) g_settings.defaultVolume = 21;
    if (g_settings.displayBrightness > 7) g_settings.displayBrightness = 7;
}

void settingsSave() {
    char resolved[CC_MAX_TZ_LEN] = "";
    if (lookupTzCode(g_settings.timeZone, resolved, sizeof(resolved))) {
        strlcpy(g_settings.tzCode, resolved, CC_MAX_TZ_LEN);
    }
    s_prefs.begin(NVS_NS, false);
    s_prefs.putString("ssid", g_settings.wifiSSID);
    s_prefs.putString("pass", g_settings.wifiPASS);
    s_prefs.putString("tz", g_settings.timeZone);
    s_prefs.putString("tzCode", g_settings.tzCode);
    s_prefs.putUChar("pirMode", static_cast<uint8_t>(g_settings.defaultPirMode));
    s_prefs.putUChar("snoozeMin", g_settings.snoozeMinutes);
    s_prefs.putUChar("autoStop", g_settings.autoStopMinutes);
    s_prefs.putUChar("defVol", g_settings.defaultVolume);
    s_prefs.putUChar("bright", g_settings.displayBrightness);
    s_prefs.putBool("blinkCol", g_settings.blinkColon);
    s_prefs.putBool("forceBle", g_settings.forceBle);
    s_prefs.end();
}

bool alarmsLoad() {
    g_alarms.clear();
    if (!LittleFS.exists(ALARMS_FILE)) return true;
    File f = LittleFS.open(ALARMS_FILE, "r");
    if (!f) return false;

    JsonDocument doc;
    DeserializationError err = deserializeJson(doc, f);
    f.close();
    if (err || !doc.is<JsonArray>()) {
        Serial.printf("[STORAGE] alarms.json error: %s\n", err.c_str());
        return false;
    }

    for (JsonObject obj : doc.as<JsonArray>()) {
        if (g_alarms.size() >= CC_MAX_ALARMS) break;
        AlarmItem a;
        a.id         = obj["id"] | alarmsNextId();
        a.hour       = obj["hour"] | 7;
        a.minute     = obj["minute"] | 0;
        a.daysMask   = obj["daysMask"] | 0;
        strlcpy(a.date, obj["date"] | "", CC_MAX_DATE_LEN);
        strlcpy(a.skipDate, obj["skipDate"] | "", CC_MAX_DATE_LEN);
        strlcpy(a.label, obj["label"] | "", CC_MAX_LABEL_LEN);
        a.enabled    = obj["enabled"] | true;
        a.sourceType = strToSourceType(obj["sourceType"] | "sd");
        strlcpy(a.sourcePath, obj["sourcePath"] | "/alarm.mp3", CC_MAX_URL_LEN);
        strlcpy(a.fallbackPath, obj["fallbackPath"] | "/alarm.mp3", CC_MAX_PATH_LEN);
        a.volume     = obj["volume"] | g_settings.defaultVolume;
        a.fadeInSec  = obj["fadeInSec"] | 15;
        a.pirMode    = strToPirMode(obj["pirMode"] | "default", PirMode::DEFAULT_MODE);
        g_alarms.push_back(a);
    }
    return true;
}

bool alarmsSave() {
    JsonDocument doc;
    JsonArray arr = doc.to<JsonArray>();
    for (const auto& a : g_alarms) {
        JsonObject obj = arr.add<JsonObject>();
        obj["id"]           = a.id;
        obj["hour"]         = a.hour;
        obj["minute"]       = a.minute;
        obj["daysMask"]     = a.daysMask;
        obj["date"]         = a.date;
        obj["skipDate"]     = a.skipDate;
        obj["label"]        = a.label;
        obj["enabled"]      = a.enabled;
        obj["sourceType"]   = sourceTypeToStr(a.sourceType);
        obj["sourcePath"]   = a.sourcePath;
        obj["fallbackPath"] = a.fallbackPath;
        obj["volume"]       = a.volume;
        obj["fadeInSec"]    = a.fadeInSec;
        obj["pirMode"]      = pirModeToStr(a.pirMode);
    }

    File f = LittleFS.open(ALARMS_FILE, "w");
    if (!f) return false;
    serializeJson(doc, f);
    f.close();
    return true;
}

uint32_t alarmsNextId() {
    uint32_t maxId = 0;
    for (const auto& a : g_alarms) {
        if (a.id > maxId) maxId = a.id;
    }
    return maxId + 1;
}

bool radiosLoad() {
    g_radios.clear();
    if (!LittleFS.exists(RADIOS_FILE)) {
        // Seed one default station so the user has an example
        RadioStation r;
        r.id = 1;
        strlcpy(r.name, "Virgin Rock Classics", CC_MAX_LABEL_LEN);
        strlcpy(r.url, "http://icy.unitedradio.it/VirginRockClassics.mp3", CC_MAX_URL_LEN);
        g_radios.push_back(r);
        radiosSave();
        return true;
    }
    File f = LittleFS.open(RADIOS_FILE, "r");
    if (!f) return false;

    JsonDocument doc;
    DeserializationError err = deserializeJson(doc, f);
    f.close();
    if (err || !doc.is<JsonArray>()) return false;

    for (JsonObject obj : doc.as<JsonArray>()) {
        if (g_radios.size() >= CC_MAX_RADIOS) break;
        RadioStation r;
        r.id = obj["id"] | radiosNextId();
        strlcpy(r.name, obj["name"] | "", CC_MAX_LABEL_LEN);
        strlcpy(r.url, obj["url"] | "", CC_MAX_URL_LEN);
        if (strlen(r.url) > 0) g_radios.push_back(r);
    }
    return true;
}

bool radiosSave() {
    JsonDocument doc;
    JsonArray arr = doc.to<JsonArray>();
    for (const auto& r : g_radios) {
        JsonObject obj = arr.add<JsonObject>();
        obj["id"]   = r.id;
        obj["name"] = r.name;
        obj["url"]  = r.url;
    }
    File f = LittleFS.open(RADIOS_FILE, "w");
    if (!f) return false;
    serializeJson(doc, f);
    f.close();
    return true;
}

uint32_t radiosNextId() {
    uint32_t maxId = 0;
    for (const auto& r : g_radios) {
        if (r.id > maxId) maxId = r.id;
    }
    return maxId + 1;
}
