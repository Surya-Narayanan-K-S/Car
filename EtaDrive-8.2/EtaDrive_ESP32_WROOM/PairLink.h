#pragma once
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
