#include "Preferences.h"
#include "cc_wifi.h"

#define RW_MODE false
#define RO_MODE true
#define MAX_TZ_STR 45

extern bool alarmEnabled;
extern bool alarmTriggered;
extern bool alarmPlaying;

struct cc_SettingStruct
{
    uint8_t wifiMode;
    char wifiSSID[MAX_WIFI_STR];
    char wifiPASS[MAX_WIFI_STR];
    char timeZone[MAX_TZ_STR];
    char tzCode[MAX_TZ_STR];
    // bool daylight;
    uint8_t version;

    void setup();
    void load();
    void save();
    void defaults();
    bool SanityCheck();
};

extern cc_SettingStruct cc_settings;
