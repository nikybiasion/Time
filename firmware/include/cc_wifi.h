#pragma once

#include <Arduino.h>

bool wifiInit();
bool wifiIsConnected();
String wifiGetIp();
int wifiGetRssi();
