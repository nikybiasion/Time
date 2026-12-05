#include "cc_audio.h"
#include "cc_pin.h"
#include "cc_sdcard.h"
#include "cc_storage.h"
#include <Audio.h>
#include <SD.h>

static Audio* s_audio = nullptr;

enum class AudioCmdType : uint8_t {
    PLAY_SD,
    PLAY_URL,
    STOP,
    SET_VOLUME
};

struct AudioCmd {
    AudioCmdType type;
    char source[CC_MAX_URL_LEN];
    char fallback[CC_MAX_PATH_LEN];
    uint8_t volume;
    uint8_t fadeInSec;
    bool loop;
};

static QueueHandle_t s_cmdQueue = nullptr;
static SemaphoreHandle_t s_stateMutex = nullptr;

// Shared state protected by s_stateMutex
static bool s_isPlaying = false;
static uint8_t s_currentVol = 10;
static AudioSourceType s_sourceType = AudioSourceType::SD_MP3;
static char s_currentSource[CC_MAX_URL_LEN] = "";

// Task-local playback control
static bool s_wantPlaying = false;
static bool s_loopMode = false;
static char s_activePath[CC_MAX_URL_LEN] = "";
static char s_fallbackPath[CC_MAX_PATH_LEN] = "";
static bool s_usingFallback = false;
static bool s_fadeActive = false;
static uint8_t s_fadeTargetVol = 10;
static uint32_t s_fadeStartMs = 0;
static uint32_t s_fadeDurationMs = 0;
static uint8_t s_lastAppliedVol = 10;
static volatile bool s_eofFlag = false;
static volatile bool s_streamDropFlag = false;

// AudioI2S weak callbacks
void audio_eof_mp3(const char* info) {
    Serial.printf("[AUDIO] EOF MP3: %s\n", info ? info : "");
    s_eofFlag = true;
}

void audio_eof_stream(const char* info) {
    Serial.printf("[AUDIO] EOF Stream: %s\n", info ? info : "");
    s_streamDropFlag = true;
}

static void updateSharedState(bool playing, uint8_t vol, AudioSourceType st, const char* src) {
    if (s_stateMutex && xSemaphoreTake(s_stateMutex, pdMS_TO_TICKS(50)) == pdTRUE) {
        s_isPlaying = playing;
        s_currentVol = vol;
        s_sourceType = st;
        if (src) strlcpy(s_currentSource, src, sizeof(s_currentSource));
        xSemaphoreGive(s_stateMutex);
    }
}

static void ampSetEnabled(bool enabled) {
    digitalWrite(I2S_SD, enabled ? HIGH : LOW);
    if (!enabled && s_audio) {
        s_audio->setVolume(0);
    }
}

static bool startSdFile(const char* path) {
    if (!s_audio || !sdIsMounted() || !path || strlen(path) == 0) return false;
    String p = String(path);
    if (!p.startsWith("/")) p = "/" + p;
    if (!SD.exists(p)) {
        Serial.printf("[AUDIO] SD file not found: %s\n", p.c_str());
        return false;
    }
    Serial.printf("[AUDIO] Playing SD: %s (freeHeap=%u)\n", p.c_str(), (unsigned)ESP.getFreeHeap());
    return s_audio->connecttoFS(SD, p.c_str());
}

static void triggerFallback() {
    if (s_usingFallback || strlen(s_fallbackPath) == 0) {
        s_wantPlaying = false;
        ampSetEnabled(false);
        updateSharedState(false, s_lastAppliedVol, s_sourceType, "");
        return;
    }
    Serial.printf("[AUDIO] Radio failed, falling back to SD: %s\n", s_fallbackPath);
    s_usingFallback = true;
    strlcpy(s_activePath, s_fallbackPath, sizeof(s_activePath));
    if (startSdFile(s_fallbackPath)) {
        updateSharedState(true, s_lastAppliedVol, AudioSourceType::SD_MP3, s_fallbackPath);
    } else {
        s_wantPlaying = false;
        ampSetEnabled(false);
        updateSharedState(false, s_lastAppliedVol, AudioSourceType::SD_MP3, "");
    }
}

static void audioTask(void* param) {
    pinMode(I2S_SD, OUTPUT);
    digitalWrite(I2S_SD, LOW);

    s_audio = new Audio();
    s_audio->setBufsize(8192, 0);
    s_audio->setPinout(I2S_BLCK, I2S_LRC, I2S_DOUT);
    s_audio->forceMono(true);
    s_lastAppliedVol = g_settings.defaultVolume;
    ampSetEnabled(false);

    AudioCmd cmd;
    for (;;) {
        while (xQueueReceive(s_cmdQueue, &cmd, 0) == pdPASS) {
            if (cmd.type == AudioCmdType::STOP) {
                s_audio->stopSong();
                s_wantPlaying = false;
                s_fadeActive = false;
                s_eofFlag = false;
                s_streamDropFlag = false;
                ampSetEnabled(false);
                updateSharedState(false, s_lastAppliedVol, s_sourceType, "");
            } else if (cmd.type == AudioCmdType::SET_VOLUME) {
                uint8_t v = (cmd.volume > 21) ? 21 : cmd.volume;
                s_fadeActive = false;
                s_lastAppliedVol = v;
                if (s_wantPlaying) {
                    s_audio->setVolume(v);
                }
                updateSharedState(s_audio->isRunning(), v, s_sourceType, s_currentSource);
            } else if (cmd.type == AudioCmdType::PLAY_SD) {
                s_audio->stopSong();
                s_eofFlag = false;
                s_streamDropFlag = false;
                s_loopMode = cmd.loop;
                s_usingFallback = false;
                strlcpy(s_activePath, cmd.source, sizeof(s_activePath));
                s_fallbackPath[0] = '\0';

                ampSetEnabled(true);
                uint8_t targetVol = (cmd.volume > 21) ? 21 : cmd.volume;
                if (cmd.fadeInSec > 0 && targetVol > 1) {
                    s_fadeActive = true;
                    s_fadeTargetVol = targetVol;
                    s_fadeStartMs = millis();
                    s_fadeDurationMs = (uint32_t)cmd.fadeInSec * 1000UL;
                    s_lastAppliedVol = 1;
                    s_audio->setVolume(1);
                } else {
                    s_fadeActive = false;
                    s_lastAppliedVol = targetVol;
                    s_audio->setVolume(targetVol);
                }

                if (startSdFile(cmd.source)) {
                    s_wantPlaying = true;
                    updateSharedState(true, s_lastAppliedVol, AudioSourceType::SD_MP3, cmd.source);
                } else {
                    s_wantPlaying = false;
                    ampSetEnabled(false);
                    updateSharedState(false, s_lastAppliedVol, AudioSourceType::SD_MP3, "");
                }
            } else if (cmd.type == AudioCmdType::PLAY_URL) {
                s_audio->stopSong();
                s_eofFlag = false;
                s_streamDropFlag = false;
                s_loopMode = cmd.loop;
                s_usingFallback = false;
                strlcpy(s_activePath, cmd.source, sizeof(s_activePath));
                strlcpy(s_fallbackPath, cmd.fallback, sizeof(s_fallbackPath));

                ampSetEnabled(true);
                uint8_t targetVol = (cmd.volume > 21) ? 21 : cmd.volume;
                if (cmd.fadeInSec > 0 && targetVol > 1) {
                    s_fadeActive = true;
                    s_fadeTargetVol = targetVol;
                    s_fadeStartMs = millis();
                    s_fadeDurationMs = (uint32_t)cmd.fadeInSec * 1000UL;
                    s_lastAppliedVol = 1;
                    s_audio->setVolume(1);
                } else {
                    s_fadeActive = false;
                    s_lastAppliedVol = targetVol;
                    s_audio->setVolume(targetVol);
                }

                Serial.printf("[AUDIO] Connecting radio: %s (freeHeap=%u)\n", cmd.source, (unsigned)ESP.getFreeHeap());
                if (s_audio->connecttohost(cmd.source)) {
                    s_wantPlaying = true;
                    updateSharedState(true, s_lastAppliedVol, AudioSourceType::WEB_RADIO, cmd.source);
                } else {
                    s_wantPlaying = true;
                    triggerFallback();
                }
            }
        }

        // Handle fade-in progression
        if (s_fadeActive && s_wantPlaying) {
            uint32_t elapsed = millis() - s_fadeStartMs;
            if (elapsed >= s_fadeDurationMs) {
                s_fadeActive = false;
                if (s_lastAppliedVol != s_fadeTargetVol) {
                    s_lastAppliedVol = s_fadeTargetVol;
                    s_audio->setVolume(s_lastAppliedVol);
                    updateSharedState(true, s_lastAppliedVol, s_sourceType, s_activePath);
                }
            } else {
                uint8_t stepVol = 1 + (uint8_t)(((uint32_t)(s_fadeTargetVol - 1) * elapsed) / s_fadeDurationMs);
                if (stepVol != s_lastAppliedVol) {
                    s_lastAppliedVol = stepVol;
                    s_audio->setVolume(s_lastAppliedVol);
                    updateSharedState(true, s_lastAppliedVol, s_sourceType, s_activePath);
                }
            }
        }

        // Handle EOF / stream drop
        if (s_eofFlag) {
            s_eofFlag = false;
            if (s_wantPlaying && s_loopMode) {
                startSdFile(s_activePath);
            } else {
                s_wantPlaying = false;
                ampSetEnabled(false);
                updateSharedState(false, s_lastAppliedVol, s_sourceType, "");
            }
        }
        if (s_streamDropFlag) {
            s_streamDropFlag = false;
            if (s_wantPlaying) {
                triggerFallback();
            }
        }

        if (s_wantPlaying) {
            s_audio->loop();
            vTaskDelay(pdMS_TO_TICKS(1));
        } else {
            vTaskDelay(pdMS_TO_TICKS(20));
        }
    }
}

void audioInit() {
    s_cmdQueue = xQueueCreate(4, sizeof(AudioCmd));
    s_stateMutex = xSemaphoreCreateMutex();
    xTaskCreatePinnedToCore(
        audioTask,
        "cc_audio",
        6144,
        nullptr,
        2,
        nullptr,
        1
    );
}

void audioPlaySD(const char* path, uint8_t targetVol, uint8_t fadeInSec, bool loop) {
    if (!s_cmdQueue || !path) return;
    AudioCmd cmd{};
    cmd.type = AudioCmdType::PLAY_SD;
    strlcpy(cmd.source, path, sizeof(cmd.source));
    cmd.volume = targetVol;
    cmd.fadeInSec = fadeInSec;
    cmd.loop = loop;
    xQueueSend(s_cmdQueue, &cmd, pdMS_TO_TICKS(100));
}

void audioPlayUrl(const char* url, const char* fallbackSdPath, uint8_t targetVol, uint8_t fadeInSec, bool loopFallback) {
    if (!s_cmdQueue || !url) return;
    AudioCmd cmd{};
    cmd.type = AudioCmdType::PLAY_URL;
    strlcpy(cmd.source, url, sizeof(cmd.source));
    if (fallbackSdPath) strlcpy(cmd.fallback, fallbackSdPath, sizeof(cmd.fallback));
    cmd.volume = targetVol;
    cmd.fadeInSec = fadeInSec;
    cmd.loop = loopFallback;
    xQueueSend(s_cmdQueue, &cmd, pdMS_TO_TICKS(100));
}

void audioStop() {
    if (!s_cmdQueue) return;
    AudioCmd cmd{};
    cmd.type = AudioCmdType::STOP;
    xQueueSend(s_cmdQueue, &cmd, pdMS_TO_TICKS(100));
}

void audioSetVolume(uint8_t vol) {
    if (!s_cmdQueue) return;
    AudioCmd cmd{};
    cmd.type = AudioCmdType::SET_VOLUME;
    cmd.volume = vol;
    xQueueSend(s_cmdQueue, &cmd, pdMS_TO_TICKS(100));
}

bool audioIsPlaying() {
    bool res = false;
    if (s_stateMutex && xSemaphoreTake(s_stateMutex, pdMS_TO_TICKS(20)) == pdTRUE) {
        res = s_isPlaying;
        xSemaphoreGive(s_stateMutex);
    }
    return res;
}

uint8_t audioGetVolume() {
    uint8_t res = 10;
    if (s_stateMutex && xSemaphoreTake(s_stateMutex, pdMS_TO_TICKS(20)) == pdTRUE) {
        res = s_currentVol;
        xSemaphoreGive(s_stateMutex);
    }
    return res;
}

String audioGetCurrentSource() {
    String res;
    if (s_stateMutex && xSemaphoreTake(s_stateMutex, pdMS_TO_TICKS(20)) == pdTRUE) {
        res = String(s_currentSource);
        xSemaphoreGive(s_stateMutex);
    }
    return res;
}

AudioSourceType audioGetSourceType() {
    AudioSourceType res = AudioSourceType::SD_MP3;
    if (s_stateMutex && xSemaphoreTake(s_stateMutex, pdMS_TO_TICKS(20)) == pdTRUE) {
        res = s_sourceType;
        xSemaphoreGive(s_stateMutex);
    }
    return res;
}
