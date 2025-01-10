#include "cc_tm1637.h"
#include "cc_settings.h"

TM1637 display;
int prevMin = 0;

void setupDisplay()
{
    display.begin(CLK, DIO, 4);
    display.setBrightness(0);
    display.displayTwoInt(0,0,false);
}

void displayTime()
{
    struct tm timeinfo;
    if (getLocalTime(&timeinfo))
    {
        if (prevMin != timeinfo.tm_min)
        {
            prevMin = timeinfo.tm_min;
            display.displayTime(timeinfo.tm_hour,timeinfo.tm_min,true);
            Serial.println(&timeinfo, "%H:%M:%S");
        }
    }
}

void alarmDisplay()
{
    //uint8_t dot = 0x80;
   // display.displayRaw(&dot, 3);
}