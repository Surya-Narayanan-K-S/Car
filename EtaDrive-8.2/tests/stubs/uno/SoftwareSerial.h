struct SoftwareSerial {
 std::string data;
 bool fault=false;
 bool overflow(){bool f=fault;fault=false;return f;}
 SoftwareSerial(int rx,int tx){assert(rx==A1&&tx==A0);}
 void begin(int baud){assert(baud==9600);}
 int read(){int c=data.at(0);data.erase(0,1);return c;}
 int available(){return (int)data.size();}
};
