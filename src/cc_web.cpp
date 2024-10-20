#include "ESPAsyncWebServer.h"
#include "SPIFFS.h"
#include "ElegantOTA.h"

AsyncWebServer server(80);

String processor(const String &var)
{
    Serial.println(var);
    if (var == "STATE")
        return "banane";
    return String();
}

void initWebServer()
{
    ElegantOTA.begin(&server);
    if (!SPIFFS.begin(true))
    {
        Serial.println("An Error has occurred while mounting SPIFFS");
        return;
    }
    // Route for root / web page

    server.on("/", HTTP_GET, [](AsyncWebServerRequest *request)
              { request->send(SPIFFS, "/index.html", String(), false, processor); });

    // Route to load style.css file
    server.on("/style.css", HTTP_GET, [](AsyncWebServerRequest *request)
              { request->send(SPIFFS, "/style.css", "text/css"); });

    server.on("/get", HTTP_GET, [](AsyncWebServerRequest *request)
              {
    float_t tz;
    int args = request->args();
for(int i=0;i<args;i++){
  Serial.printf("ARG[%s]: %s\n", request->argName(i).c_str(), request->arg(i).c_str());
}

    if (request->getParam("timezone")->value() != "") {
      tz = request->getParam("timezone")->value().toFloat();
    } 
    /*// GET input2 value on <ESP_IP>/get?input2=<inputMessage>
    if (request->getParam(PARAM_2)->value() != "") {
      inputMessage2 = request->getParam(PARAM_2)->value();
    } else {
      inputMessage2 = "none";
    }
    // GET input3 value on <ESP_IP>/get?input3=<inputMessage>
    if (request->getParam(PARAM_3)->value() != "") {
      inputMessage3 = request->getParam(PARAM_3)->value();
    } else {
      inputMessage3 = "none";
    }
    Serial.println(inputParam1 + ": " + inputMessage1);
    Serial.println(inputParam2 + ": " + inputMessage2);
    Serial.println(inputParam3 + ": " + inputMessage3);*/
    request->send(200, "text/html", "HTTP GET request sent to your ESP on input field (" + String(tz) + ") with value: " + "<br><a href=\"/\">Return to Home Page</a>"); });

    server.begin();
}