#include "cc_sdcard.h"
#include "cc_pin.h"
#include <SPI.h>

static bool s_sdMounted = false;
static char s_sdStatus[64] = "Not initialized";

static const char* cardTypeName(uint8_t cardType) {
    switch (cardType) {
        case CARD_MMC:  return "MMC";
        case CARD_SD:   return "SDSC";
        case CARD_SDHC: return "SDHC";
        default:        return "UNKNOWN";
    }
}

bool sdInit() {
    SPI.begin(SD_SLCK, SD_MISO, SD_MOSI, SD_CS);

    // First attempt at conservative 4 MHz (reliable on jumper wires / long traces)
    bool ok = SD.begin(SD_CS, SPI, 4000000);
    if (!ok) {
        Serial.println("[SD] First mount failed, retrying...");
        SD.end();
        delay(150);
        ok = SD.begin(SD_CS);
    }

    if (!ok) {
        Serial.println("[SD] Card Mount Failed");
        s_sdMounted = false;
        strlcpy(s_sdStatus, "Mount failed (controlla cablaggio/FAT32)", sizeof(s_sdStatus));
        return false;
    }

    uint8_t cardType = SD.cardType();
    if (cardType == CARD_NONE) {
        Serial.println("[SD] No SD card attached");
        s_sdMounted = false;
        strlcpy(s_sdStatus, "Nessuna scheda inserita", sizeof(s_sdStatus));
        return false;
    }

    s_sdMounted = true;
    uint64_t sizeMB = SD.cardSize() / (1024ULL * 1024ULL);
    snprintf(s_sdStatus, sizeof(s_sdStatus), "%s (%llu MB)", cardTypeName(cardType), (unsigned long long)sizeMB);
    Serial.printf("[SD] Mounted: %s\n", s_sdStatus);
    return true;
}

bool sdRemount() {
    SD.end();
    s_sdMounted = false;
    delay(100);
    return sdInit();
}

bool sdIsMounted() {
    return s_sdMounted;
}

uint64_t sdCardSizeMB() {
    if (!s_sdMounted) return 0;
    return SD.cardSize() / (1024ULL * 1024ULL);
}

const char* sdGetStatusText() {
    return s_sdStatus;
}

String sdSanitizePath(const String& filename) {
    String clean = filename;
    clean.trim();
    clean.replace("..", "");
    int lastSlash = clean.lastIndexOf('/');
    if (lastSlash >= 0) {
        clean = clean.substring(lastSlash + 1);
    }
    // Replace FAT32 illegal characters
    const char* badChars = ":\\*?\"<>|";
    for (size_t i = 0; badChars[i] != '\0'; ++i) {
        clean.replace(String(badChars[i]), "_");
    }
    if (clean.length() > 80) {
        clean = clean.substring(clean.length() - 80);
    }
    if (clean.length() == 0) return "";
    return "/" + clean;
}

static void listDirRecursive(const char* dirname, uint8_t levels, JsonArray& outArray) {
    File root = SD.open(dirname);
    if (!root || !root.isDirectory()) return;

    File file = root.openNextFile();
    while (file) {
        if (file.isDirectory()) {
            String dirPath = String(file.path());
            if (levels > 0 && !dirPath.startsWith("/System Volume Information") && !dirPath.startsWith("/.")) {
                listDirRecursive(dirPath.c_str(), levels - 1, outArray);
            }
        } else {
            String path = String(file.path());
            String lower = path;
            lower.toLowerCase();
            if (lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".aac")) {
                if (!path.startsWith("/")) path = "/" + path;
                JsonObject obj = outArray.add<JsonObject>();
                obj["name"] = path;
                obj["size"] = (uint64_t)file.size();
            }
        }
        file.close();
        file = root.openNextFile();
    }
    root.close();
}

void sdListMp3Files(JsonArray& outArray) {
    if (!s_sdMounted) {
        if (!sdInit()) return;
    }
    listDirRecursive("/", 2, outArray);
    Serial.printf("[SD] Listed %u audio files\n", (unsigned)outArray.size());
}

bool sdDeleteFile(const String& filename) {
    if (!s_sdMounted) return false;
    String path = filename;
    path.trim();
    if (!path.startsWith("/")) path = "/" + path;
    if (path.indexOf("..") >= 0 || path.length() <= 1) return false;
    if (!SD.exists(path)) {
        path = sdSanitizePath(filename);
    }
    if (path.length() <= 1 || !SD.exists(path)) return false;
    return SD.remove(path);
}
