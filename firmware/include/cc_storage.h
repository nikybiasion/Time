#pragma once

#include <vector>
#include "cc_types.h"

extern DeviceSettings g_settings;
extern std::vector<AlarmItem> g_alarms;
extern std::vector<RadioStation> g_radios;

bool storageInit();
void settingsLoad();
void settingsSave();
bool lookupTzCode(const char* tzName, char* outCode, size_t maxLen);

bool alarmsLoad();
bool alarmsSave();
uint32_t alarmsNextId();

bool radiosLoad();
bool radiosSave();
uint32_t radiosNextId();
