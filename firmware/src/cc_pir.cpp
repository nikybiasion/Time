#include "cc_pir.h"
#include "cc_pin.h"
#include <Arduino.h>

static volatile bool s_pirTriggered = false;
static bool s_pirArmed = false;
static uint32_t s_lastConsumeMs = 0;

static void IRAM_ATTR onPirMotionISR() {
    s_pirTriggered = true;
}

void pirInit() {
    pinMode(PIRPIN, INPUT_PULLDOWN);
}

void pirArm() {
    if (s_pirArmed) return;
    s_pirTriggered = false;
    s_lastConsumeMs = millis();
    attachInterrupt(digitalPinToInterrupt(PIRPIN), onPirMotionISR, RISING);
    s_pirArmed = true;
    Serial.println("[PIR] Armed");
}

void pirDisarm() {
    if (!s_pirArmed) return;
    detachInterrupt(digitalPinToInterrupt(PIRPIN));
    s_pirArmed = false;
    s_pirTriggered = false;
    Serial.println("[PIR] Disarmed");
}

bool pirConsumeTrigger() {
    if (!s_pirArmed || !s_pirTriggered) return false;
    s_pirTriggered = false;
    uint32_t now = millis();
    if (now - s_lastConsumeMs < 1500) {
        return false; // software debounce
    }
    s_lastConsumeMs = now;
    Serial.println("[PIR] Motion detected!");
    return true;
}
