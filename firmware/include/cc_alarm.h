#pragma once

#include "cc_types.h"

void alarmInit();
void alarmLoop();

void alarmStop();
void alarmSnooze();
AlarmRunState alarmGetState();
const AlarmItem* alarmGetActive();
uint32_t alarmSnoozeRemainingSec();

void playerStartManual(AudioSourceType type, const char* source, uint8_t volume, uint16_t sleepTimerMin);
void playerStopManual();
uint32_t playerSleepTimerRemainingSec();
