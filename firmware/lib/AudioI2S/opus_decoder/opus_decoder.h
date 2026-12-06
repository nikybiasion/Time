#pragma once
// Stubbed OPUS decoder to save Flash on ESP32 WROOM (MP3/WAV only build)
#include <stdint.h>
#include <vector>

enum : int8_t  {
    OPUS_END = 120,
    OPUS_CONTINUE = 110,
    OPUS_PARSE_OGG_DONE = 100,
    ERR_OPUS_NONE = 0,
    ERR_OPUS_CHANNELS_OUT_OF_RANGE = -1,
    ERR_OPUS_INVALID_SAMPLERATE = -2,
    ERR_OPUS_EXTRA_CHANNELS_UNSUPPORTED = -3,
    ERR_OPUS_DECODER_ASYNC = -4,
    ERR_OPUS_SILK_MODE_UNSUPPORTED = -5,
    ERR_OPUS_HYBRID_MODE_UNSUPPORTED = -6,
    ERR_OPUS_NARROW_BAND_UNSUPPORTED = -7,
    ERR_OPUS_WIDE_BAND_UNSUPPORTED = -8,
    ERR_OPUS_SUPER_WIDE_BAND_UNSUPPORTED = -9,
    ERR_OPUS_OGG_SYNC_NOT_FOUND = -10,
    ERR_OPUS_BUFFER_TOO_SMALL = -11,
    ERR_OPUS_CELT_BAD_ARG = -18,
    ERR_OPUS_CELT_INTERNAL_ERROR = -19,
    ERR_OPUS_CELT_UNIMPLEMENTED = -20,
    ERR_OPUS_CELT_ALLOC_FAIL = -21,
    ERR_OPUS_CELT_UNKNOWN_REQUEST = -22,
    ERR_OPUS_CELT_GET_MODE_REQUEST = -23,
    ERR_OPUS_CELT_CLEAR_REQUEST = -24,
    ERR_OPUS_CELT_SET_CHANNELS = -25,
    ERR_OPUS_CELT_END_BAND = -26,
    ERR_OPUS_CELT_START_BAND = -27,
    ERR_CELT_OPUS_INTERNAL_ERROR = -28
};

inline bool                  OPUSDecoder_AllocateBuffers() { return false; }
inline void                  OPUSDecoder_FreeBuffers() {}
inline void                  OPUSDecoder_ClearBuffers() {}
inline int32_t               OPUSDecode(uint8_t*, int32_t*, int16_t*) { return ERR_OPUS_CELT_UNIMPLEMENTED; }
inline int32_t               OPUSFindSyncWord(unsigned char*, int32_t) { return -1; }
inline uint8_t               OPUSGetChannels() { return 0; }
inline uint32_t              OPUSGetSampRate() { return 0; }
inline uint8_t               OPUSGetBitsPerSample() { return 16; }
inline uint32_t              OPUSGetBitRate() { return 0; }
inline uint16_t              OPUSGetOutputSamps() { return 0; }
inline uint32_t              OPUSGetAudioDataStart() { return 0; }
inline char*                 OPUSgetStreamTitle() { return nullptr; }
inline std::vector<uint32_t> OPUSgetMetadataBlockPicture() { return {}; }
