#include <DHT.h>

#define DHTPIN 15
#define DHTTYPE DHT22

#define MQ_PIN 34
#define DOOR_SENSOR 4

#define GREEN_LED 2
#define BUZZER 18

DHT dht(DHTPIN, DHTTYPE);

unsigned long doorOpenTime = 0;
bool doorWasOpen = false;

void setup() {

  Serial.begin(115200);

  dht.begin();

  pinMode(DOOR_SENSOR, INPUT_PULLUP);

  pinMode(GREEN_LED, OUTPUT);
  pinMode(BUZZER, OUTPUT);

  digitalWrite(GREEN_LED, LOW);
  digitalWrite(BUZZER, LOW);

  Serial.println("MEDI TRACK AI STARTED");
}

void loop() {

  float temp = dht.readTemperature();
  float hum = dht.readHumidity();
  int gasValue = analogRead(MQ_PIN);

  bool doorOpen = digitalRead(DOOR_SENSOR);

  Serial.println("================================");
  Serial.print("Temperature: ");
  Serial.print(temp);
  Serial.println(" C");

  Serial.print("Humidity: ");
  Serial.print(hum);
  Serial.println(" %");

  Serial.print("Gas Level: ");
  Serial.println(gasValue);

  if (doorOpen) {

    Serial.println("Door Status: OPEN");

    if (!doorWasOpen) {
      doorOpenTime = millis();
      doorWasOpen = true;
    }

    unsigned long elapsed = millis() - doorOpenTime;

    if (elapsed < 10000) {

      digitalWrite(GREEN_LED, HIGH);
      digitalWrite(BUZZER, LOW);

      Serial.print("Open Time: ");
      Serial.print(elapsed / 1000);
      Serial.println(" sec");
    }
    else {

      digitalWrite(GREEN_LED, LOW);
      digitalWrite(BUZZER, HIGH);

      Serial.println("ALARM: Door Open More Than 10 Seconds");
    }

  } else {

    Serial.println("Door Status: CLOSED");

    digitalWrite(GREEN_LED, LOW);
    digitalWrite(BUZZER, LOW);

    doorWasOpen = false;
  }

  Serial.println("================================");
  delay(1000);
}
