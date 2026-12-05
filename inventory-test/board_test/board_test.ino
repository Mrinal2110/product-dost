// Board test: joins WiFi, says hello to the inventory server every 5 s,
// prints the stock list in Serial Monitor (115200 baud).
#include <WiFi.h>
#include <HTTPClient.h>

const char* WIFI_NAME = "YOUR_WIFI_NAME";
const char* WIFI_PASS = "YOUR_WIFI_PASSWORD";
const char* SERVER    = "http://192.168.1.50:8000";  // your computer's IP

void setup() {
  Serial.begin(115200);
  delay(1000);
  WiFi.begin(WIFI_NAME, WIFI_PASS);
  Serial.print("Connecting to WiFi");
  while (WiFi.status() != WL_CONNECTED) { delay(500); Serial.print("."); }
  Serial.print("\nConnected, board IP: ");
  Serial.println(WiFi.localIP());
}

void loop() {
  HTTPClient http;
  http.begin(String(SERVER) + "/api/board");
  http.addHeader("Content-Type", "application/json");
  int code = http.POST("{\"message\":\"hello from ESP32\"}");
  if (code == 200) {
    Serial.println("Stock: " + http.getString());
  } else {
    Serial.printf("Server not reached (code %d). Check SERVER IP and that server.py is running.\n", code);
  }
  http.end();
  delay(5000);
}
