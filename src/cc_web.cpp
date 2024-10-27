#include "ESPAsyncWebServer.h"
#include "SPIFFS.h"
#include "ElegantOTA.h"
#include "cc_settings.h"
#include "cc_web.h"

AsyncWebServer server(80);
String statusMessage="";

String processor(const String &var)
{
    Serial.println(var);
    if (var == "STATUS"){
        String status=statusMessage;
        statusMessage="";
        return status;
    }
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

  server.on("/", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/index.html", "text/html",false,processor);});
  server.on("/style.css", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/style.css", "text/css"); });
  server.on("/jquery.js", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/jquery.js", "text/javascript"); });
  server.on("/utils.js", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/utils.js", "text/javascript"); });
  server.on("/tz.json", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/tz.json", "text/json"); });
  server.on("/gettimezone", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(200, "text/text", String(cc_settings.timeZone)); });
  server.on("/wifiMode", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(200, "text/text", String(cc_settings.wifiMode)); });
  server.on("/wifiSSID", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(200, "text/text", String(cc_settings.wifiSSID)); });
  server.on("/wifiPASS", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(200, "text/text", String(cc_settings.wifiPASS)); });
  server.on("/set", HTTP_GET, [](AsyncWebServerRequest *request)
            {

    int args = request->args();
    for(int i=0;i<args;i++){
      Serial.printf("ARG[%s]: %s\n", request->argName(i).c_str(), request->arg(i).c_str());
    }

    if (request->getParam("tzselect")->value() != "") {
      request->getParam("tzselect")->value().toCharArray(cc_settings.timeZone,MAX_TZ_STR);
    }
    if (request->getParam("wifiSSID")->value() != "") {
      request->getParam("wifiSSID")->value().toCharArray(cc_settings.wifiSSID,MAX_WIFI_STR);
    } 
    if (request->getParam("wifiPASS")->value() != "") {
      request->getParam("wifiPASS")->value().toCharArray(cc_settings.wifiPASS,MAX_WIFI_STR);
    } 
    if (request->getParam("wifiMode")->value() != "") {
      cc_settings.wifiMode=request->getParam("wifiMode")->value().toInt();
    } 

    cc_settings.save();
    statusMessage="Settings saved";
    request->redirect("/");});

  server.begin();
}