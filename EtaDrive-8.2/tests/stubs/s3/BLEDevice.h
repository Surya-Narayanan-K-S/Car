#pragma once
#include <openssl/hmac.h>
#include <array>
#include <algorithm>
using std::memcpy;
using std::memcmp;
using Packet=std::array<uint8_t,20>;
struct BLECharacteristic;
struct BLEServer;
struct BLE2902 {};
struct BLEUUID { BLEUUID(const char*){} };
struct BLEAdvertisementData {
 void setFlags(int){}
 void setCompleteServices(BLEUUID){}
 void setName(const char*){}
};
struct BLEAdvertising {
 void setAdvertisementData(BLEAdvertisementData&){}
 void setScanResponse(bool){}
 void setScanResponseData(BLEAdvertisementData&){}
 void start(){}
};
struct BLEServerCallbacks {
 virtual void onConnect(BLEServer*)=0;
 virtual void onDisconnect(BLEServer*)=0;
};
struct BLECharacteristicCallbacks {
 virtual void onWrite(BLECharacteristic*)=0;
};
struct BLECharacteristic {
 enum {PROPERTY_WRITE=1,PROPERTY_NOTIFY};
 Packet data={};
 BLECharacteristicCallbacks* listener=nullptr;
 size_t getLength() const{return data.size();}
 uint8_t* getData(){return data.data();}
 void addDescriptor(BLE2902*){}
 void setCallbacks(BLECharacteristicCallbacks* p){listener=p;}
 void notify(){}
 void setValue(uint8_t* src,size_t n){assert(n==20);memcpy(data.data(),src,n);}
};
struct BLEService {
 BLECharacteristic rx,tx;
 BLECharacteristic* createCharacteristic(const char*,int flags){
  return flags==BLECharacteristic::PROPERTY_WRITE ? &rx : &tx;
 }
 void start(){}
};
struct BLEServer {
 BLEServerCallbacks* listener=nullptr;
 BLEService service;
 void setCallbacks(BLEServerCallbacks* p){listener=p;}
 BLEService* createService(const char*){return &service;}
} fake;
struct BLEDevice {
 static void init(const char*){}
 static BLEServer* createServer(){return &fake;}
 static BLEAdvertising* getAdvertising(){static BLEAdvertising adv;return &adv;}
 static void startAdvertising(){}
};
void esp_fill_random(uint8_t* p,size_t n) {
 static int connection=0;
 ++connection;
 for(size_t i=0;i<n;i++)p[i]=uint8_t(i+connection);
}
const int MBEDTLS_MD_SHA256=1;
const EVP_MD* mbedtls_md_info_from_type(int type){assert(type==1);return EVP_sha256();}
int mbedtls_md_hmac(const EVP_MD* md,const unsigned char* k,size_t kl,const unsigned char* input,
                    size_t len,unsigned char* out){
 unsigned int n=0;
 return HMAC(md,k,int(kl),input,len,out,&n) && n==32 ? 0 : -1;
}
