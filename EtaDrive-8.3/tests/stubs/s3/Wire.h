struct WireFake {
 bool online=false;
 int reg=0,addr=0,index=0;
 void begin(int,int){} void setTimeOut(int){}
 void beginTransmission(int a){addr=a;index=0;}
 void write(int v){if(index++==0) reg=v;}
 int read(){
   if (reg==0x75) return 0x68;
   const int16_t samples[]={8192,-4096,16384,-340,-131,262,655};
   int k=index++;
   return (uint16_t(samples[k/2])>>(k%2==0?8:0))&255;
 }
 int endTransmission(bool=true){return online && addr==0x68 ? 0 : 1;}
 int requestFrom(int,int n){index=0;return n;}
} Wire;
