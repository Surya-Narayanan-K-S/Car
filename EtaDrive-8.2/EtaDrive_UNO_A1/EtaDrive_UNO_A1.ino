// EtaDrive 4.0 for the small model. Use the UNO USB port at 115200.
// D13 / L lights while the UNO commands motor PWM. This is not wheel feedback.
// Starts stopped. Uses the supplied BLE app and ESP32 firmware, no automatic motor test.
// Test with the motor supply off first. Motor cut-off allows coasting.
// All directions require a valid front reading. Blind spots remain, especially behind.
// EtaDrive • Arduino UNO R3 (5 V, ATmega328P) • compile this sketch on the UNO.
// Classic L293D V1 motor shield with a 74HC595. Do not use with a V2 I2C shield.
// HC-SR04 VCC = UNO 5V, GND = UNO GND, TRIG = A2, ECHO = A3.
// WROOM GPIO17 (TX2) or S3 GPIO18 -> UNO A1 (RX), common GND. Leave UNO A0 open.
// Optional status return: D1/TX -> 2.2k -> junction -> ESP32 GPIO16. Junction -> 3.3k -> GND.
// Never connect D1 or A0 directly to the ESP32. D1 carries the USB monitor data too.
// The bundled SoftwareSerial library is the only include needed on the UNO.
#include <Arduino.h>
#include <SoftwareSerial.h>

// Keep the ESP TX wire detached during upload if the previous UNO sketch drives A1.
// A0 is the unused SoftwareSerial TX. USB Serial D1 is still the feedback output.
SoftwareSerial carLink(A1, A0);   // RX from ESP32, unused TX. 9600 baud.
const byte TRIG_PIN = A2, ECHO_PIN = A3;
const byte DRIVE_PWM = 250;       // duty setting, 0..255
const byte STOP_CM = 25, CLEAR_CM = 30;
static_assert(CLEAR_CM > STOP_CM, "Clear distance must be greater than stop distance");
const unsigned long LINK_TIMEOUT = 450, RANGE_TIMEOUT = 220;

// L293D motor shield V1. Each output has one PWM pin and two direction bits.
// M1, M2 = left. M3, M4 = right. Change an individual +1 to -1 for a reversed motor.
const int8_t POLARITY[] = {+1, +1, +1, +1};
const byte PWM_PINS[] = {11, 3, 6, 5};
const byte BIT_A[] = {2, 1, 5, 0};
const byte BIT_B[] = {3, 4, 7, 6};
const byte LATCH_PIN = 12, CLOCK_PIN = 4, DATA_PIN = 8, ENABLE_N = 7;

char received = '-', reportedRx = '?', reportedMotor = '?';
unsigned long frames = 0, faults = 0;
unsigned long rxBytes=0, lastByteAt=0, timeouts=0, overflows=0, badFrames=0;
bool echoBusy=false;
char wanted = 'S', actual = 'S';
bool linkUp = false, needStop = true, newFrame = false;
unsigned long lastRx = 0, lastReport = 0, lastRelease = 0;
bool coasting = false;
unsigned long lastPing = 0, lastReading = 0, echoUs = 0;
bool rangeOK = false, triggered = false;
byte goodSamples = 0;
byte phase = 0;
char letter = 0;
unsigned long frameStart = 0;

void setDirections(byte mask) {
  digitalWrite(LATCH_PIN, LOW);
  shiftOut(DATA_PIN, CLOCK_PIN, MSBFIRST, mask);
  digitalWrite(LATCH_PIN, HIGH);
}

void initShield() {
  digitalWrite(ENABLE_N, HIGH);
  pinMode(ENABLE_N, OUTPUT);
  pinMode(LATCH_PIN, OUTPUT);
  pinMode(CLOCK_PIN, OUTPUT);
  pinMode(DATA_PIN, OUTPUT);
  digitalWrite(CLOCK_PIN, LOW);
  for (byte i = 0; i < 4; ++i) {
    pinMode(PWM_PINS[i], OUTPUT);
    analogWrite(PWM_PINS[i], 0);
  }
  setDirections(0);
  digitalWrite(ENABLE_N, LOW);
}

// Left turn = left pair off. Right turn = right pair off. Off means coast.
byte sideDuty(char cmd, bool left) {
  if (cmd == 'F' || cmd == 'B' || (cmd == 'L' && !left) || (cmd == 'R' && left))
    return DRIVE_PWM;
  return 0;
}

void drive(char cmd) {
  if (cmd == actual) return;
  for (byte i = 0; i < 4; ++i) analogWrite(PWM_PINS[i], 0);
  setDirections(0);
  if (cmd == 'S') {
    lastRelease = millis();
    coasting = true;
  } else {
    byte mask = 0;
    for (byte i = 0; i < 4; ++i) {
      if (sideDuty(cmd, i < 2) == 0) continue;  // clear BOTH direction bits
      bool positive = cmd != 'B';
      if (POLARITY[i] < 0) positive = !positive;
      mask |= (1U << (positive ? BIT_A[i] : BIT_B[i]));
    }
    setDirections(mask);
    for (byte i = 0; i < 4; ++i) analogWrite(PWM_PINS[i], sideDuty(cmd, i < 2));
  }
  actual = cmd;
  digitalWrite(LED_BUILTIN, actual == 'S' ? LOW : HIGH);
  Serial.print(F("MOTOR COMMAND: "));
  Serial.println(actual);
}

void lockDrive() {
  wanted = 'S';
  needStop = true;          // A fresh stop frame must arrive before the next movement.
  drive('S');
}

void linkFault() {
  ++faults;
  received = '-';
  linkUp = false;
  phase = 0;
  lockDrive();
}

bool rangeFresh() {
  return rangeOK && millis() - lastReading <= RANGE_TIMEOUT;
}

bool frontClear() {
  return rangeFresh() && goodSamples >= 2;
}

void readFront() {
  // Prefer the quiet time immediately after a UART frame. The 25 ms bound
  // also keeps stop processing responsive if the sensor is unplugged.
  if (!rangeFresh()) {
    goodSamples = 0;
    if (actual != 'S' || wanted != 'S') lockDrive();
  }
  lastPing = millis();
  triggered = true;
  echoUs = 0;
  echoBusy = digitalRead(ECHO_PIN) == HIGH;
  if (!echoBusy) {
    digitalWrite(TRIG_PIN, LOW);
    delayMicroseconds(3);
    digitalWrite(TRIG_PIN, HIGH);
    delayMicroseconds(12);
    digitalWrite(TRIG_PIN, LOW);
    echoUs = pulseIn(ECHO_PIN, HIGH, 25000UL);
  }
  lastReading = millis();
  rangeOK = echoUs >= 2UL * 58 && echoUs <= 400UL * 58;
  // A single bad/near sample cuts PWM locally, even without a feedback wire.
  // Two consecutive far samples qualify the path. The band in between
  // preserves a clear path but cannot release a previously blocked path.
  if (!rangeOK || echoUs <= STOP_CM * 58UL) {
    goodSamples = 0;
  } else if (goodSamples < 2) {
    if (echoUs >= CLEAR_CM * 58UL) ++goodSamples;
    else goodSamples = 0;
  }
  if (!frontClear() && (actual != 'S' || wanted != 'S')) lockDrive();
}

void acceptFrame(char lower) {
  char cmd = char(lower - 'a' + 'A');
  received = cmd;
  ++frames;
  linkUp = true;
  lastRx = millis();
  newFrame = true;
  if (cmd == 'S') {
    drive('S');
    wanted = 'S';
    needStop = false;
    return;
  }
  // Never queue a direction received during a block for a later restart.
  if (!frontClear()) { lockDrive(); return; }
  if (needStop) return;
  // A change of direction requires a release first.
  if (wanted != 'S' && wanted != cmd) {
    lockDrive();
    return;
  }
  wanted = cmd;
}

void receiveCommands() {
  // Paired protocol: !ff, !bb, !ll, !rr or !ss followed by LF.
  // The duplicated lowercase letter prevents an old single-letter sketch
  // from treating these commands as movement.
  if (carLink.overflow()) {
    ++overflows;
    linkFault();
    while (carLink.available()) carLink.read();
    return;
  }
  if (phase && millis() - frameStart > 55) { ++badFrames; linkFault(); }
  for (byte count = 0; count < 32 && carLink.available(); ++count) {
    const char c = carLink.read();
    ++rxBytes; lastByteAt=millis();
    if (c == '!') {
      if (phase) { ++badFrames; linkFault(); }
      phase = 1;
      frameStart = millis();
    } else if (phase == 1 && c && strchr("fblrs", c)) {
      letter = c;
      phase = 2;
    } else if (phase == 2 && c == letter) {
      phase = 3;
    } else if (phase == 3 && c == '\n') {
      phase = 0;
      acceptFrame(letter);
    } else {
      ++badFrames;
      linkFault();
    }
  }
}

void checkLinkTimeout() {
  if (linkUp && millis() - lastRx >= LINK_TIMEOUT) {
    ++timeouts;
    linkFault();
    Serial.println(F("UART TIMEOUT - STOP"));
  }
}

void enforceLimits() {
  checkLinkTimeout();
  if (!linkUp || needStop || wanted == 'S') {
    drive('S');
    return;
  }
  if (!frontClear()) { lockDrive(); return; }
  if (coasting && millis() - lastRelease < 100) return;
  coasting = false;
  drive(wanted);
}

void printStatus() {
  // RX is the last valid TG2 command. OUT is what we applied to the driver.
  // A front lock disables all four PWM channels.
  const bool fresh = rangeFresh();
  Serial.print(linkUp ? F("UART ACTIVE") : F("UART WAITING"));
  Serial.print(F(" | RX=")); Serial.print(received);
  Serial.print(F(" | OUT=")); Serial.print(actual);
  Serial.print(F(" | LEFT=")); Serial.print(sideDuty(actual,true));
  Serial.print(F(" RIGHT=")); Serial.print(sideDuty(actual,false));
  Serial.print(F(" | FRONT="));
  if (fresh) {
    Serial.print(echoUs / 58.0f, 1);
    Serial.print(F("cm"));
  } else if (echoBusy) Serial.print(F("ECHO HIGH BEFORE TRIG"));
  else if (echoUs) Serial.print(F("ECHO OUT OF RANGE"));
  else Serial.print(F("NO ECHO"));
  Serial.print(F(" | "));
  if (!linkUp) {
    if(!rxBytes) Serial.print(F("NO BYTES ON A1"));
    else if(millis()-lastByteAt>=LINK_TIMEOUT) Serial.print(F("A1 SILENT"));
    else Serial.print(F("CHECK FRAME OR BAUD"));
  }
  else if (needStop) Serial.print(F("RELEASE AND RETRY"));
  else if (actual!='S') Serial.print(F("DRIVE SIGNAL"));
  else if (wanted!='S') Serial.print(F("COASTING"));
  else Serial.print(F("STOPPED"));
  if (!fresh) Serial.print(F(" | NO RANGE - LOCKED"));
  else if (echoUs<=STOP_CM*58UL) Serial.print(F(" | OBSTACLE - LOCKED"));
  else if (goodSamples<2) Serial.print(F(" | WAIT FOR CLEAR"));
  else Serial.print(F(" | RANGE CLEAR"));
  Serial.print(F(" | FRONT GUARD ON"));
  Serial.print(F(" | OK=")); Serial.print(frames);
  Serial.print(F(" ERR=")); Serial.print(faults);
  Serial.print(F(" BYTES=")); Serial.print(rxBytes);
  Serial.print(F(" TIMEOUTS=")); Serial.print(timeouts);
  Serial.print(F(" BAD=")); Serial.print(badFrames);
  Serial.print(F(" OVF=")); Serial.println(overflows);
  reportedRx = received;
  reportedMotor = actual;
}

// Fixed format for the ESP32-S3. USB monitor text shares D1 and is ignored by its parser.
// 0 no echo, 1 obstacle, 2 qualifying, 3 clear. Bit 2 requests release after a lock.
// Bit 3 reports a working command link. This feedback never authorizes movement.
unsigned long lastUpload = 0;
char sentMotor = '?', sentRx = '?';
void reportToPhone() {
  unsigned long now = millis();
  const bool changed = actual != sentMotor || received != sentRx;
  if (now-lastUpload < (changed ? 60UL : 200UL)) return;
  lastUpload = now;
  sentMotor = actual;
  sentRx = received;
  const bool fresh = rangeFresh();
  const unsigned mm = fresh ? (unsigned)((echoUs*10UL+29)/58) : 0;
  byte flags = !fresh ? 0 : echoUs <= STOP_CM*58UL ? 1 : goodSamples < 2 ? 2 : 3;
  if (needStop) flags |= 4;
  if (linkUp) flags |= 8;
  char line[32];
  int n = snprintf(line,sizeof(line),"ED2,%c,%c,%u,%u,%u,%u",received,actual,
      (unsigned)sideDuty(actual,true),(unsigned)sideDuty(actual,false),mm,(unsigned)flags);
  if (n < 1 || n >= int(sizeof(line))) return;
  uint8_t sum = 0;
  for (int i=0; i<n; i++) sum ^= (uint8_t)line[i];
  Serial.write('$');
  Serial.print(line);
  Serial.write('*');
  const char hex[]="0123456789ABCDEF";
  Serial.write(hex[sum>>4]); Serial.write(hex[sum&15]); Serial.write('\n');
}

void setup() {
  initShield();
  pinMode(LED_BUILTIN, OUTPUT);
  digitalWrite(LED_BUILTIN, LOW);
  pinMode(TRIG_PIN, OUTPUT);
  digitalWrite(TRIG_PIN, LOW);
  pinMode(ECHO_PIN, INPUT);
  Serial.begin(115200);
  carLink.begin(9600);
  pinMode(A1, INPUT);   // Disable SoftwareSerial's AVR RX pull-up.
  pinMode(A0, INPUT);   // Unused TX is left disconnected.
  Serial.println(F("EtaDrive 7 A1 RX | PWM 250 | FRONT GUARD ON | STOPPED"));
}

void loop() {
  checkLinkTimeout();
  receiveCommands();
  unsigned long age = millis() - lastPing;
  if (!triggered || (newFrame && age >= 70) || age >= 135) {
    readFront();
    checkLinkTimeout();
    receiveCommands();  // A stop could have arrived during the echo pulse.
  }
  newFrame = false;
  enforceLimits();
  reportToPhone();
  const bool changed = received != reportedRx || actual != reportedMotor;
  if (millis() - lastReport >= (changed ? 50UL : 500UL)) {
    lastReport = millis();
    printStatus();
  }
}
