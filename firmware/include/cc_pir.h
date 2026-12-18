#pragma once

#include <stdint.h>

void pirInit();
void pirLoop();
void pirArm();
void pirDisarm();
bool pirConsumeTrigger();
bool pirIsMotionActive();
int32_t pirLastMotionAgoSec();
