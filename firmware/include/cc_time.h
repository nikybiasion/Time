#pragma once

#include <stdint.h>
#include <time.h>

void timeSetup();
void timeApplyTimezone();
bool timeGetLocal(struct tm& out);
bool timeIsValid();
bool timeSetEpoch(int64_t epochSec);
