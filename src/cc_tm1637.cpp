#include "cc_tm1637.h"

TM1637 display;
int prevMin=0;

void setupDisplay() {
  display.begin(CLK, DIO,4);
}

void displayTime(){
    struct tm timeinfo;
    if (getLocalTime(&timeinfo)){
        if (prevMin!=timeinfo.tm_min){
            prevMin=timeinfo.tm_min;
            display.displayTime(timeinfo.tm_hour,timeinfo.tm_min,false);
            Serial.println(&timeinfo, "%H:%M:%S");
        }
    }
}