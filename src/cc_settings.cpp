#include "cc_settings.h"
#include "Preferences.h"

#include "cc_wifi.h"

struct cc_SettingStruct cc_settings;
Preferences cc_prefs;

void cc_SettingStruct::setup()
{
    cc_prefs.begin("cc_prefs", RO_MODE);
    bool tpInit = cc_prefs.isKey("nvsInit");
    if (tpInit == false)
    {

        cc_prefs.end();
        cc_prefs.begin("cc_prefs", RW_MODE);

        cc_prefs.putUInt("wifiMode", WIFI_MODE_AP);
        cc_prefs.putString("wifiSSID", WIFI_AP_SSID);
        cc_prefs.putString("wifiPASS", WIFI_AP_PWD);
        cc_prefs.putFloat("timeZone", 0);
        cc_prefs.putBool("daylight", 0);
        cc_prefs.putUInt("version",0);
        cc_prefs.putBool("nvsInit", true);
    }
    cc_prefs.end();
}

void cc_SettingStruct::load(){
    cc_prefs.begin("cc_prefs", RO_MODE);
    cc_settings.version=cc_prefs.getUInt("version");
    if (cc_settings.version<1){
        cc_settings.wifiMode=cc_prefs.getUInt("wifiMode");
        cc_prefs.getString("wifiSSID",cc_settings.wifiSSID,MAX_WIFI_STR);
        cc_prefs.getString("wifiPASS",cc_settings.wifiPASS,MAX_WIFI_STR);
        cc_settings.timeZone=cc_prefs.getInt("timeZone");
    }
}
