#define main normalTests
#include "vehicle.cpp"
#undef main

int main() {
 uno::setup();
 s3::setup();
 feed();
 // During a long setup interval, call the worker but not the BLE/sensor loop.
 unsigned before=uno::frames;
 for(int i=0;i<2000;++i){tick+=5;s3::updateDrive();feed();}
 assert(uno::frames-before==100 && uno::linkUp && !uno::faults && uno::actual=='S');
 assert(s3::maxGap==100 && s3::txCount==uno::frames && uno::rxBytes==4*uno::frames);
 std::cout<<"PASS: 100 valid stops in 10 seconds with no phone or working ultrasonic sensor.\n";
 uno::width=45*58;wait(310);assert(uno::frontClear());
 s3::markLoop(); s3::connected=true; s3::armed=true;
 s3::requested='B';s3::lastCommand=tick;s3::updateDrive();feed(); check('B',0xd8);
 for(int i=0;i<70;++i){tick+=5;s3::updateDrive();feed();}
 check('S',0); assert(!s3::armed && !uno::timeouts);
 // Simulate a pulled A0 lead. Last byte age increases and no new byte arrives.
 tick+=500;uno::loop();check('S',0);
 assert(!uno::linkUp && uno::timeouts==1 && uno::badFrames==0);
 unsigned prev=uno::rxBytes;
 uno::carLink.data="!xx\n";uno::loop();
 assert(uno::rxBytes==prev+4 && uno::badFrames && !uno::linkUp);
 uno::carLink.data="!bb\n";uno::loop();check('S',0);
 uno::carLink.data="!ss\n";uno::loop();check('S',0);assert(uno::linkUp && !uno::needStop);
 std::cout<<"PASS: main loop stall, silent A0, damaged data and Stop-first recovery.\n";
 // Inspect the UNO in isolation. No phone or return wire participates.
 auto uart=[](char c){uno::carLink.data=std::string("!")+c+c+"\n";uno::loop();};
 for(char dir:std::string("flrb")) {
   uno::width=58*50;
   tick+=110;uart('s');tick+=110;uart('s');tick+=110;uart('s');
   assert(uno::frontClear());uart(dir);assert(uno::actual!='S');
   uno::width=58*15;tick+=110;uart(dir);check('S',0);
   assert(uno::needStop);
   uno::width=58*30;tick+=110;uart(dir);assert(!uno::frontClear());
   uno::width=58*29;tick+=110;uart(dir);assert(!uno::frontClear());
   uno::width=58*30;tick+=110;uart(dir);assert(!uno::frontClear());
   tick+=110;uart(dir);assert(uno::frontClear());check('S',0);
   tick+=110;uart(dir);check('S',0);
   uart('s');uart(dir);assert(uno::actual!='S');
   tick+=225;uart(dir);check('S',0);assert(uno::needStop);
 }
 std::cout<<"PASS: independent UNO stop in all four directions, two clear readings, new press and stale-range lock.\n";
}
