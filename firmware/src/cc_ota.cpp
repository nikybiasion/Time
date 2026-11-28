#include "cc_ota.h"
#include "cc_audio.h"
#include "cc_alarm.h"
#include "cc_display.h"
#include <Update.h>

static bool s_shouldReboot = false;
static uint32_t s_rebootAtMs = 0;
static bool s_otaError = false;
static String s_otaErrorMsg;

void otaRegisterRoutes(AsyncWebServer& server) {
    server.on(
        "/api/ota",
        HTTP_POST,
        [](AsyncWebServerRequest* request) {
            bool ok = !s_otaError && !Update.hasError();
            String json = ok
                ? "{\"ok\":true,\"message\":\"OTA complete, rebooting\"}"
                : ("{\"ok\":false,\"error\":\"" + s_otaErrorMsg + "\"}");
            AsyncWebServerResponse* res = request->beginResponse(ok ? 200 : 500, "application/json", json);
            res->addHeader("Connection", "close");
            request->send(res);
            if (ok) {
                s_shouldReboot = true;
                s_rebootAtMs = millis() + 800;
            } else {
                displaySetMode(DisplayMode::CLOCK);
            }
        },
        [](AsyncWebServerRequest* request, const String& filename, size_t index, uint8_t* data, size_t len, bool final) {
            if (index == 0) {
                s_otaError = false;
                s_otaErrorMsg = "";
                Serial.printf("[OTA] Update start: %s\n", filename.c_str());
                alarmStop();
                audioStop();
                displaySetMode(DisplayMode::OTA);

                if (!Update.begin(UPDATE_SIZE_UNKNOWN, U_FLASH)) {
                    s_otaError = true;
                    s_otaErrorMsg = Update.errorString();
                    Serial.printf("[OTA] begin failed: %s\n", s_otaErrorMsg.c_str());
                    return;
                }
            }
            if (!s_otaError && len > 0) {
                if (Update.write(data, len) != len) {
                    s_otaError = true;
                    s_otaErrorMsg = Update.errorString();
                    Serial.printf("[OTA] write failed: %s\n", s_otaErrorMsg.c_str());
                }
            }
            if (final) {
                if (!s_otaError) {
                    if (Update.end(true)) {
                        Serial.printf("[OTA] Update success: %u bytes\n", (unsigned)(index + len));
                    } else {
                        s_otaError = true;
                        s_otaErrorMsg = Update.errorString();
                        Serial.printf("[OTA] end failed: %s\n", s_otaErrorMsg.c_str());
                    }
                }
            }
        }
    );
}

void otaLoop() {
    if (s_shouldReboot && millis() >= s_rebootAtMs) {
        Serial.println("[OTA] Rebooting now...");
        ESP.restart();
    }
}
