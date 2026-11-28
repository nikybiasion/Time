#include <Arduino.h>
#include "cc_storage.h"
#include "cc_display.h"
#include "cc_pir.h"
#include "cc_ble_prov.h"
#include "cc_wifi.h"
#include "cc_time.h"
#include "cc_sdcard.h"
#include "cc_audio.h"
#include "cc_alarm.h"
#include "cc_api.h"

void setup() {
    Serial.begin(115200);
    delay(200);
    Serial.printf("\n=== CoolClock v%s ===\n", CC_FW_VERSION);

    storageInit();
    displayInit();
    pirInit();

    bool needBle = g_settings.forceBle || (strlen(g_settings.wifiSSID) == 0);
    if (!needBle && !wifiInit()) {
        Serial.println("[MAIN] WiFi failed, falling back to BLE provisioning");
        needBle = true;
    }

    if (needBle) {
        startBleProvisioning();
        return;
    }

    // Normal WiFi mode (BLE is never initialized -> full RAM available for AudioI2S)
    sdInit();
    timeSetup();
    audioInit();
    alarmInit();
    apiInit();
}

void loop() {
    if (isBleProvisioningActive()) {
        bleProvisioningLoop();
        displayLoop();
        delay(20);
        return;
    }

    displayLoop();
    alarmLoop();
    apiLoop();
    vTaskDelay(pdMS_TO_TICKS(10));
}
