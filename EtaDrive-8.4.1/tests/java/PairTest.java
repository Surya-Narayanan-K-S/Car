package in.techgium.drive;
public class PairTest {
 public static void main(String[] args){
  V2V v=new V2V();
  byte[] p=new byte[20];p[0]=64;p[1]=(byte)(Board.WROOM?1:2);p[2]='F';p[3]=59;p[6]=104;p[7]=1;
  v.accept(p,1000);assert v.risk(1000,false).contains("UNKNOWN");
  p[0]=65;p[1]=(byte)(3-p[1]);v.accept(p,1000);
  assert v.risk(1000,false).equals("STOP");
  assert v.ttc(1000)==2.0;assert Double.isNaN(v.ttc(1500));
  p[2]='S';p[6]=0;p[7]=0;v.accept(p,1000);
  assert v.risk(1000,false).equals("CAUTION");
  assert Double.isNaN(v.ttc(1000));
  p[0]=64;p[1]=(byte)(3-p[1]);v.accept(p,1000);
  assert v.risk(1000,false).equals("CLEAR");
  assert v.risk(1500,false).contains("UNKNOWN");
  assert v.risk(1500,true).equals("STOP");
  assert !v.snapshot(1500,false).containsKey("peer_kmh");
  p[0]=66;p[6]=(byte)131;p[12]=(byte)200;p[14]=1;p[15]=32;v.accept(p,1000);
  assert v.panel(1001,true).contains("1.0   0.0   0.0");assert v.panel(1001,true).contains("200 / 0");assert v.panel(1001,true).contains("32 pulses");assert !v.panel(1500,true).contains("32 pulses");
  System.out.println("PASS: conflict, caution, clear, expiry, local stop precedence");
 }
}
