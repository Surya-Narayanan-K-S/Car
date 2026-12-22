#pragma once
#include <cstdint>
#include <cstdio>
#include <cstring>
#include <cassert>
#include <string>
#include <utility>
#define IRAM_ATTR
enum {HIGH=1,LOW=0,INPUT=1,OUTPUT,INPUT_PULLUP,RISING,SERIAL_8N1};
void delay(int){}
enum {FALLING=99};
struct HardwareSerial {
 std::string bytes;
 HardwareSerial(int=0){}
 template<class...T>void begin(T...){}
 template<class T>void print(T){}
 template<class T>void println(T){}
 void printf(const char*fmt,...) __attribute__((format(printf,2,3))) {(void)fmt;}
 std::string input;
 int available(){return input.size();}
 int read(){int c=input.at(0);input.erase(0,1);return c;}
 void write(char c){bytes.push_back(c);}
 size_t write(const uint8_t* data, size_t n){bytes.append((const char*)data,n);return n;}
} Serial;
constexpr double PI=3.14159265;
int portMUX_INITIALIZER_UNLOCKED=0;
using portMUX_TYPE=int;
void portENTER_CRITICAL(int*){}void portEXIT_CRITICAL(int*){}
void portENTER_CRITICAL_ISR(int*){}void portEXIT_CRITICAL_ISR(int*){}
unsigned long tick=0,echo=0;
uint32_t millis(){return tick;}
uint32_t simMicro=0; uint32_t micros(){return simMicro;}
bool high=true;
int digitalRead(int){return high;}
void digitalWrite(int,int){}void pinMode(int,int){}
void delayMicroseconds(int){}
unsigned long pulseIn(int,int,int){return echo;}
int digitalPinToInterrupt(int n){return n;}
void attachInterrupt(int,void(*)(),int){}
