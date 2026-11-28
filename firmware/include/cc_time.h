#pragma once

#include <time.h>

void timeSetup();
void timeApplyTimezone();
bool timeGetLocal(struct tm& out);
bool timeIsValid();
