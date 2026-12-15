// BanZu card scanner: sends the card UID to the Java app and shows its answer.
#include <SPI.h>
#include <MFRC522.h>

const byte SS_PIN = 10;   // RC522 "SDA"
const byte RST_PIN = 9;
const byte GREEN_LED = 6;
const byte RED_LED = 5;
const byte BUZZER = 4;

const unsigned long BAUD = 9600;
const unsigned long LIGHT_MS = 1500;
const unsigned long BEEP_MS = 400;

MFRC522 reader(SS_PIN, RST_PIN);

void setup() {
  Serial.begin(BAUD);
  SPI.begin();
  reader.PCD_Init();
  pinMode(GREEN_LED, OUTPUT);
  pinMode(RED_LED, OUTPUT);
  pinMode(BUZZER, OUTPUT);
}

void loop() {
  readAnswer();
  if (reader.PICC_IsNewCardPresent()) {
    if (reader.PICC_ReadCardSerial()) {
      sendUid();
    } else {
      Serial.println("E");  // card seen but not read: the app asks for another tap
      showRed();
    }
    reader.PICC_HaltA();  // so one tap is only read once
  }
}

// Sends the UID as one line, e.g. 04A3B2C1
void sendUid() {
  for (byte i = 0; i < reader.uid.size; i++) {
    if (reader.uid.uidByte[i] < 0x10) {
      Serial.print('0');  // keep two characters per byte
    }
    Serial.print(reader.uid.uidByte[i], HEX);
  }
  Serial.println();
}

// G = allowed, R = refused. Anything else is ignored.
void readAnswer() {
  if (Serial.available() == 0) {
    return;
  }
  char answer = Serial.read();
  if (answer == 'G') {
    showGreen();
  } else if (answer == 'R') {
    showRed();
  }
}

void showGreen() {
  digitalWrite(GREEN_LED, HIGH);
  delay(LIGHT_MS);
  digitalWrite(GREEN_LED, LOW);
}

void showRed() {
  digitalWrite(RED_LED, HIGH);
  digitalWrite(BUZZER, HIGH);
  delay(BEEP_MS);
  digitalWrite(BUZZER, LOW);
  delay(LIGHT_MS - BEEP_MS);
  digitalWrite(RED_LED, LOW);
}
