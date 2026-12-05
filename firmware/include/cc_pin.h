#pragma once

// SD Card (VSPI)
#define SD_MOSI 23
#define SD_MISO 19
#define SD_SLCK 18
#define SD_CS   5

// I2S Amplifier (MAX98357A)
#define I2S_DOUT 25
#define I2S_LRC  32
#define I2S_BLCK 27
#define I2S_SD   33 // Shutdown pin (HIGH = active, LOW = muted/off)

// TM1637 4-digit Display
#define CLK 17
#define DIO 16

// PIR Motion Sensor
#define PIRPIN 26
