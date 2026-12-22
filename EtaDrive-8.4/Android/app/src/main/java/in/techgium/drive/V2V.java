package in.techgium.drive;
import java.util.*;
final class V2V {
 static final int START=2000, ZONE=500;
 Frame local,peer;
 long extraTime=-1000;
 String extra="";
 String device(){return Board.WROOM?"ESP32-S3":"ESP32 WROOM";}
 static final class Frame {
  final long time;
  final int flags,dir,remaining,mm;
  final double speed,rpm;
  final double[] g=new double[3];
  Frame(byte[] b,long now){
   time=now-Protocol.u16(b,18); flags=b[3]&255;dir=b[2];
   remaining=START-Protocol.u16(b,16);mm=Protocol.u16(b,14);
   speed=Protocol.u16(b,6)/100.;rpm=Protocol.u16(b,4)/10.;
   for(int i=0;i<3;i++)g[i]=(short)Protocol.u16(b,8+i*2)/16384.;
  }
  boolean has(int mask){return (flags&mask)==mask;}
  boolean valid(){return has(48)&&remaining>=-ZONE&&(dir=='S'&&speed==0||dir=='F'&&speed>0);}
  double entry(){return remaining<=0?0:speed==0?Double.POSITIVE_INFINITY:remaining*.0036/speed;}
  double exit(){return speed==0?Double.POSITIVE_INFINITY:(remaining+ZONE)*.0036/speed;}
 }
 void accept(byte[] b,long now){
  if(b.length!=20)return;
  if(b[0]==66&&b[1]==(Board.WROOM?1:2)){
   extraTime=now-Protocol.u16(b,18);
   extra="\nGyro °/s   "+((b[3]&8)!=0?String.format(Locale.US,"%.1f   %.1f   %.1f\nMPU chip   %.1f °C",(short)Protocol.u16(b,6)/131.,(short)Protocol.u16(b,8)/131.,(short)Protocol.u16(b,10)/131.,36.53+(short)Protocol.u16(b,4)/340.):"MPU offline")+
    "\nEncoder   "+Protocol.u16(b,15)+" pulses / sample"+
    (b[14]==1?"\nPWM L / R   "+(b[12]&255)+" / "+(b[13]&255):"\nUNO feedback unavailable");
  }
  if(b[0]==64&&b[1]==(Board.WROOM?1:2))peer=new Frame(b,now);
  if(b[0]==65&&b[1]==(Board.WROOM?2:1))local=new Frame(b,now);
 }
 boolean fresh(Frame f,long t){return f!=null&&t-f.time<500&&t>=f.time;}
 double ttc(long t){
  Frame a=local,b=peer;
  if(!fresh(a,t)||!fresh(b,t)||!a.valid()||!b.valid())return Double.NaN;
  double arrival=Math.max(a.entry(),b.entry());
  return Double.isFinite(arrival)&&arrival<=Math.min(a.exit(),b.exit())?arrival:Double.NaN;
 }
 String risk(long t,boolean stop){
  Frame a=local,b=peer;
  if(stop||fresh(a,t)&&(a.has(4)||(a.flags&3)==1))return "STOP";
  if(!fresh(a,t)||!fresh(b,t))return "LINK UNKNOWN";
  if(!a.valid()||!b.valid())return b.dir=='F'&&b.has(48)&&b.speed>0?"APPROACH":"TRACK UNKNOWN";
  double later=Math.max(a.entry(),b.entry());
  if(later<=3 && later<=Math.min(a.exit(),b.exit())+.8)return "STOP";
  if(b.dir=='F'||b.remaining<=0||b.has(4)||(b.flags&3)==1)return "CAUTION";
  return (a.flags&3)==3&&(b.flags&3)==3?"CLEAR":"RANGE UNKNOWN";
 }
 Map<String,Object> snapshot(long t,boolean stop){
  Map<String,Object> m=new LinkedHashMap<>();
  m.put("vehicle_id",Board.WROOM?"ETA-02":"ETA-01");m.put("v2v_state",risk(t,stop));
  Frame b=peer;
  if(fresh(local,t)&&local.has(16))m.put("own_zone_mm",local.remaining);
  if(fresh(b,t)){
   m.put("peer_age_ms",t-b.time);m.put("peer_dir",""+(char)b.dir);m.put("peer_flags",b.flags);
   if(b.has(32)){m.put("peer_kmh",b.speed);m.put("peer_rpm",b.rpm);}
   if(b.has(16))m.put("peer_zone_mm",b.remaining);
   if(b.mm>0&&(b.flags&3)!=0)m.put("peer_front_mm",b.mm);
   if(b.has(8))for(int i=0;i<3;i++)m.put("peer_a"+"xyz".charAt(i),b.g[i]);
  }
  return m;
 }
 String panel(long t,boolean detail){
  Frame b=peer;
  String id=device();
  if(!fresh(b,t))return id+"   •   No fresh V2V packets";
  String info=id+"   "+(b.dir==63?"Output unknown":String.valueOf((char)b.dir))+"   "+(b.has(32)?String.format(Locale.US,"%.2f km/h   %.0f rpm",b.speed,b.rpm):"Speed —")+"   "+(t-b.time)+" ms";
  if(!detail)return info+(b.has(16)?"   "+Math.max(0,b.remaining)/10.+" cm to zone":"");
  return info+"\nFront   "+new String[]{"No echo / offline","Blocked","Checking","Clear"}[b.flags&3]+
   ((b.flags&3)!=0?"   "+b.mm/10.+" cm":"")+(b.has(4)?"   •   E-stop":"")+
   "\nAcceleration XYZ   "+(b.has(8)?String.format(Locale.US,"%.2f   %.2f   %.2f g",b.g[0],b.g[1],b.g[2]):"—")+
   "\nEstimated crossing   "+(b.valid()?Math.max(0,b.remaining)/10.+" cm   "+(Double.isFinite(b.entry())?String.format(Locale.US,"%.2f s",b.entry()):"Stopped"):"Unavailable")+(t>=extraTime&&t-extraTime<500?extra:"\nExtended data unavailable");
 }
}
