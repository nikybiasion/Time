#include "cc_ble_prov.h"
#include "cc_storage.h"
#include "cc_display.h"
#include <NimBLEDevice.h>

static const char* BLE_DEVICE_NAME  = "CoolClock-Setup";
static const char* SERVICE_UUID     = "4fafc201-1fb5-459e-8fcc-c5c9c331914b";
static const char* CHAR_SSID_UUID   = "4fafc201-1fb5-459e-8fcc-c5c9c3310001";
static const char* CHAR_PASS_UUID   = "4fafc201-1fb5-459e-8fcc-c5c9c3310002";
static const char* CHAR_TZ_UUID     = "4fafc201-1fb5-459e-8fcc-c5c9c3310003";
static const char* CHAR_APPLY_UUID  = "4fafc201-1fb5-459e-8fcc-c5c9c3310004";
static const char* CHAR_STATUS_UUID = "4fafc201-1fb5-459e-8fcc-c5c9c3310005";

static bool s_bleActive = false;
static bool s_pendingRestart = false;
static uint32_t s_restartAtMs = 0;
static NimBLECharacteristic* s_statusChar = nullptr;

static String s_stagedSsid;
static String s_stagedPass;
static String s_stagedTz;

static void setBleStatus(const char* msg) {
    if (s_statusChar) {
        s_statusChar->setValue(msg);
        s_statusChar->notify();
    }
    Serial.printf("[BLE] Status: %s\n", msg);
}

class ProvCharCallbacks : public NimBLECharacteristicCallbacks {
    void onWrite(NimBLECharacteristic* pChar) override {
        std::string uuid = pChar->getUUID().toString();
        std::string val  = pChar->getValue();

        if (uuid == CHAR_SSID_UUID) {
            s_stagedSsid = String(val.c_str());
            s_stagedSsid.trim();
            Serial.printf("[BLE] SSID received: %s\n", s_stagedSsid.c_str());
            setBleStatus("SSID_OK");
        } else if (uuid == CHAR_PASS_UUID) {
            s_stagedPass = String(val.c_str());
            Serial.println("[BLE] Password received");
            setBleStatus("PASS_OK");
        } else if (uuid == CHAR_TZ_UUID) {
            s_stagedTz = String(val.c_str());
            s_stagedTz.trim();
            Serial.printf("[BLE] Timezone received: %s\n", s_stagedTz.c_str());
            setBleStatus("TZ_OK");
        } else if (uuid == CHAR_APPLY_UUID) {
            if (val == "1") {
                if (s_stagedSsid.length() == 0) {
                    setBleStatus("ERR_NO_SSID");
                    return;
                }
                strlcpy(g_settings.wifiSSID, s_stagedSsid.c_str(), CC_MAX_SSID_LEN);
                strlcpy(g_settings.wifiPASS, s_stagedPass.c_str(), CC_MAX_PASS_LEN);
                if (s_stagedTz.length() > 0) {
                    strlcpy(g_settings.timeZone, s_stagedTz.c_str(), CC_MAX_TZ_LEN);
                }
                g_settings.forceBle = false;
                settingsSave();
                setBleStatus("SAVED_REBOOTING");
                s_pendingRestart = true;
                s_restartAtMs = millis() + 1200;
            }
        }
    }
};

static ProvCharCallbacks s_callbacks;

void startBleProvisioning() {
    Serial.println("[BLE] Starting BLE Provisioning mode...");
    displaySetMode(DisplayMode::BLE);

    s_stagedSsid = g_settings.wifiSSID;
    s_stagedPass = "";
    s_stagedTz   = g_settings.timeZone;

    NimBLEDevice::init(BLE_DEVICE_NAME);
    NimBLEDevice::setPower(ESP_PWR_LVL_P9);

    NimBLEServer* server = NimBLEDevice::createServer();
    NimBLEService* service = server->createService(SERVICE_UUID);

    auto* cSsid  = service->createCharacteristic(CHAR_SSID_UUID,  NIMBLE_PROPERTY::WRITE);
    auto* cPass  = service->createCharacteristic(CHAR_PASS_UUID,  NIMBLE_PROPERTY::WRITE);
    auto* cTz    = service->createCharacteristic(CHAR_TZ_UUID,    NIMBLE_PROPERTY::WRITE);
    auto* cApply = service->createCharacteristic(CHAR_APPLY_UUID, NIMBLE_PROPERTY::WRITE);
    s_statusChar = service->createCharacteristic(CHAR_STATUS_UUID, NIMBLE_PROPERTY::READ | NIMBLE_PROPERTY::NOTIFY);

    cSsid->setCallbacks(&s_callbacks);
    cPass->setCallbacks(&s_callbacks);
    cTz->setCallbacks(&s_callbacks);
    cApply->setCallbacks(&s_callbacks);
    s_statusChar->setValue("READY");

    service->start();

    NimBLEAdvertising* adv = NimBLEDevice::getAdvertising();
    adv->addServiceUUID(SERVICE_UUID);
    adv->setScanResponse(true);
    adv->start();

    s_bleActive = true;
    Serial.println("[BLE] Advertising as CoolClock-Setup");
}

bool isBleProvisioningActive() {
    return s_bleActive;
}

void bleProvisioningLoop() {
    if (s_pendingRestart && millis() >= s_restartAtMs) {
        Serial.println("[BLE] Restarting into WiFi mode...");
        ESP.restart();
    }
}
