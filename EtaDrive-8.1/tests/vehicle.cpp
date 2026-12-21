// Execute the original sketch logic with simulated BLE, pins, clocks and UART.
#include <iostream>
#include <fstream>
#include <cstring>
#include <cassert>
#include <string>
#include "stubs/s3/Arduino.h"
#include "stubs/s3/BLEDevice.h"
namespace uno {
#include "../EtaDrive_UNO_A1/EtaDrive_UNO_A1.ino"
}
#undef F
namespace s3 {
#ifdef TEST_WROOM
#include "../EtaDrive_ESP32_WROOM/EtaDrive_ESP32_WROOM.ino"
static_assert(UART_TX==17 && RETURN_RX==16 && SPEED_SENSOR==5 && SDA_PIN==21 && SCL_PIN==22 && STOP_BUTTON==19 && BUZZER==18);
#else
#include "../EtaDrive_S3_Link/EtaDrive_S3_Link.ino"
static_assert(UART_TX==18 && RETURN_RX==16 && SPEED_SENSOR==12 && SDA_PIN==8 && SCL_PIN==9 && STOP_BUTTON==7 && BUZZER==6);
#endif
}
std::ifstream packets;
int seq=0;
void feed(){
 uno::carLink.data+=s3::motor.bytes;
 s3::motor.bytes.clear();
 uno::loop();
 s3::feedback.input+=uno::Serial.bytes;
 uno::Serial.bytes.clear();
 s3::readFeedback();
}
void wait(int ms){
 for(int i=0;i<ms;i+=5){tick+=5;s3::loop();feed();}
}
void cmd(char command) {
 auto &rx=fake.service.rx;
 size_t dir=std::string("FBLRSX").find(command);
 assert(dir<6);
 packets.seekg((seq++*6+dir)*20);
 packets.read((char*)rx.data.data(),20);
 assert(packets.good());
 rx.listener->onWrite(&rx);
 s3::loop();feed();
}
void check(char c,int bits){
 if(uno::actual!=c||uno::bits!=bits)std::cerr<<"t "<<tick<<" actual "<<uno::actual<<" expected "<<c<<" mask "<<int(uno::bits)<<" expected "<<bits<<std::endl;
 assert(uno::actual==c&&uno::bits==bits);
 for (int pin:{11,3}) assert(uno::pwm[pin]==((c=='S'||c=='L')?0:250));
 for (int pin:{6,5}) assert(uno::pwm[pin]==((c=='S'||c=='R')?0:250));
 assert(uno::dig[13]==(c!='S'));

}
void release(){cmd('S');check('S',0);wait(130);}
int main(int argc,char** argv) {
 assert(argc==3);
 packets.open(argv[1],std::ios::binary);
 uno::width=58*45; uno::setup();s3::setup();feed();wait(210);check('S',0);
 fake.listener->onConnect(&fake);
 wait(120);cmd('B');check('S',0); // handshake required
 release();cmd('B');check('B',0xd8);
 std::ofstream out(argv[2],std::ios::binary);
 auto save=[&](){out.write((char*)fake.service.tx.data.data(),20);};
 // Actual GPIO interrupt routine. 10 pulses in half a second, 20 slots.
 wait(80);
 s3::lastSpeed=tick-500;
 for(int i=0;i<10;i++){simMicro+=50000; s3::encoderISR();}
 s3::readSpeed();
 assert(s3::quality==s3::MEASURED && s3::rpm==60 && s3::speedKmh>0.73 && s3::speedKmh<0.74);
 s3::Wire.online=true;
 s3::readMPU();s3::readMPU();assert(s3::mpuOK);
 assert(s3::unoFresh()&&s3::unoOut=='B'&&s3::unoRx=='B'&&s3::distanceMm==450);
 s3::telemetry();save();s3::details(true);save();s3::details(false);save();
 s3::lastSpeed=tick-500;s3::readSpeed();
 assert(s3::quality==s3::QUIET && s3::rpm==0);
 s3::lastSpeed=tick-500;
 for(int i=0;i<1333;i++){simMicro+=375; s3::encoderISR();}
 s3::readSpeed();
 assert(s3::quality==s3::NOISY && s3::rpm==0 && s3::shortCount==1332);
 s3::Wire.online=false;s3::readMPU();
 assert(!s3::mpuOK);
 s3::telemetry();save();s3::details(true);save();s3::details(false);save();
 std::cout<<"PASS: 60 RPM, 0.735 km/h, quiet input, 7998 RPM noise rejected, IMU unplug\n";
 for(int i=0;i<15;i++){wait(125);cmd('B');check('B',0xd8);}
 release();
 // Moving forward. A single 25 cm sample must cut all four outputs.
 cmd('F');check('F',0x27);
 for(int i=0;i<4;++i){cmd('F');wait(115);check('F',0x27);}
 assert(s3::distanceMm==450 && (s3::unoFlags&3)==3);
 s3::details(false);save();
 uno::width=58*25;
 for(int i=0;i<3;++i){cmd('F');wait(110);check('S',0);}
 assert(s3::distanceMm==250 && (s3::unoFlags&7)==5 && s3::unoOut=='S');
 s3::details(false);save();
 uno::width=58*8;
 for(int i=0;i<3;++i){cmd('F');wait(115);check('S',0);}
 assert(s3::distanceMm==80 && (s3::unoFlags&3)==1 && s3::unoOut=='S');
 uno::width=58*29;
 for(int i=0;i<3;++i){cmd('F');wait(115);check('S',0);}
 assert(!uno::frontClear());
 uno::width=58*30;
 for(int i=0;i<4;++i){cmd('F');wait(115);check('S',0);}
 assert(uno::frontClear() && uno::needStop);
 release();cmd('F');check('F',0x27);
 uno::width=58*27;wait(140);check('F',0x27); // hysteresis while clear
 uno::echoStuck=true;wait(150);check('S',0);
 assert(uno::echoBusy && !uno::rangeOK);
 uno::echoStuck=false;uno::width=0;release();cmd('F');wait(170);check('S',0);
 assert(!uno::rangeOK && !uno::echoBusy && uno::needStop);
 uno::width=58*45;cmd('F');wait(300);check('S',0);
 release();cmd('F');check('F',0x27);
 uno::width=0;wait(155);check('S',0); // lost echo during a drive
 uno::width=58*45;release();wait(220);cmd('F');check('F',0x27);
 // The physical stop still wins over a held forward direction.
 high=false;s3::stopISR();wait(5);check('S',0);
 cmd('X');assert(s3::stopped);high=true;cmd('F');check('S',0);
 cmd('X');wait(120);check('S',0);
 std::cout<<"PASS: Guard stops on 25 cm, 8 cm, HIGH and no echo. Holding through recovery cannot restart.\n";
 release();cmd('L');check('L',0x21);wait(90);assert(s3::unoOut=='L' && !s3::leftPWM && s3::rightPWM==250);
 release();cmd('R');check('R',0x06);wait(90);assert(s3::unoOut=='R' && s3::leftPWM==250 && !s3::rightPWM);
 std::cout<<"PASS: UART, 4 directions, hold, PWM 250, range lock, release\n";
 high=false;s3::stopISR();wait(5);check('S',0);
 cmd('X');assert(s3::stopped);
 high=true;cmd('B');check('S',0);
 cmd('X');check('S',0);assert(!s3::stopped);
 wait(110);cmd('B');check('B',0xd8);
 s3::stopISR();wait(5);check('S',0);
 cmd('X');wait(110);cmd('B');check('B',0xd8);
 wait(450);check('S',0);
 cmd('B');check('S',0);
 release();cmd('B');check('B',0xd8);
 tick+=451;uno::loop();check('S',0);assert(!uno::linkUp);
 uno::carLink.data="!bb\n";uno::loop();check('S',0);wait(250);
 release();cmd('B');check('B',0xd8);
 uno::carLink.data="!fb\n";uno::loop();check('S',0);
 release();cmd('B');check('B',0xd8);
 fake.listener->onDisconnect(&fake);wait(5);check('S',0);
 wait(450);fake.listener->onConnect(&fake);wait(150);check('S',0);
 uint32_t stamp=s3::lastUno;
 tick+=800;
 s3::feedback.input="$ED2,S,F,225,225,290,11*QQ\n";
 s3::readFeedback();
 assert(!s3::unoFresh() && s3::lastUno==stamp);
 std::cout<<"PASS: both inside wheel pairs PWM 0 on turns, stale or damaged feedback discarded\n";
 std::cout<<"PASS: button, reset, BLE timeout, UART timeout, malformed frame and disconnect\n";
 return 0;
}
