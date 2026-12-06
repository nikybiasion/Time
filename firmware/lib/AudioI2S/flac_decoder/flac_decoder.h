#pragma once
// Stubbed FLAC decoder to save Flash on ESP32 WROOM (MP3/WAV only build)
#include <stdint.h>
#include <vector>

enum : uint8_t { FLACDECODER_INIT, FLACDECODER_READ_IN, FLACDECODER_WRITE_OUT };
enum : uint8_t { DECODE_FRAME, DECODE_SUBFRAMES, OUT_SAMPLES };
enum : int8_t  {
    FLAC_PARSE_OGG_DONE = 100,
    FLAC_DECODE_FRAMES_LOOP = 100,
    OGG_SYNC_FOUND = +2,
    GIVE_NEXT_LOOP = +1,
    ERR_FLAC_NONE = 0,
    ERR_FLAC_BLOCKSIZE_TOO_BIG = -1,
    ERR_FLAC_RESERVED_BLOCKSIZE_UNSUPPORTED = -2,
    ERR_FLAC_SYNC_CODE_NOT_FOUND = -3,
    ERR_FLAC_UNKNOWN_CHANNEL_ASSIGNMENT = -4,
    ERR_FLAC_RESERVED_CHANNEL_ASSIGNMENT = -5,
    ERR_FLAC_RESERVED_SUB_TYPE = -6,
    ERR_FLAC_PREORDER_TOO_BIG = -7,
    ERR_FLAC_RESERVED_RESIDUAL_CODING = -8,
    ERR_FLAC_WRONG_RICE_PARTITION_NR = -9,
    ERR_FLAC_BITS_PER_SAMPLE_TOO_BIG = -10,
    ERR_FLAC_BITS_PER_SAMPLE_UNKNOWN = -11,
    ERR_FLAC_DECODER_ASYNC = -12,
    ERR_FLAC_UNIMPLEMENTED = -13,
    ERR_FLAC_BITREADER_UNDERFLOW = -14,
    ERR_FLAC_OUTBUFFER_TOO_SMALL = -15
};

inline bool                  FLACDecoder_AllocateBuffers(void) { return false; }
inline void                  FLACDecoder_FreeBuffers() {}
inline void                  FLACDecoderReset() {}
inline void                  FLACSetRawBlockParams(uint8_t, uint32_t, uint8_t, uint32_t, uint32_t) {}
inline int8_t                FLACDecode(uint8_t*, int32_t*, int16_t*) { return ERR_FLAC_UNIMPLEMENTED; }
inline int32_t               FLACFindSyncWord(unsigned char*, int32_t) { return -1; }
inline uint32_t              FLACGetOutputSamps() { return 0; }
inline uint8_t               FLACGetBitsPerSample() { return 16; }
inline uint8_t               FLACGetChannels() { return 0; }
inline uint32_t              FLACGetSampRate() { return 0; }
inline uint32_t              FLACGetBitRate() { return 0; }
inline uint32_t              FLACGetAudioDataStart() { return 0; }
inline uint32_t              FLACGetAudioFileDuration() { return 0; }
inline char*                 FLACgetStreamTitle() { return nullptr; }
inline std::vector<uint32_t> FLACgetMetadataBlockPicture() { return {}; }
