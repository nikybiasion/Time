#pragma once
// Stubbed AAC decoder to save Flash on ESP32 WROOM (MP3/WAV only build)
#include <stdint.h>

inline bool        AACDecoder_IsInit() { return false; }
inline bool        AACDecoder_AllocateBuffers() { return false; }
inline void        AACDecoder_FreeBuffers() {}
inline uint8_t     AACGetFormat() { return 0; }
inline uint8_t     AACGetParametricStereo() { return 0; }
inline uint8_t     AACGetSBR() { return 0; }
inline int         AACFindSyncWord(uint8_t*, int) { return -1; }
inline int         AACSetRawBlockParams(int, int, int) { return -1; }
inline int16_t     AACGetOutputSamps() { return 0; }
inline int         AACGetBitrate() { return 0; }
inline int         AACGetChannels() { return 0; }
inline int         AACGetSampRate() { return 0; }
inline int         AACGetBitsPerSample() { return 16; }
inline int         AACDecode(uint8_t*, int32_t*, short*) { return -1; }
inline const char* AACGetErrorMessage(int8_t) { return "AAC disabled"; }
