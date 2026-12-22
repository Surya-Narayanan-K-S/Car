#pragma once
#define F(x) x
#define LED_BUILTIN 13
using byte = uint8_t;
enum { A0 = 14, A1, A2, A3, LOW=0,HIGH=1, INPUT=0,OUTPUT=1,MSBFIRST=1 };
int modes[20],dig[20],pwm[20];
bool echoStuck=false; unsigned long width=0; byte bits=0;
void pinMode(int p,int m){modes[p]=m;}
void analogWrite(int p,int a){pwm[p]=a;}
void digitalWrite(int p,int v){dig[p]=v;}
void shiftOut(byte data,byte clk,byte order,byte x){
 assert(data==8&&clk==4&&order==MSBFIRST&&dig[12]==LOW);
 bits=x;
}
int digitalRead(int p){assert(p==A3);return echoStuck;}
void delayMicroseconds(int){}
unsigned long pulseIn(byte pin,int value,unsigned long timeout){
 assert(pin==A3&&value==HIGH&&timeout==25000&&dig[A2]==0);
 return width;
}
unsigned long millis(){return ::tick;}
struct Monitor {
 void begin(int baud){assert(baud==115200);}
 std::string bytes;
 void write(char x){bytes+=x;}
 void print(const char* s){bytes+=s;}
 void print(char* s){bytes+=s;}
 template<class T> void print(T){}
 void print(float,int){}
 template<class T> void println(T){bytes+='\n';}
} Serial;
