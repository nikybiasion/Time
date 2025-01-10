#include "ESPAsyncWebServer.h"
#include "SPIFFS.h"
#include "AsyncElegantOTA.h"
#include "cc_settings.h"
#include "cc_web.h"
#include "ESPmDNS.h"
#include <ArduinoJson.h>
#include "cc_time.h"

AsyncWebServer server(80);
String statusMessage = "";

String processor(const String &var)
{
  Serial.println(var);
  if (var == "STATUS")
  {
    String status = statusMessage;
    statusMessage = "";
    return status;
  }
  return String();
}

void onSetAlarm(AsyncWebServerRequest *request){
  if (request->method() == HTTP_POST) {
        DynamicJsonDocument json(512); // Dimensione del documento JSON (adatta alle tue esigenze)
        DeserializationError error = deserializeJson(json, request->arg("selectedDays"));

        if (error) {
            Serial.print(F("deserializeJson() failed: "));
            Serial.println(error.f_str());
            request->send(400, "application/json", "{\"success\": false, \"message\": \"Errore nel parsing dei giorni selezionati.\"}");
            return;
        }

        JsonArray selectedDays = json.as<JsonArray>();

        String alarmTime = request->arg("alarmTime");
        String alarmDate = request->arg("alarmDate");
        String alarmLabel = request->arg("alarmLabel");

        Serial.print("Orario: "); Serial.println(alarmTime);
        Serial.print("Data: "); Serial.println(alarmDate);
        Serial.print("Etichetta: "); Serial.println(alarmLabel);
        Serial.print("Giorni selezionati: ");
        for (JsonVariant value : selectedDays) {
          Serial.print(value.as<int>());
          Serial.print(" ");
        }
        Serial.println();

        // Qui implementare la logica per memorizzare la sveglia
        // (es. in EEPROM, SPIFFS, o su un RTC esterno)
        int colonIndex = alarmTime.indexOf(':');
        setAlarm(alarmTime.substring(0, colonIndex).toInt(),alarmTime.substring(colonIndex+1).toInt());

        request->send(200, "application/json", "{\"success\": true, \"message\": \"Sveglia impostata correttamente!\"}");
    } else {
        request->send(405, "application/json", "{\"success\": false, \"message\": \"Metodo non consentito (POST richiesto).\"}");
    }
}

void initWebServer()
{
  
  AsyncElegantOTA.begin(&server, "", "", SIMPLE_HTML, SIMPLE_HTML_SIZE, false);

  if (!SPIFFS.begin(true))
  {
    Serial.println("An Error has occurred while mounting SPIFFS");
    return;
  }

  if (MDNS.begin("CoolClock"))
  { // CoolClock.local/
    Serial.println("MDNS responder started");
  }
  MDNS.addService("http", "tcp", 80);

  server.on("/", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/index.html", "text/html", false, processor); });
  server.on("/style.css", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/style.css", "text/css"); });
  server.on("/jquery.js", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/jquery.js", "text/javascript"); });
  server.on("/utils.js", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/utils.js", "text/javascript"); });
  server.on("/alarm.js", HTTP_GET, [](AsyncWebServerRequest *request)
            { request->send(SPIFFS, "/alarm.js", "text/javascript"); });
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

    /*if (request->getParam("tzselect")->value() != "") {
      request->getParam("tzselect")->value().toCharArray(cc_settings.timeZone,MAX_TZ_STR);
    }*/
    if (request->getParam("timezone")->value() != "") {
      request->getParam("timezone")->value().toCharArray(cc_settings.timeZone,MAX_TZ_STR);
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
    request->redirect("/"); });
  server.on("/setalarm", HTTP_POST, onSetAlarm);

  server.begin();
}

void otaCheckReboot(){
  AsyncElegantOTA.loop();
}