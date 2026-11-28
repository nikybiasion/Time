#pragma once

#include <Arduino.h>
#include "cc_types.h"

void audioInit();
void audioPlaySD(const char* path, uint8_t targetVol, uint8_t fadeInSec, bool loop);
void audioPlayUrl(const char* url, const char* fallbackSdPath, uint8_t targetVol, uint8_t fadeInSec, bool loopFallback);
void audioStop();
void audioSetVolume(uint8_t vol);

bool audioIsPlaying();
uint8_t audioGetVolume();
String audioGetCurrentSource();
AudioSourceType audioGetSourceType();
