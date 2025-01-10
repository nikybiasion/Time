#include "Audio.h"


void audioSetup();
void audioLoop();
void playAudio();
void stopAudio();

void audioInit();
bool audioConnecttohost(const char* host);
void audioStop();
bool audioConnecttoSD(const char* filename);