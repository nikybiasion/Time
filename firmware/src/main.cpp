#include <Arduino.h>
#include <esp_bt.h>
#include <esp_heap_caps.h>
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

    // Release all Bluetooth controller memory (~64 KB internal DRAM) in WiFi-only mode
    Serial.printf("[MEM] Before BT release: free=%u, maxBlock=%u\n",
                  (unsigned)ESP.getFreeHeap(),
                  (unsigned)heap_caps_get_largest_free_block(MALLOC_CAP_INTERNAL));
    esp_bt_mem_release(ESP_BT_MODE_BTDM);
    Serial.printf("[MEM] After BT release:  free=%u, maxBlock=%u\n",
                  (unsigned)ESP.getFreeHeap(),
                  (unsigned)heap_caps_get_largest_free_block(MALLOC_CAP_INTERNAL));

    sdInit();
    timeSetup();
    audioInit();
    alarmInit();
    apiInit();

    Serial.printf("[MEM] Setup complete:    free=%u, maxBlock=%u\n",
                  (unsigned)ESP.getFreeHeap(),
                  (unsigned)heap_caps_get_largest_free_block(MALLOC_CAP_INTERNAL));
}

void loop() {
    if (isBleProvisioningActive()) {
        bleProvisioningLoop();
        displayLoop();
        delay(20);
        return;
    }

    displayLoop();
    pirLoop();
    alarmLoop();
    apiLoop();
    vTaskDelay(pdMS_TO_TICKS(10));
}
