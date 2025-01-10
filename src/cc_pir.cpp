#include "cc_pir.h"
#include <esp32-hal-gpio.h>
#include <Arduino.h>
#include "cc_audio.h"
#include "cc_settings.h"

void unsetPIR(){
  detachInterrupt(PIRPIN);
}

void IRAM_ATTR detectsMovement() {
  /*digitalWrite(led, HIGH);
  startTimer = true;
  lastTrigger = millis();*/
  if (alarmEnabled){
    Serial.println("sà mos!");
    //audioStop();
    Serial.println("stoppà");
    alarmEnabled=false;
    //alarmPlaying=false;
    unsetPIR();
     Serial.println("cavà");
  }
}

void setPIR(){
    pinMode(PIRPIN,INPUT_PULLUP);
  // Set motionSensor pin as interrupt, assign interrupt function and set RISING mode
  attachInterrupt(digitalPinToInterrupt(PIRPIN), detectsMovement, RISING);

}
