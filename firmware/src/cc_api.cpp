#include "cc_api.h"
#include "cc_storage.h"
#include "cc_wifi.h"
#include "cc_time.h"
#include "cc_alarm.h"
#include "cc_audio.h"
#include "cc_display.h"
#include "cc_sdcard.h"
#include "cc_ota.h"
#include "cc_pir.h"

#include <ESPAsyncWebServer.h>
#include <ArduinoJson.h>
#include <LittleFS.h>
#include <SD.h>

static AsyncWebServer s_server(80);
static bool s_pendingReboot = false;
static uint32_t s_rebootAtMs = 0;

// Helper to accumulate JSON body cleanly in ESPAsyncWebServer
static void handleJsonBody(
    AsyncWebServerRequest* request,
    uint8_t* data,
    size_t len,
    size_t index,
    size_t total
) {
    if (index == 0) {
        auto* buf = new String();
        buf->reserve(total + 1);
        request->_tempObject = buf;
    }
    if (request->_tempObject) {
        auto* buf = static_cast<String*>(request->_tempObject);
        buf->concat(reinterpret_cast<const char*>(data), len);
    }
}

static bool parseRequestJson(AsyncWebServerRequest* request, JsonDocument& doc) {
    if (!request->_tempObject) return false;
    auto* buf = static_cast<String*>(request->_tempObject);
    DeserializationError err = deserializeJson(doc, *buf);
    delete buf;
    request->_tempObject = nullptr;
    return !err;
}

static void sendJson(AsyncWebServerRequest* request, int code, const JsonDocument& doc) {
    String out;
    serializeJson(doc, out);
    request->send(code, "application/json", out);
}

static void sendOk(AsyncWebServerRequest* request, const char* msg = "ok") {
    JsonDocument doc;
    doc["ok"] = true;
    doc["message"] = msg;
    sendJson(request, 200, doc);
}

static void sendError(AsyncWebServerRequest* request, int code, const char* err) {
    JsonDocument doc;
    doc["ok"] = false;
    doc["error"] = err;
    sendJson(request, code, doc);
}

static void serializeAlarm(JsonObject obj, const AlarmItem& a) {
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

static void applyAlarmFromJson(AlarmItem& a, const JsonDocument& doc) {
    if (!doc["hour"].isNull())         a.hour = doc["hour"].as<uint8_t>() % 24;
    if (!doc["minute"].isNull())       a.minute = doc["minute"].as<uint8_t>() % 60;
    if (!doc["daysMask"].isNull())     a.daysMask = doc["daysMask"].as<uint8_t>();
    if (!doc["date"].isNull())         strlcpy(a.date, doc["date"] | "", CC_MAX_DATE_LEN);
    if (!doc["skipDate"].isNull())     strlcpy(a.skipDate, doc["skipDate"] | "", CC_MAX_DATE_LEN);
    if (!doc["label"].isNull())        strlcpy(a.label, doc["label"] | "", CC_MAX_LABEL_LEN);
    if (!doc["enabled"].isNull())      a.enabled = doc["enabled"].as<bool>();
    if (!doc["sourceType"].isNull())   a.sourceType = strToSourceType(doc["sourceType"] | "sd");
    if (!doc["sourcePath"].isNull())   strlcpy(a.sourcePath, doc["sourcePath"] | "/alarm.mp3", CC_MAX_URL_LEN);
    if (!doc["fallbackPath"].isNull()) strlcpy(a.fallbackPath, doc["fallbackPath"] | "/alarm.mp3", CC_MAX_PATH_LEN);
    if (!doc["volume"].isNull()) {
        uint8_t v = doc["volume"].as<uint8_t>();
        a.volume = (v > 21) ? 21 : v;
    }
    if (!doc["fadeInSec"].isNull())    a.fadeInSec = doc["fadeInSec"].as<uint8_t>();
    if (!doc["pirMode"].isNull())      a.pirMode = strToPirMode(doc["pirMode"] | "default", PirMode::DEFAULT_MODE);
}

static bool extractTrailingId(const String& url, const char* prefix, uint32_t& outId) {
    if (!url.startsWith(prefix)) return false;
    String rest = url.substring(strlen(prefix));
    if (rest.length() == 0) return false;
    outId = (uint32_t)rest.toInt();
    return outId > 0;
}

class AlarmPutHandler : public AsyncWebHandler {
public:
    bool canHandle(AsyncWebServerRequest* req) const override {
        uint32_t id = 0;
        return req->method() == HTTP_PUT && extractTrailingId(req->url(), "/api/alarms/", id);
    }
    bool isRequestHandlerTrivial() const override { return false; }
    void handleBody(AsyncWebServerRequest* req, uint8_t* data, size_t len, size_t index, size_t total) override {
        handleJsonBody(req, data, len, index, total);
    }
    void handleRequest(AsyncWebServerRequest* req) override {
        uint32_t id = 0;
        if (!extractTrailingId(req->url(), "/api/alarms/", id)) {
            sendError(req, 400, "Invalid ID");
            return;
        }
        JsonDocument doc;
        if (!parseRequestJson(req, doc)) {
            sendError(req, 400, "Invalid JSON");
            return;
        }
        for (auto& a : g_alarms) {
            if (a.id == id) {
                applyAlarmFromJson(a, doc);
                alarmsSave();
                JsonDocument out;
                serializeAlarm(out.to<JsonObject>(), a);
                sendJson(req, 200, out);
                return;
            }
        }
        sendError(req, 404, "Alarm not found");
    }
};

void apiInit() {
    DefaultHeaders::Instance().addHeader("Access-Control-Allow-Origin", "*");
    DefaultHeaders::Instance().addHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
    DefaultHeaders::Instance().addHeader("Access-Control-Allow-Headers", "Content-Type");

    // 1. GET /api/status
    s_server.on("/api/status", HTTP_GET, [](AsyncWebServerRequest* req) {
        JsonDocument doc;
        doc["fwVersion"] = CC_FW_VERSION;
        doc["ip"]        = wifiGetIp();
        doc["rssi"]      = wifiGetRssi();
        doc["freeHeap"]  = ESP.getFreeHeap();
        doc["sdMounted"] = sdIsMounted();
        doc["sdSizeMB"]  = sdCardSizeMB();
        doc["sdStatus"]  = sdGetStatusText();
        doc["timeValid"] = timeIsValid();
        doc["pirMotion"] = pirIsMotionActive();
        doc["pirLastMotionAgoSec"] = pirLastMotionAgoSec();

        struct tm t;
        if (timeGetLocal(t)) {
            char buf[20];
            snprintf(buf, sizeof(buf), "%04d-%02d-%02d %02d:%02d:%02d",
                     t.tm_year + 1900, t.tm_mon + 1, t.tm_mday,
                     t.tm_hour, t.tm_min, t.tm_sec);
            doc["localTime"] = buf;
            doc["hour"]      = t.tm_hour;
            doc["minute"]    = t.tm_min;
            doc["second"]    = t.tm_sec;
        } else {
            doc["localTime"] = "";
        }

        AlarmRunState st = alarmGetState();
        doc["alarmState"] = (st == AlarmRunState::RINGING) ? "ringing"
                          : (st == AlarmRunState::SNOOZED) ? "snoozed" : "idle";
        if (const AlarmItem* active = alarmGetActive()) {
            doc["activeAlarmId"]    = active->id;
            doc["activeAlarmLabel"] = active->label;
        }
        doc["snoozeRemainingSec"]     = alarmSnoozeRemainingSec();
        doc["playing"]                = audioIsPlaying();
        doc["volume"]                 = audioGetVolume();
        doc["currentSource"]          = audioGetCurrentSource();
        doc["currentSourceType"]      = sourceTypeToStr(audioGetSourceType());
        doc["sleepTimerRemainingSec"] = playerSleepTimerRemainingSec();
        sendJson(req, 200, doc);
    });

    // 2. GET /api/settings
    s_server.on("/api/settings", HTTP_GET, [](AsyncWebServerRequest* req) {
        JsonDocument doc;
        doc["wifiSSID"]          = g_settings.wifiSSID;
        doc["timeZone"]          = g_settings.timeZone;
        doc["defaultPirMode"]    = pirModeToStr(g_settings.defaultPirMode);
        doc["snoozeMinutes"]     = g_settings.snoozeMinutes;
        doc["autoStopMinutes"]   = g_settings.autoStopMinutes;
        doc["defaultVolume"]     = g_settings.defaultVolume;
        doc["displayBrightness"] = g_settings.displayBrightness;
        doc["blinkColon"]        = g_settings.blinkColon;
        sendJson(req, 200, doc);
    });

    // 3. PUT /api/settings
    s_server.on("/api/settings", HTTP_PUT, [](AsyncWebServerRequest* req) {
        JsonDocument doc;
        if (!parseRequestJson(req, doc)) {
            sendError(req, 400, "Invalid JSON");
            return;
        }
        bool tzChanged = false;
        bool wifiChanged = false;

        if (!doc["timeZone"].isNull()) {
            const char* tz = doc["timeZone"];
            if (tz && strlen(tz) > 0 && strcmp(tz, g_settings.timeZone) != 0) {
                strlcpy(g_settings.timeZone, tz, CC_MAX_TZ_LEN);
                tzChanged = true;
            }
        }
        if (!doc["wifiSSID"].isNull()) {
            const char* ssid = doc["wifiSSID"];
            if (ssid && strlen(ssid) > 0) {
                strlcpy(g_settings.wifiSSID, ssid, CC_MAX_SSID_LEN);
                wifiChanged = true;
            }
        }
        if (!doc["wifiPASS"].isNull()) {
            strlcpy(g_settings.wifiPASS, doc["wifiPASS"] | "", CC_MAX_PASS_LEN);
            wifiChanged = true;
        }
        if (!doc["defaultPirMode"].isNull()) {
            PirMode m = strToPirMode(doc["defaultPirMode"] | "snooze", PirMode::SNOOZE);
            if (m != PirMode::DEFAULT_MODE) g_settings.defaultPirMode = m;
        }
        if (!doc["snoozeMinutes"].isNull()) {
            uint8_t s = doc["snoozeMinutes"].as<uint8_t>();
            if (s >= 1 && s <= 60) g_settings.snoozeMinutes = s;
        }
        if (!doc["autoStopMinutes"].isNull()) {
            uint8_t a = doc["autoStopMinutes"].as<uint8_t>();
            if (a >= 1 && a <= 60) g_settings.autoStopMinutes = a;
        }
        if (!doc["defaultVolume"].isNull()) {
            uint8_t v = doc["defaultVolume"].as<uint8_t>();
            g_settings.defaultVolume = (v > 21) ? 21 : v;
        }
        if (!doc["displayBrightness"].isNull()) {
            uint8_t b = doc["displayBrightness"].as<uint8_t>();
            g_settings.displayBrightness = (b > 7) ? 7 : b;
            displaySetBrightness(g_settings.displayBrightness);
        }
        if (!doc["blinkColon"].isNull()) {
            g_settings.blinkColon = doc["blinkColon"].as<bool>();
        }

        settingsSave();
        if (tzChanged) timeApplyTimezone();

        sendOk(req, wifiChanged ? "Settings saved, rebooting for WiFi" : "Settings saved");
        if (wifiChanged) {
            s_pendingReboot = true;
            s_rebootAtMs = millis() + 800;
        }
    }, nullptr, handleJsonBody);

    // 4. GET /api/alarms
    s_server.on("/api/alarms", HTTP_GET, [](AsyncWebServerRequest* req) {
        JsonDocument doc;
        JsonArray arr = doc.to<JsonArray>();
        for (const auto& a : g_alarms) {
            serializeAlarm(arr.add<JsonObject>(), a);
        }
        sendJson(req, 200, doc);
    });

    // 5. POST /api/alarms
    s_server.on("/api/alarms", HTTP_POST, [](AsyncWebServerRequest* req) {
        if (g_alarms.size() >= CC_MAX_ALARMS) {
            sendError(req, 400, "Max alarms reached");
            return;
        }
        JsonDocument doc;
        if (!parseRequestJson(req, doc)) {
            sendError(req, 400, "Invalid JSON");
            return;
        }
        AlarmItem a;
        a.id = alarmsNextId();
        a.volume = g_settings.defaultVolume;
        applyAlarmFromJson(a, doc);
        g_alarms.push_back(a);
        alarmsSave();

        JsonDocument out;
        serializeAlarm(out.to<JsonObject>(), a);
        sendJson(req, 201, out);
    }, nullptr, handleJsonBody);

    // 6. Alarm actions
    s_server.on("/api/alarm/stop", HTTP_POST, [](AsyncWebServerRequest* req) {
        alarmStop();
        sendOk(req, "Alarm stopped");
    });
    s_server.on("/api/alarm/snooze", HTTP_POST, [](AsyncWebServerRequest* req) {
        alarmSnooze();
        sendOk(req, "Alarm snoozed");
    });

    // 7. SD files: list, remount, delete, upload
    s_server.on("/api/sd/files", HTTP_GET, [](AsyncWebServerRequest* req) {
        JsonDocument doc;
        JsonArray arr = doc.to<JsonArray>();
        sdListMp3Files(arr);
        sendJson(req, 200, doc);
    });

    s_server.on("/api/sd/remount", HTTP_POST, [](AsyncWebServerRequest* req) {
        bool ok = sdRemount();
        JsonDocument doc;
        doc["ok"]        = ok;
        doc["sdMounted"] = sdIsMounted();
        doc["sdSizeMB"]  = sdCardSizeMB();
        doc["sdStatus"]  = sdGetStatusText();
        doc["message"]   = ok ? "SD rilevata correttamente" : sdGetStatusText();
        sendJson(req, ok ? 200 : 500, doc);
    });

    s_server.on("/api/sd/files", HTTP_DELETE, [](AsyncWebServerRequest* req) {
        if (!req->hasParam("name")) {
            sendError(req, 400, "Missing name param");
            return;
        }
        String name = req->getParam("name")->value();
        if (sdDeleteFile(name)) {
            sendOk(req, "File deleted");
        } else {
            sendError(req, 404, "File not found or delete failed");
        }
    });

    static bool s_sdUploadOk = false;
    static String s_sdUploadErr;

    s_server.on(
        "/api/sd/upload",
        HTTP_POST,
        [](AsyncWebServerRequest* req) {
            if (req->_tempFile) {
                req->_tempFile.flush();
                req->_tempFile.close();
            }
            if (s_sdUploadOk) {
                sendOk(req, "Upload complete");
            } else {
                sendError(req, 500, s_sdUploadErr.length() > 0 ? s_sdUploadErr.c_str() : "SD upload failed");
            }
        },
        [](AsyncWebServerRequest* req, const String& filename, size_t index, uint8_t* data, size_t len, bool final) {
            if (index == 0) {
                s_sdUploadOk = false;
                s_sdUploadErr = "";
                if (!sdIsMounted() && !sdInit()) {
                    s_sdUploadErr = String("SD non rilevata: ") + sdGetStatusText();
                    Serial.printf("[SD] Upload aborted: %s\n", s_sdUploadErr.c_str());
                    return;
                }
                if (audioIsPlaying() && audioGetSourceType() == AudioSourceType::SD_MP3) {
                    audioStop();
                    delay(50);
                }
                String path = sdSanitizePath(filename);
                if (path.length() <= 1) {
                    s_sdUploadErr = "Nome file non valido";
                    return;
                }
                Serial.printf("[SD] Upload start: %s\n", path.c_str());
                req->_tempFile = SD.open(path, FILE_WRITE);
                if (!req->_tempFile) {
                    s_sdUploadErr = "Impossibile aprire file su SD: " + path;
                    Serial.printf("[SD] %s\n", s_sdUploadErr.c_str());
                    return;
                }
                s_sdUploadOk = true;
            }
            if (s_sdUploadOk && req->_tempFile && len > 0) {
                size_t written = req->_tempFile.write(data, len);
                if (written != len) {
                    s_sdUploadOk = false;
                    s_sdUploadErr = "Errore scrittura su SD (spazio esaurito o disconnessa)";
                    Serial.printf("[SD] %s\n", s_sdUploadErr.c_str());
                }
            }
            if (final && req->_tempFile) {
                req->_tempFile.flush();
                req->_tempFile.close();
                Serial.printf("[SD] Upload finished: %s (%u bytes, ok=%d)\n", filename.c_str(), (unsigned)(index + len), (int)s_sdUploadOk);
            }
        }
    );

    // 8. Web Radios CRUD
    s_server.on("/api/radios", HTTP_GET, [](AsyncWebServerRequest* req) {
        JsonDocument doc;
        JsonArray arr = doc.to<JsonArray>();
        for (const auto& r : g_radios) {
            JsonObject obj = arr.add<JsonObject>();
            obj["id"]   = r.id;
            obj["name"] = r.name;
            obj["url"]  = r.url;
        }
        sendJson(req, 200, doc);
    });

    s_server.on("/api/radios", HTTP_POST, [](AsyncWebServerRequest* req) {
        if (g_radios.size() >= CC_MAX_RADIOS) {
            sendError(req, 400, "Max radios reached");
            return;
        }
        JsonDocument doc;
        if (!parseRequestJson(req, doc)) {
            sendError(req, 400, "Invalid JSON");
            return;
        }
        const char* url = doc["url"];
        if (!url || strlen(url) == 0) {
            sendError(req, 400, "Missing url");
            return;
        }
        RadioStation r;
        r.id = radiosNextId();
        strlcpy(r.name, doc["name"] | "Web Radio", CC_MAX_LABEL_LEN);
        strlcpy(r.url, url, CC_MAX_URL_LEN);
        g_radios.push_back(r);
        radiosSave();

        JsonDocument out;
        out["id"]   = r.id;
        out["name"] = r.name;
        out["url"]  = r.url;
        sendJson(req, 201, out);
    }, nullptr, handleJsonBody);

    // 9. Manual Player & Sleep Timer
    s_server.on("/api/player/play", HTTP_POST, [](AsyncWebServerRequest* req) {
        JsonDocument doc;
        if (!parseRequestJson(req, doc)) {
            sendError(req, 400, "Invalid JSON");
            return;
        }
        const char* source = doc["source"];
        if (!source || strlen(source) == 0) {
            sendError(req, 400, "Missing source");
            return;
        }
        AudioSourceType st = strToSourceType(doc["sourceType"] | "sd");
        uint8_t vol = doc["volume"] | audioGetVolume();
        uint16_t sleepMin = doc["sleepTimerMin"] | 0;
        playerStartManual(st, source, vol, sleepMin);
        sendOk(req, "Playback started");
    }, nullptr, handleJsonBody);

    s_server.on("/api/player/stop", HTTP_POST, [](AsyncWebServerRequest* req) {
        playerStopManual();
        sendOk(req, "Playback stopped");
    });

    s_server.on("/api/player/volume", HTTP_POST, [](AsyncWebServerRequest* req) {
        JsonDocument doc;
        if (!parseRequestJson(req, doc) || doc["volume"].isNull()) {
            sendError(req, 400, "Missing volume");
            return;
        }
        audioSetVolume(doc["volume"].as<uint8_t>());
        sendOk(req, "Volume updated");
    }, nullptr, handleJsonBody);

    // 10. Time sync fallback & Timezones list
    s_server.on("/api/time", HTTP_POST, [](AsyncWebServerRequest* req) {
        JsonDocument doc;
        if (!parseRequestJson(req, doc) || doc["epoch"].isNull()) {
            sendError(req, 400, "Missing epoch");
            return;
        }
        int64_t epoch = doc["epoch"].as<int64_t>();
        if (timeSetEpoch(epoch)) {
            sendOk(req, "Time synchronized");
        } else {
            sendError(req, 400, "Invalid epoch");
        }
    }, nullptr, handleJsonBody);

    s_server.on("/api/timezones", HTTP_GET, [](AsyncWebServerRequest* req) {
        if (LittleFS.exists("/tz.json")) {
            req->send(LittleFS, "/tz.json", "application/json");
        } else {
            sendError(req, 404, "tz.json not found");
        }
    });

    // 11. System control
    s_server.on("/api/system/ble-mode", HTTP_POST, [](AsyncWebServerRequest* req) {
        g_settings.forceBle = true;
        settingsSave();
        sendOk(req, "Rebooting into BLE mode");
        s_pendingReboot = true;
        s_rebootAtMs = millis() + 600;
    });

    s_server.on("/api/system/reboot", HTTP_POST, [](AsyncWebServerRequest* req) {
        sendOk(req, "Rebooting");
        s_pendingReboot = true;
        s_rebootAtMs = millis() + 600;
    });

    // 11. OTA endpoint
    otaRegisterRoutes(s_server);

    // 12. Dynamic ID routes (/api/alarms/{id} and /api/radios/{id}) + OPTIONS
    s_server.onNotFound([](AsyncWebServerRequest* req) {
        if (req->method() == HTTP_OPTIONS) {
            req->send(204);
            return;
        }

        uint32_t id = 0;
        if (extractTrailingId(req->url(), "/api/alarms/", id)) {
            if (req->method() == HTTP_DELETE) {
                for (auto it = g_alarms.begin(); it != g_alarms.end(); ++it) {
                    if (it->id == id) {
                        g_alarms.erase(it);
                        alarmsSave();
                        sendOk(req, "Alarm deleted");
                        return;
                    }
                }
                sendError(req, 404, "Alarm not found");
                return;
            }
        }

        if (extractTrailingId(req->url(), "/api/radios/", id)) {
            if (req->method() == HTTP_DELETE) {
                for (auto it = g_radios.begin(); it != g_radios.end(); ++it) {
                    if (it->id == id) {
                        g_radios.erase(it);
                        radiosSave();
                        sendOk(req, "Radio deleted");
                        return;
                    }
                }
                sendError(req, 404, "Radio not found");
                return;
            }
        }

        sendError(req, 404, "Not found");
    });

    // Dynamic PUT /api/alarms/{id} (no regex dependency)
    s_server.addHandler(new AlarmPutHandler());

    s_server.begin();
    Serial.println("[API] HTTP REST server started on port 80");
}

void apiLoop() {
    otaLoop();
    if (s_pendingReboot && millis() >= s_rebootAtMs) {
        ESP.restart();
    }
}
