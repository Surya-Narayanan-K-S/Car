struct SoftwareSerial {
 std::string data;
 bool fault=false;
 bool overflow(){bool f=fault;fault=false;return f;}
 SoftwareSerial(int rx,int tx){assert(rx==A0&&tx==A1);}
 void begin(int baud){assert(baud==9600);}
 int read(){int c=data.at(0);data.erase(0,1);return c;}
 int available(){return (int)data.size();}
};
