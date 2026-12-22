// EtaDrive 8.1 | Espressif Arduino core 3.3.7 | Huge APP partition
// Select ESP32S3 Dev Module for ETA-01 or ESP32 Dev Module for ETA-02.
// Use the matching Android app and the UNO A1 sketch. Keep shared keys private.
#include <Arduino.h>
#if !defined(CONFIG_IDF_TARGET_ESP32S3) && !defined(CONFIG_IDF_TARGET_ESP32)
#error "Select ESP32S3 Dev Module or ESP32 Dev Module"
#endif
#if defined(CONFIG_IDF_TARGET_ESP32) && defined(BOARD_HAS_PSRAM)
#error "Classic ESP32 requires WROOM with free GPIO16/17 and PSRAM disabled"
#endif
#ifdef ARDUINO
#include <esp_system.h>
#endif
#include <BLEDevice.h>
#include <BLEServer.h>
#include <BLE2902.h>
#include <Wire.h>
#include <esp_random.h>
#include <mbedtls/md.h>

#if defined(CONFIG_IDF_TARGET_ESP32S3)
const int BUZZER = 6; // Signal input on a 3.3 V compatible active buzzer module
const int STOP_BUTTON = 7, SDA_PIN = 8, SCL_PIN = 9;
const int SPEED_SENSOR = 12;
const int UART_TX = 18;  // S3 board pin marked 18 -> UNO A1. Common GND.
#else
const int BUZZER = 18; // Signal input on a 3.3 V compatible active buzzer module
const int STOP_BUTTON = 19, SDA_PIN = 21, SCL_PIN = 22;
const int SPEED_SENSOR = 5; // D5 encoder DO, 3.3 V only. Strapping pin at power-up.
const int UART_TX = 17;  // GPIO17, marked TX2 -> UNO A1. Common GND.
#endif
const uint32_t TX_PERIOD_MS = 100;
const uint32_t MAIN_TIMEOUT_MS = 350;
// Optional return via divider ONLY: Uno D1 TX -> 2.2k -> GPIO16 -> 3.3k -> GND.
// Hardware UART2 carries status only. A1 receives commands on the UNO.
const int RETURN_RX = 16;
const bool ENABLE_BUZZER = true, ENABLE_ENCODER = true;
const float WHEEL_DIAMETER_M = 0.065; // measure actual wheel
const int PULSES_PER_REV = 20; // count actual encoder slots


#if defined(CONFIG_IDF_TARGET_ESP32S3)
const char* DEVICE_NAME = "EtaDrive S3";
const char* SERVICE_ID = "0c2ab300-e543-4b54-9429-89d380fe6411";
#else
const char* DEVICE_NAME = "EtaDrive ESP32";
const char* SERVICE_ID = "0c2ab200-e543-4b54-9429-89d380fe6411";
#endif
const char* COMMAND_ID = "0c2ab101-e543-4b54-9429-89d380fe6411";
const char* REPORT_ID  = "0c2ab102-e543-4b54-9429-89d380fe6411";
// Matched to the supplied APK. Keep this prototype bundle private.
const char APP_KEY[] = "678b71cc6057cb4c7d0ab6ae7d639d27fe90b91a1ee8d6bd5b148d61c4a8159e";
const uint32_t COMMAND_MS = 450;
HardwareSerial motor(1);
HardwareSerial feedback(2);
BLECharacteristic* reportChar = nullptr;
bool connected = false, armed = false, oweStop = true, reAdvertise = false;
uint32_t disconnectedAt = 0, lastSequence = 0, lastReport = 0;
uint8_t nonce[8] = {};
char requested = 'S', output = 'S';
bool stopped = false, mpuOK = false;
volatile bool stopEdge = false;
float rpm = 0, speedKmh = 0;
uint32_t lastCommand = 0, lastSend = 0, lastIMU = 0, lastSpeed = 0, lastLog = 0;
uint32_t txCount=0, maxGap=0, loopTick=0, writeFaults=0;
bool loopStarted=false;
uint8_t mpu = 0x68;
int16_t motion[7] = {};  // accel XYZ, die temperature, gyro XYZ
bool imuStarted = false, buzzerOn = false;
bool sendExtra = false, nextMotion = true;


// With 20 slots, 1200 RPM means 400 rising edges per second.
// Reject a contaminated interval as a whole. Dividing noisy pulses down by
// accepting every nth pulse could create plausible-looking false motion.
constexpr uint32_t MAX_WHEEL_RPM = 1200;
constexpr uint32_t MIN_EDGE_US = 60000000UL / (PULSES_PER_REV * MAX_WHEEL_RPM);
enum { WAITING=0, MEASURED=1, NOISY=2, QUIET=3, COLLECTING=4, WHEEL_DISABLED=5 };
uint8_t quality = WAITING;
uint32_t rawCount = 0, sampleMs = 0, shortCount = 0, totalCount = 0;
bool hadReading = false;
volatile uint32_t pulses = 0, glitches = 0, previousUs = 0;
volatile bool haveEdge = false;
portMUX_TYPE mux = portMUX_INITIALIZER_UNLOCKED;

void IRAM_ATTR encoderISR() {
  const uint32_t now = micros();
  portENTER_CRITICAL_ISR(&mux);
  if (haveEdge && uint32_t(now-previousUs) < MIN_EDGE_US) glitches++;
  previousUs = now;
  haveEdge = true;
  pulses++;
  portEXIT_CRITICAL_ISR(&mux);
}

void IRAM_ATTR stopISR() {
  portENTER_CRITICAL_ISR(&mux);
  stopEdge = true;
  portEXIT_CRITICAL_ISR(&mux);
}

bool writeMPU(uint8_t reg, uint8_t val) {
  Wire.beginTransmission(mpu);
  Wire.write(reg); Wire.write(val);
  return Wire.endTransmission() == 0;
}

bool readMPUBytes(uint8_t reg, uint8_t len) {
  Wire.beginTransmission(mpu);
  Wire.write(reg);
  return Wire.endTransmission(false)==0 && Wire.requestFrom(mpu,len)==len;
}

bool wakeMPU() {
  for (uint8_t addr=0x68; addr<=0x69; ++addr) {
    mpu = addr;
    if (!readMPUBytes(0x75,1) || Wire.read()!=0x68) continue;
    // Clock on, DLPF 3, gyro +/-250 degrees/s, accel +/-2 g.
    if (writeMPU(0x6B,1) && writeMPU(0x1A,3) &&
        writeMPU(0x1B,0) && writeMPU(0x1C,0)) return true;
  }
  return false;
}

void readMPU() {
  if (!imuStarted) {
    imuStarted = wakeMPU();
    mpuOK = false;
    return;  // allow the gyro to settle before the first measurement
  }
  if (!readMPUBytes(0x3B,14)) { imuStarted=false; mpuOK=false; return; }
  bool any=false;
  for (uint8_t i=0;i<7;i++) {
    uint16_t hi=Wire.read();
    motion[i]=int16_t((hi<<8) | uint8_t(Wire.read()));
    if (motion[i]!=0) any=true;
  }
  mpuOK = any;
  if (!any) imuStarted=false;
}

void readSpeed() {
  if (!ENABLE_ENCODER) {quality=WHEEL_DISABLED; return;}
  uint32_t now=millis();
  if (now-lastSpeed < 500) return;
  portENTER_CRITICAL(&mux);
  const uint32_t n=pulses, bad=glitches;
  pulses=0; glitches=0;
  if (n==0) haveEdge=false;
  portEXIT_CRITICAL(&mux);
  rawCount=n;
  shortCount=bad;
  totalCount+=n;
  sampleMs=now-lastSpeed;
  lastSpeed=now;
  rpm=0; speedKmh=0;
  const float rate=n*60000.0f / (PULSES_PER_REV * float(sampleMs));
  if (bad || rate>MAX_WHEEL_RPM || sampleMs>1100) {
    quality=NOISY;
    hadReading=false;
  } else if (n==0) {
    quality=hadReading ? QUIET : WAITING;
  } else if (n<2) {
    quality=COLLECTING;
  } else {
    quality=MEASURED;
    hadReading=true;
    rpm=rate;
    speedKmh=rpm*PI*WHEEL_DIAMETER_M*0.06f;
  }
}

// Passive status stream from the Uno hardware TX at 115200. Commands always
// use their own 9600 baud wire. Corrupt lines and USB monitor text are ignored.
uint32_t lastUno=0;
bool seenUno=false;
uint8_t unoFlags=0, leftPWM=0, rightPWM=0;
uint16_t distanceMm=0;
char unoRx='-', unoOut='-';

void parseFeedback(char* line) {
  char* star=strchr(line,'*');
  if (!star || strlen(star)!=3 || strncmp(line,"ED2,",4)) return;
  uint8_t sum=0;
  for(char* q=line;q<star;q++) sum^=uint8_t(*q);
  const char* hex="0123456789ABCDEF";
  if(star[1]!=hex[sum>>4] || star[2]!=hex[sum&15]) return;
  *star=0;
  char rx, out, extra;
  unsigned left, right, mm, flags;
  if(sscanf(line,"ED2,%c,%c,%u,%u,%u,%u%c",&rx,&out,&left,&right,&mm,&flags,&extra)!=6) return;
  if(!rx || !out || !strchr("FBLRS-",rx) || !strchr("FBLRS",out) ||
     flags>15 || mm>4000 || left>255 || right>255 ||
     ((flags&3)==0 ? mm!=0 : mm<20)) return;
  leftPWM=left; rightPWM=right; unoRx=rx; unoOut=out;
  unoFlags=flags; distanceMm=mm; lastUno=millis(); seenUno=true;
}

void readFeedback() {
  static char line[40];
  static uint8_t pos=0;
  static bool active=false;
  for(int i=0;i<96 && feedback.available();i++) {
    int value=feedback.read();
    if(value<0) break;
    char c=char(value);
    if(c=='$') {pos=0; active=true; continue;}
    if(!active || c=='\r') continue;
    if(c=='\n') {line[pos]=0; parseFeedback(line); active=false; continue;}
    if(pos>=sizeof(line)-1 || c<32 || c>126) {active=false;continue;}
    line[pos++]=c;
  }
}
bool unoFresh() {return seenUno && millis()-lastUno < 650;}

// All fields shared between BLE and loop are guarded by mux.
// A stopped state needs a fresh signed S before accepting any direction.
void lockLocked() {
  requested = 'S';
  armed = false;
  oweStop = true;
}

class LinkEvents : public BLEServerCallbacks {
  void onConnect(BLEServer*) override {
    uint8_t fresh[8];
    esp_fill_random(fresh, sizeof(fresh));
    portENTER_CRITICAL(&mux);
    memcpy(nonce, fresh, sizeof(fresh));
    lastSequence = 0;
    lockLocked();
    connected = true;
    reAdvertise = false;
    portEXIT_CRITICAL(&mux);
  }

  void onDisconnect(BLEServer*) override {
    uint32_t now = millis();
    portENTER_CRITICAL(&mux);
    lockLocked();
    connected = false;
    reAdvertise = true;
    disconnectedAt = now;
    portEXIT_CRITICAL(&mux);
  }
};

bool verifyPacket(const uint8_t* data, uint8_t* session) {
  uint8_t input[12], digest[32];
  memcpy(input, session, 8);
  memcpy(input + 8, data, 4);
  const auto* md = mbedtls_md_info_from_type(MBEDTLS_MD_SHA256);
  if (!md || mbedtls_md_hmac(md, (const uint8_t*)APP_KEY, sizeof(APP_KEY)-1,
                             input, sizeof(input), digest) != 0) return false;
  uint8_t mismatch = 0;
  for (int i = 0; i < 16; i++) mismatch |= digest[i] ^ data[4+i];
  return mismatch == 0;
}

class Commands : public BLECharacteristicCallbacks {
  void onWrite(BLECharacteristic* c) override {
    if (c->getLength() != 20) return;
    uint8_t packet[20], session[8];
    memcpy(packet, c->getData(), 20);
    portENTER_CRITICAL(&mux);
    memcpy(session, nonce, 8);
    portEXIT_CRITICAL(&mux);
    if (!verifyPacket(packet, session)) return;

    const char cmd = char(packet[0]);
    const uint32_t seq = packet[1] | (uint32_t(packet[2]) << 8) | (uint32_t(packet[3]) << 16);
    const bool down = digitalRead(STOP_BUTTON) == LOW;
    portENTER_CRITICAL(&mux);
    const uint32_t now = millis();
    if (connected && !memcmp(session, nonce, 8) && seq > lastSequence) {
      lastSequence = seq;
      if (down || stopEdge) stopped = true;
      if (cmd == 'X' || cmd == 'S') {
        lockLocked();
        if (cmd == 'X' && !down && !stopEdge) stopped = false;
        armed = !stopped;
      } else if (stopped || !armed || oweStop || !cmd || !strchr("FBLR", cmd) ||
                 (requested != 'S' && (cmd != requested || now-lastCommand >= COMMAND_MS))) {
        lockLocked();
      } else {
        requested = cmd;
        lastCommand = now;
      }
    }
    portEXIT_CRITICAL(&mux);
  }
};

// The UART worker is the sole owner of the motor port after setup.
// It continues sending STOP during BLE startup or a delayed sensor / USB operation.
void sendFrame(char command) {
  const uint8_t lower=uint8_t(command-'A'+'a');
  const uint8_t frame[]={ '!', lower, lower, '\n' };
  const size_t n=motor.write(frame,sizeof(frame));
  const uint32_t now=millis();
  portENTER_CRITICAL(&mux);
  if(n != sizeof(frame)) {
    ++writeFaults;
    lockLocked();
  } else {
    if(txCount && now-lastSend>maxGap) maxGap=now-lastSend;
    ++txCount;
    lastSend=now;
    output=command;
  }
  portEXIT_CRITICAL(&mux);
}

void updateDrive() {
  const bool down=digitalRead(STOP_BUTTON)==LOW;
  portENTER_CRITICAL(&mux);
  const uint32_t now=millis();
  if(stopEdge || down) stopped=true;
  stopEdge=false;
  if(!connected || stopped || !loopStarted || now-loopTick>=MAIN_TIMEOUT_MS ||
      (requested!='S' && (now-lastCommand>=COMMAND_MS || now-lastSend>=MAIN_TIMEOUT_MS)))
    lockLocked();
  const char cmd=oweStop ? 'S' : requested;
  oweStop=false;
  const bool writeNow=cmd!=output || now-lastSend>=TX_PERIOD_MS;
  const bool sound=ENABLE_BUZZER && (stopped || (cmd=='B' && now%800<120));
  buzzerOn=sound;
  portEXIT_CRITICAL(&mux);
  if(writeNow) sendFrame(cmd);
  if(ENABLE_BUZZER) digitalWrite(BUZZER,sound);
}

#ifdef ARDUINO
void motorWorker(void*) {
  for(;;) {
    updateDrive();
    vTaskDelay(pdMS_TO_TICKS(5) ? pdMS_TO_TICKS(5) : 1);
  }
}
#endif

void markLoop() {
  portENTER_CRITICAL(&mux);
  const uint32_t now=millis();
  if(loopStarted && now-loopTick>=MAIN_TIMEOUT_MS && !(oweStop && requested=='S')) lockLocked();
  loopTick=now;
  loopStarted=true;
  portEXIT_CRITICAL(&mux);
#ifndef ARDUINO
  updateDrive(); // Host test clock substitutes for the FreeRTOS task.
#endif
}

uint16_t scaled(float value, float factor) {
  float n = value * factor + 0.5f;
  return n > 65535 ? 65535 : uint16_t(n);
}

void put16(uint8_t* p, uint16_t val) { p[0]=val; p[1]=val>>8; }
void put32(uint8_t* p, uint32_t val) { put16(p,val); put16(p+2,val>>16); }

void details(bool imuPage) {
  uint8_t frame[20] = {};
  portENTER_CRITICAL(&mux);
  bool live=connected;
  portEXIT_CRITICAL(&mux);
  if (!live) return;
  if(imuPage) {
    frame[0]=0x32;
    frame[1]=mpuOK ? mpu : 0;
    if (mpuOK) for(int i=0;i<7;i++) put16(frame+2+i*2,uint16_t(motion[i]));
    put32(frame+16,totalCount);
  } else {
    frame[0]=0x33;
    if (unoFresh()) {
      frame[1]=0x80 | unoFlags;
      frame[2]=unoRx; frame[3]=unoOut;
      frame[4]=leftPWM; frame[5]=rightPWM;
      put16(frame+6,distanceMm);
      put16(frame+18,uint16_t(millis()-lastUno));
    }
    put32(frame+8,rawCount);
    put32(frame+12,shortCount);
    put16(frame+16,sampleMs>65535 ? 65535 : uint16_t(sampleMs));
  }
  reportChar->setValue(frame,sizeof(frame));
  reportChar->notify();
}

void telemetry() {
  uint8_t data[20] = {0x22};
  bool down = digitalRead(STOP_BUTTON) == LOW;
  portENTER_CRITICAL(&mux);
  bool live = connected, latched = stopped || stopEdge || down;
  bool ready = live && armed && !oweStop && !latched;
  memcpy(data + 8, nonce, 8);
  uint32_t seq = lastSequence;
  const uint32_t sent=txCount, gap=maxGap, writeErrors=writeFaults;
  const char current=output;
  const bool buzzing=buzzerOn;
  portEXIT_CRITICAL(&mux);
#if defined(CONFIG_IDF_TARGET_ESP32S3)
  data[1] = (latched ? 1 : 0) | (down ? 2 : 0) | (mpuOK ? 4 : 0) | (ready ? 8 : 0) | (buzzing ? 16 : 0);
#else
  // Flag 0x20 selects WROOM wiring hints in EtaDrive 7. EtaDrive 6.0 ignores it.
  data[1] = 0x20 | (latched ? 1 : 0) | (down ? 2 : 0) | (mpuOK ? 4 : 0) | (ready ? 8 : 0) | (buzzing ? 16 : 0);
#endif
  data[2] = current; data[3]=quality; data[19]=unoFresh() ? 1 : 0;
  uint16_t r = scaled(rpm, 10), v = scaled(speedKmh, 100);
  data[4] = r; data[5] = r >> 8;
  data[6] = v; data[7] = v >> 8;
  data[16] = seq; data[17] = seq >> 8; data[18] = seq >> 16;
  if (live) {
    reportChar->setValue(data, sizeof(data));
    reportChar->notify();
    sendExtra=true;
  }
  if (millis() - lastLog >= 1000) {
    lastLog = millis();
    Serial.printf("UP=%lus GPIO%d TX_COUNT=%lu MAX_GAP=%lums WRITE_ERR=%lu | ",
      (unsigned long)(millis()/1000), UART_TX, (unsigned long)sent,
      (unsigned long)gap, (unsigned long)writeErrors);
    Serial.printf("BLE: %s | TX: %c | %s | MPU6050: %s | Enc %lu pulses / %lu ms | ",
      live ? "CONNECTED" : "WAITING", current,
      latched ? "BUTTON_STOP" : (ready ? "READY" : "STOPPED"),
      mpuOK ? "OK" : "OFFLINE",(unsigned long)rawCount,(unsigned long)sampleMs);
    if(quality==MEASURED || quality==QUIET) Serial.printf("%.1f RPM | %.2f km/h",rpm,speedKmh);
    else Serial.print(quality==NOISY ? "CHECK ENCODER NOISE" : "WAITING FOR VALID PULSES");
    if (unoFresh()) Serial.printf(" | UNO: %c | Left %u Right %u | Echo mm: %u (0 = none)\n",
        unoOut,leftPWM,rightPWM,distanceMm);
    else Serial.println(" | UNO feedback unavailable");
  }
}

void startBLE() {
  BLEDevice::init(DEVICE_NAME);
  auto* server = BLEDevice::createServer();
  server->setCallbacks(new LinkEvents());
  auto* service = server->createService(SERVICE_ID);
  auto* control = service->createCharacteristic(COMMAND_ID, BLECharacteristic::PROPERTY_WRITE);
  control->setCallbacks(new Commands());
  reportChar = service->createCharacteristic(REPORT_ID, BLECharacteristic::PROPERTY_NOTIFY);
  reportChar->addDescriptor(new BLE2902());
  service->start();

  BLEAdvertisementData adv, extra;
  adv.setFlags(0x06);
  adv.setCompleteServices(BLEUUID(SERVICE_ID));
  extra.setName(DEVICE_NAME);
  auto* sender = BLEDevice::getAdvertising();
  sender->setAdvertisementData(adv);
  sender->setScanResponse(true);
  sender->setScanResponseData(extra);
  sender->start();
}

#ifdef ARDUINO

#include <WiFi.h>
#include <esp_now.h>
#include <esp_wifi.h>
namespace PairLink {
constexpr int id =
#ifdef CONFIG_IDF_TARGET_ESP32S3
1;
#else
2;
#endif
const char secret[]="272b7575e70e9ec997ba3f3a7482df283cd1aab8aa0932e382c34c2fc7560c41";
const uint8_t allMac[6]={255,255,255,255,255,255};
struct Message {uint32_t boot,seq; uint8_t data[20],tag[16];};
QueueHandle_t inbox;
Message other={},mine={};
uint32_t received=0,lastTx=0,origin=0;
bool active=false,track=false;
bool signFrame(const Message &p,uint8_t *digest){
 auto md=mbedtls_md_info_from_type(MBEDTLS_MD_SHA256);
 return md && !mbedtls_md_hmac(md,(const uint8_t*)secret,sizeof(secret)-1,(const uint8_t*)&p,28,digest);
}
void receive(const esp_now_recv_info_t*,const uint8_t* bytes,int len){
 if(len==sizeof(Message)) xQueueOverwrite(inbox,bytes);
}
void begin(){
 inbox=xQueueCreate(1,sizeof(Message));
 if(!inbox||!WiFi.mode(WIFI_STA)||esp_wifi_set_channel(6,WIFI_SECOND_CHAN_NONE)!=ESP_OK||esp_now_init()!=ESP_OK)return;
 esp_now_peer_info_t peer={}; memcpy(peer.peer_addr,allMac,6);peer.channel=6;peer.ifidx=WIFI_IF_STA;
 if(esp_now_add_peer(&peer)!=ESP_OK||esp_now_register_recv_cb(receive)!=ESP_OK)return;
 mine.boot=esp_random();active=true;
 Serial.println("V2V channel 6. Send C while stopped at start marker.");
}
void tick(){
 if(!active)return;
 uint32_t now=millis();
 Message p;uint8_t digest[32];
 if(xQueueReceive(inbox,&p,0)&&p.data[0]==0x40&&p.data[1]==3-id&&signFrame(p,digest)&&!memcmp(digest,p.tag,16)
 &&(p.boot==other.boot?p.seq>other.seq:(!other.seq||now-received>500))){
  other=p;received=now;
 }
 bool valid=unoFresh()&&(unoFlags&8);
 char dir=valid?unoOut:'?';
 if(Serial.available()&&Serial.read()=='C'&&dir=='S'&&!rawCount&&millis()>1100){
  origin=totalCount;track=true;Serial.println("Track zero set");
 }
 if(!valid||dir=='L'||dir=='R'||dir=='B'||quality==NOISY||quality==WHEEL_DISABLED)track=false;
 if(now-lastTx<100)return;
 lastTx=now;
 auto d=mine.data;d[0]=0x40;d[1]=id;d[2]=dir;
 portENTER_CRITICAL(&mux);
 bool stop=stopped||stopEdge;
 portEXIT_CRITICAL(&mux);
 d[3]=(valid?(unoFlags&3):0)|(stop?4:0)|(mpuOK?8:0)|(track?16:0)|((quality==MEASURED||(quality==QUIET&&dir=='S'))?32:0);
 put16(d+4,scaled(rpm,10));put16(d+6,scaled(speedKmh,100));
 for(int i=0;i<3;i++)put16(d+8+2*i,motion[i]);
 put16(d+14,valid?distanceMm:0);
 put16(d+16,min(65535u,(unsigned)((totalCount-origin)*PI*WHEEL_DIAMETER_M*1000/PULSES_PER_REV)));
 mine.seq++;
 if(signFrame(mine,digest)){memcpy(mine.tag,digest,16);esp_now_send(allMac,(uint8_t*)&mine,sizeof(mine));}
}
void notifyPhone(){
 static bool remote=false;
 remote=!remote;
 Message p=remote?other:mine;
 if(!p.seq)return;
 uint32_t age=remote?millis()-received:millis()-lastTx;
 if(age>=500)return;
 p.data[0]=remote?0x40:0x41;put16(p.data+18,age);
 reportChar->setValue(p.data,20);reportChar->notify();
}
}

#endif
void setup() {
  Serial.begin(115200);
  motor.begin(9600, SERIAL_8N1, -1, UART_TX);
  pinMode(RETURN_RX,INPUT_PULLUP);
  feedback.begin(115200,SERIAL_8N1,RETURN_RX,-1);
  sendFrame('S');
  pinMode(STOP_BUTTON, INPUT_PULLUP);
  attachInterrupt(digitalPinToInterrupt(STOP_BUTTON), stopISR, FALLING);
  if (digitalRead(STOP_BUTTON) == LOW) stopped = true;
  if (ENABLE_BUZZER) {
    pinMode(BUZZER, OUTPUT);
    digitalWrite(BUZZER, LOW);
  }
  if (ENABLE_ENCODER) {
    pinMode(SPEED_SENSOR, INPUT_PULLUP);
    attachInterrupt(digitalPinToInterrupt(SPEED_SENSOR), encoderISR, RISING);
  }

#ifdef ARDUINO
  if (xTaskCreate(motorWorker, "EtaDriveTX", 4096, nullptr, 2, nullptr) != pdPASS) {
    // Never enter the drive application if we cannot start the guarded sender.
    for(;;) {
      sendFrame('S');
      Serial.println("UART worker failed. STOP only.");
      delay(TX_PERIOD_MS);
    }
  }
#if defined(CONFIG_IDF_TARGET_ESP32S3)
  Serial.printf("EtaDrive S3 BOOT reset=%d, TX GPIO%d -> UNO A1, 9600 8N1\n",
#else
  Serial.printf("EtaDrive WROOM BOOT reset=%d, TX GPIO%d -> UNO A1, 9600 8N1\n",
#endif
                (int)esp_reset_reason(), UART_TX);
#endif
  Wire.begin(SDA_PIN, SCL_PIN);
  Wire.setTimeOut(25);
  readMPU();
  startBLE();
#ifdef ARDUINO
  PairLink::begin();
#endif
  lastSpeed=millis();
#if defined(CONFIG_IDF_TARGET_ESP32S3)
  Serial.println("EtaDrive S3 | BLE ready | Sending STOP until control is confirmed");
#else
  Serial.println("EtaDrive WROOM | BLE ready | Sending STOP until control is confirmed");
#endif
}

void loop() {
  markLoop();
  portENTER_CRITICAL(&mux);
  bool restart = reAdvertise && !connected && millis()-disconnectedAt >= 300;
  if (restart) reAdvertise = false;
  portEXIT_CRITICAL(&mux);
  if (restart) BLEDevice::startAdvertising();

  readFeedback();
  readSpeed();
#ifdef ARDUINO
  PairLink::tick();
  static uint32_t extraAt=0;
  if(connected && millis()-lastReport>=100 && extraAt!=lastReport){extraAt=lastReport;PairLink::notifyPhone();}
#endif
  if (millis()-lastIMU >= (imuStarted ? 100u : 2000u)) {
    lastIMU = millis();
    readMPU();
  }
  markLoop();
  if (millis()-lastReport >= 150) {
    lastReport = millis();
    telemetry();
  } else if (sendExtra && millis()-lastReport>=50) {
    sendExtra=false;
    details(nextMotion);
    nextMotion=!nextMotion;
  }
  delay(2);
}
