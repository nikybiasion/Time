#include "cc_display.h"
#include "cc_pin.h"
#include "cc_storage.h"
#include "cc_time.h"
#include <TM1637.h>

static TM1637 s_display;
static DisplayMode s_mode = DisplayMode::CLOCK;
static uint32_t s_lastTickMs = 0;
static uint32_t s_snoozeBannerUntilMs = 0;
static bool s_colonOn = true;
static bool s_blinkOn = true;

// 7-segment raw patterns (gfedcba)
static constexpr uint8_t SEG_BLANK = 0x00;
static constexpr uint8_t SEG_b     = 0x7C;
static constexpr uint8_t SEG_L     = 0x38;
static constexpr uint8_t SEG_E     = 0x79;
static constexpr uint8_t SEG_O     = 0x3F;
static constexpr uint8_t SEG_t     = 0x78;
static constexpr uint8_t SEG_A     = 0x77;
static constexpr uint8_t SEG_S     = 0x6D;
static constexpr uint8_t SEG_n     = 0x54;
static constexpr uint8_t SEG_Z     = 0x5B;
static constexpr uint8_t SEG_DASH  = 0x40;

void displayInit() {
    s_display.begin(CLK, DIO, 4);
    s_display.setBrightness(g_settings.displayBrightness);
    uint8_t dashes[4] = {SEG_DASH, SEG_DASH, SEG_DASH, SEG_DASH};
    s_display.displayRaw(dashes, -1);
}

void displaySetBrightness(uint8_t level) {
    if (level > 7) level = 7;
    s_display.setBrightness(level);
}

void displaySetMode(DisplayMode mode) {
    s_mode = mode;
    s_lastTickMs = 0; // force immediate redraw
    if (mode == DisplayMode::BLE) {
        uint8_t segs[4] = {SEG_b, SEG_L, SEG_E, SEG_BLANK};
        s_display.displayRaw(segs, -1);
    } else if (mode == DisplayMode::OTA) {
        uint8_t segs[4] = {SEG_O, SEG_t, SEG_A, SEG_BLANK};
        s_display.displayRaw(segs, -1);
    }
}

void displayShowSnoozeBrief() {
    s_snoozeBannerUntilMs = millis() + 2500;
    uint8_t segs[4] = {SEG_S, SEG_n, SEG_Z, SEG_BLANK};
    s_display.displayRaw(segs, -1);
}

void displayLoop() {
    uint32_t now = millis();

    if (s_mode == DisplayMode::BLE || s_mode == DisplayMode::OTA) {
        return;
    }

    if (s_snoozeBannerUntilMs > 0) {
        if (now < s_snoozeBannerUntilMs) {
            return;
        }
        s_snoozeBannerUntilMs = 0;
        s_lastTickMs = 0;
    }

    uint32_t interval = (s_mode == DisplayMode::ALARM) ? 400 : 1000;
    if (now - s_lastTickMs < interval) return;
    s_lastTickMs = now;

    struct tm t;
    if (!timeGetLocal(t)) {
        uint8_t dashes[4] = {SEG_DASH, SEG_DASH, SEG_DASH, SEG_DASH};
        s_display.displayRaw(dashes, s_colonOn ? 1 : -1);
        s_colonOn = !s_colonOn;
        return;
    }

    if (s_mode == DisplayMode::ALARM) {
        s_blinkOn = !s_blinkOn;
        if (s_blinkOn) {
            s_display.displayTime(t.tm_hour, t.tm_min, true);
        } else {
            uint8_t blank[4] = {SEG_BLANK, SEG_BLANK, SEG_BLANK, SEG_BLANK};
            s_display.displayRaw(blank, -1);
        }
    } else {
        if (g_settings.blinkColon) {
            s_colonOn = !s_colonOn;
        } else {
            s_colonOn = true;
        }
        s_display.displayTime(t.tm_hour, t.tm_min, s_colonOn);
    }
}
