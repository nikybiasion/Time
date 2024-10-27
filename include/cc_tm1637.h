//#include "TM1637TinyDisplay.h"
#include "TM1637.h"

#define CLK  22 // The ESP32 pin GPIO22 connected to CLK
#define DIO  23 // The ESP32 pin GPIO23 connected to DIO


void displayTime();
void setupDisplay();