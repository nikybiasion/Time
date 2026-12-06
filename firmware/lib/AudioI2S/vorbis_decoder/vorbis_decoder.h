#pragma once
// Stubbed VORBIS decoder to save Flash on ESP32 WROOM (MP3/WAV only build)
#include <stdint.h>
#include <vector>

enum : int8_t  {
    VORBIS_CONTINUE = 110,
    VORBIS_PARSE_OGG_DONE = 100,
    ERR_VORBIS_NONE = 0,
    ERR_VORBIS_CHANNELS_OUT_OF_RANGE = -1,
    ERR_VORBIS_INVALID_SAMPLERATE = -2,
    ERR_VORBIS_EXTRA_CHANNELS_UNSUPPORTED = -3,
    ERR_VORBIS_DECODER_ASYNC = -4,
    ERR_VORBIS_OGG_SYNC_NOT_FOUND = -5,
    ERR_VORBIS_BAD_HEADER = -6,
    ERR_VORBIS_NOT_AUDIO = -7,
    ERR_VORBIS_BAD_PACKET = -8
};

inline bool                  VORBISDecoder_AllocateBuffers() { return false; }
inline void                  VORBISDecoder_FreeBuffers() {}
inline void                  VORBISDecoder_ClearBuffers() {}
inline int32_t               VORBISDecode(uint8_t*, int32_t*, int16_t*) { return ERR_VORBIS_NOT_AUDIO; }
inline int32_t               VORBISFindSyncWord(unsigned char*, int32_t) { return -1; }
inline uint8_t               VORBISGetChannels() { return 0; }
inline uint32_t              VORBISGetSampRate() { return 0; }
inline uint32_t              VORBISGetAudioDataStart() { return 0; }
inline uint8_t               VORBISGetBitsPerSample() { return 16; }
inline uint32_t              VORBISGetBitRate() { return 0; }
inline uint16_t              VORBISGetOutputSamps() { return 0; }
inline char*                 VORBISgetStreamTitle() { return nullptr; }
inline std::vector<uint32_t> VORBISgetMetadataBlockPicture() { return {}; }
