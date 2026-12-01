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

// Track last drawn clock state to avoid unnecessary bit-banging writes
static int8_t s_lastHour = -1;
static int8_t s_lastMin = -1;
static bool s_lastColon = false;
static bool s_forceRedraw = true;

// TM1637_RT digit indices (see TM1637.cpp seg[] and alpha_seg[])
static constexpr uint8_t DIG_BLANK = 16; // ' '
static constexpr uint8_t DIG_MINUS = 17; // '-'
static constexpr uint8_t DIG_0     = 0;  // '0' / 'O'
static constexpr uint8_t DIG_2     = 2;  // '2' / 'Z'
static constexpr uint8_t DIG_5     = 5;  // '5' / 'S'
static constexpr uint8_t DIG_A     = 10; // 'A'
static constexpr uint8_t DIG_b     = 11; // 'b'
static constexpr uint8_t DIG_E     = 14; // 'E'
static constexpr uint8_t DIG_L     = 24; // 'L' (alpha_seg[5])
static constexpr uint8_t DIG_n     = 26; // 'n' (alpha_seg[7])
static constexpr uint8_t DIG_t     = 32; // 't' (alpha_seg[13])

static void invalidateClockCache() {
    s_lastHour = -1;
    s_lastMin = -1;
    s_forceRedraw = true;
}

void displayInit() {
    s_display.begin(CLK, DIO, 4);
    s_display.setBitDelay(20);
    s_display.setBrightness(g_settings.displayBrightness);
    uint8_t dashes[4] = {DIG_MINUS, DIG_MINUS, DIG_MINUS, DIG_MINUS};
    s_display.displayRaw(dashes, -1);
    invalidateClockCache();
}

void displaySetBrightness(uint8_t level) {
    if (level > 7) level = 7;
    s_display.setBrightness(level);
    invalidateClockCache();
}

void displaySetMode(DisplayMode mode) {
    s_mode = mode;
    s_lastTickMs = 0;
    invalidateClockCache();
    s_display.setBrightness(g_settings.displayBrightness);
    if (mode == DisplayMode::BLE) {
        uint8_t segs[4] = {DIG_BLANK, DIG_E, DIG_L, DIG_b}; // reversed order for 4-digit TM1637_RT
        s_display.displayRaw(segs, -1);
    } else if (mode == DisplayMode::OTA) {
        uint8_t segs[4] = {DIG_BLANK, DIG_A, DIG_t, DIG_0};
        s_display.displayRaw(segs, -1);
    }
}

void displayShowSnoozeBrief() {
    s_snoozeBannerUntilMs = millis() + 2500;
    invalidateClockCache();
    s_display.setBrightness(g_settings.displayBrightness);
    uint8_t segs[4] = {DIG_BLANK, DIG_2, DIG_n, DIG_5};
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
        invalidateClockCache();
    }

    uint32_t interval = (s_mode == DisplayMode::ALARM) ? 400 : 1000;
    if (!s_forceRedraw && (now - s_lastTickMs < interval)) return;
    s_lastTickMs = now;

    struct tm t;
    if (!timeGetLocal(t)) {
        uint8_t dashes[4] = {DIG_MINUS, DIG_MINUS, DIG_MINUS, DIG_MINUS};
        s_display.setBrightness(g_settings.displayBrightness);
        s_display.displayRaw(dashes, s_colonOn ? 2 : -1);
        s_colonOn = !s_colonOn;
        s_forceRedraw = false;
        return;
    }

    if (s_mode == DisplayMode::ALARM) {
        s_blinkOn = !s_blinkOn;
        s_display.setBrightness(g_settings.displayBrightness);
        if (s_blinkOn) {
            s_display.displayTime(t.tm_hour, t.tm_min, true);
        } else {
            uint8_t blank[4] = {DIG_BLANK, DIG_BLANK, DIG_BLANK, DIG_BLANK};
            s_display.displayRaw(blank, -1);
        }
        s_forceRedraw = false;
    } else {
        bool nextColon = g_settings.blinkColon ? !s_colonOn : true;
        if (s_forceRedraw || t.tm_hour != s_lastHour || t.tm_min != s_lastMin || nextColon != s_lastColon) {
            s_colonOn = nextColon;
            s_lastHour = (int8_t)t.tm_hour;
            s_lastMin = (int8_t)t.tm_min;
            s_lastColon = nextColon;
            s_forceRedraw = false;
            s_display.setBrightness(g_settings.displayBrightness);
            s_display.displayTime(t.tm_hour, t.tm_min, s_colonOn);
        }
    }
}
