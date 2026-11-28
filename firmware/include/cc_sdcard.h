#pragma once

#include <Arduino.h>
#include <ArduinoJson.h>
#include <SD.h>

bool sdInit();
bool sdRemount();
bool sdIsMounted();
uint64_t sdCardSizeMB();
const char* sdGetStatusText();
void sdListMp3Files(JsonArray& outArray);
bool sdDeleteFile(const String& filename);
String sdSanitizePath(const String& filename);
