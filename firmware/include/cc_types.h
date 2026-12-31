#pragma once

#include <Arduino.h>
#include <stdint.h>

#ifndef CC_FW_VERSION
#define CC_FW_VERSION "2.0.0"
#endif

constexpr size_t CC_MAX_SSID_LEN     = 33;
constexpr size_t CC_MAX_PASS_LEN     = 65;
constexpr size_t CC_MAX_TZ_LEN       = 48;
constexpr size_t CC_MAX_LABEL_LEN    = 40;
constexpr size_t CC_MAX_PATH_LEN     = 96;
constexpr size_t CC_MAX_URL_LEN      = 160;
constexpr size_t CC_MAX_DATE_LEN     = 11; // YYYY-MM-DD
constexpr size_t CC_MAX_ALARMS       = 16;
constexpr size_t CC_MAX_RADIOS       = 16;

enum class PirMode : uint8_t {
    DEFAULT_MODE = 0, // Only used on per-alarm override
    STOP         = 1,
    SNOOZE       = 2
};

enum class AudioSourceType : uint8_t {
    SD_MP3    = 0,
    WEB_RADIO = 1
};

enum class AlarmRunState : uint8_t {
    IDLE    = 0,
    RINGING = 1,
    SNOOZED = 2
};

enum class DisplayMode : uint8_t {
    CLOCK   = 0,
    BLE     = 1,
    OTA     = 2,
    ALARM   = 3,
    SNOOZE  = 4
};

struct DeviceSettings {
    char wifiSSID[CC_MAX_SSID_LEN]  = "";
    char wifiPASS[CC_MAX_PASS_LEN]  = "";
    char timeZone[CC_MAX_TZ_LEN]    = "Europe/Rome";
    char tzCode[CC_MAX_TZ_LEN]      = "CET-1CEST,M3.5.0,M10.5.0/3";
    PirMode defaultPirMode          = PirMode::SNOOZE;
    uint8_t snoozeMinutes           = 5;
    uint8_t autoStopMinutes         = 15;
    uint8_t defaultVolume           = 10; // 0..21
    uint8_t displayBrightness       = 3;  // 0..7
    bool blinkColon                 = false;
    bool forceBle                   = false;
};

struct AlarmItem {
    uint32_t id                      = 0;
    uint8_t hour                     = 7;
    uint8_t minute                   = 0;
    uint8_t daysMask                 = 0;  // bit 0=Sun .. bit 6=Sat
    char date[CC_MAX_DATE_LEN]       = ""; // optional YYYY-MM-DD
    char skipDate[CC_MAX_DATE_LEN]   = ""; // optional YYYY-MM-DD to skip once
    char label[CC_MAX_LABEL_LEN]     = "";
    bool enabled                     = true;
    AudioSourceType sourceType       = AudioSourceType::SD_MP3;
    char sourcePath[CC_MAX_URL_LEN]  = "/alarm.mp3";
    char fallbackPath[CC_MAX_PATH_LEN] = "/alarm.mp3";
    uint8_t volume                   = 12; // 0..21
    uint8_t fadeInSec                = 15; // 0 = immediate
    PirMode pirMode                  = PirMode::DEFAULT_MODE;
};

struct RadioStation {
    uint32_t id                  = 0;
    char name[CC_MAX_LABEL_LEN]  = "";
    char url[CC_MAX_URL_LEN]     = "";
};

inline const char* pirModeToStr(PirMode m) {
    switch (m) {
        case PirMode::STOP:   return "stop";
        case PirMode::SNOOZE: return "snooze";
        default:              return "default";
    }
}

inline PirMode strToPirMode(const char* s, PirMode fallback = PirMode::DEFAULT_MODE) {
    if (!s) return fallback;
    if (strcmp(s, "stop") == 0)   return PirMode::STOP;
    if (strcmp(s, "snooze") == 0) return PirMode::SNOOZE;
    if (strcmp(s, "default") == 0) return PirMode::DEFAULT_MODE;
    return fallback;
}

inline const char* sourceTypeToStr(AudioSourceType t) {
    return (t == AudioSourceType::WEB_RADIO) ? "radio" : "sd";
}

inline AudioSourceType strToSourceType(const char* s) {
    if (s && strcmp(s, "radio") == 0) return AudioSourceType::WEB_RADIO;
    return AudioSourceType::SD_MP3;
}
