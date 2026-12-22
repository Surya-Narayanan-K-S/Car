package in.techgium.drive;

import java.io.*;
import java.nio.file.*;
import java.util.Arrays;

public class ControlTest {
    static byte[] info(int flags, int ack, char cmd) {
        byte[] b=new byte[20];
        b[0]=0x22; b[1]=(byte)flags; b[2]=(byte)cmd; b[16]=(byte)ack;
        for(int i=0;i<8;i++) b[i+8]=(byte)(i+1);
        return b;
    }
    static byte[] range(int flags, char cmd) {
        byte[] b=new byte[20];
        b[0]=0x33; b[1]=(byte)(128|flags);
        b[2]=b[3]=(byte)cmd;
        if(cmd=='F') b[4]=b[5]=(byte)250;
        return b;
    }
    static void guard() {
        for(int flags:new int[]{8,9,10,15,3}) {
            DriveSession d=new DriveSession();
            d.accept(info(0,0,'S'),1000);
            assert d.poll(1000)[0]=='S';d.completed();
            byte[] report=info(8,1,'S');report[19]=1;
            d.accept(report,1050);
            d.accept(range(11,'S'),1055);
            assert d.press('F',1060);assert d.poll(1060)[0]=='F';d.completed();
            report=info(8,2,'F');report[19]=1;
            d.accept(report,1080);
            d.accept(range(11,'F'),1085);
            assert d.lastDrive.tx=='F' && d.lastDriveWheel.left==250;
            d.accept(range(flags,'S'),1090);
            assert d.held==0 && !d.ready(1091);
            assert d.poll(1091)[0]=='S';d.completed();
            report=info(8,3,'S');report[19]=1;d.accept(report,1120);
            assert !d.press('B',1122);
            d.accept(range(11,'S'),1130);
            assert d.held==0 && d.poll(1140)==null;
            assert d.lastDrive.tx=='F' && d.lastDriveWheel.left==250;
            assert d.press('L',1141) && d.poll(1141)[0]=='L';
            d.stop();d.completed();assert d.poll(1142)[0]=='S';d.completed();
            assert d.held==0 && d.poll(1250)==null;
        }
        System.out.println("PASS: phone cancels held commands on guard faults, keeps last sample and requires a fresh press");
    }
    static void app() {
        DriveSession d=new DriveSession();
        assert !d.press('B',0);
        d.accept(info(0,0,'S'),1000);
        assert d.poll(1000)[0]=='S';
        assert !d.press('B',1010);
        d.completed();
        d.accept(info(8,1,'S'),1150);
        assert d.press('B',1160);
        assert d.poll(1160)[0]=='B';
        d.stop();
        assert d.poll(1161)==null;
        d.completed();
        assert d.poll(1165)[0]=='S';
        assert !d.press('F',1166);
        d.completed();
        d.accept(info(8,3,'S'),1300);
        assert d.press('B',1300);
        assert d.poll(1300)[0]=='B';
        d.completed();
        assert d.poll(1419)==null && d.poll(1420)[0]=='B';
        d.completed();
        assert d.poll(1651)[0]=='S' && d.held==0;
        d.completed();
        d.accept(info(3,6,'S'),1730);
        d.clearLatch();
        assert d.poll(1731)==null;
        d.accept(info(1,6,'S'),1850);
        assert !d.press('R',1850);
        d.clearLatch();
        assert d.poll(1851)[0]=='X';
        d.completed();
        d.accept(info(8,7,'S'),1900);
        assert d.ready(1901) && d.held==0;
        assert d.press('F',1902) && d.poll(1902)[0]=='F';
        d.completed();
        d.accept(info(3,8,'S'),1932);
        assert d.held==0 && d.poll(1932)[0]=='S';
        d.completed();
        boolean timedOut=false;
        try {d.poll(2900);} catch(IllegalStateException expected) {timedOut=true;}
        assert timedOut;
        System.out.println("PASS: Android handshake, hold, priority stop, stale feedback, latch, timeout");
    }
    public static void main(String[] args) throws Exception {
        if (args.length==2) {
            byte[] buf=Files.readAllBytes(Paths.get(args[1]));
            assert buf.length==160;
            DriveSession live=new DriveSession();
            live.accept(Arrays.copyOfRange(buf,0,20),100);
            Protocol.Report r=live.report;
            assert r.wroom==Boolean.getBoolean("wroom");
            System.out.println("PASS: detected "+(r.wroom?"classic ESP32":"ESP32-S3")+" firmware from BLE data");
            assert r.tx=='B' && r.ready && r.ack==3 && r.rpm==60.0f && r.kmh==0.74f && r.quality==1;
            live.accept(Arrays.copyOfRange(buf,20,40),150);
            Protocol.Motion m=live.motion;
            assert m.address==0x68 && m.acceleration[0]==0.5f && m.acceleration[1]==-0.25f;
            assert m.acceleration[2]==1 && m.rotation[0]==-1 && m.rotation[2]==5;
            assert Math.abs(m.chipC-35.53)<0.001 && m.pulseTotal==10;
            live.accept(Arrays.copyOfRange(buf,40,60),200);
            assert live.unoLive(201) && live.wheel.out=='B' && live.wheel.left==250 && live.wheel.right==250;
            assert live.wheel.range==3 && live.wheel.mm==450;
            assert live.wheel.windowMs==500 && live.wheel.edges==10;
            assert !live.live(601); // extension frames cannot maintain motion
            DriveSession noisy=new DriveSession();
            noisy.accept(Arrays.copyOfRange(buf,60,80),600);
            noisy.accept(Arrays.copyOfRange(buf,80,100),610);
            noisy.accept(Arrays.copyOfRange(buf,100,120),620);
            assert noisy.report.quality==2 && !noisy.report.imu && noisy.motion.address==0;
            assert noisy.wheel.glitches==1332;
            noisy.accept(Arrays.copyOfRange(buf,120,140),630);
            assert noisy.wheel.mm==450 && noisy.wheel.rangeText().equals("Front clear");
            noisy.accept(Arrays.copyOfRange(buf,140,160),650);
            assert noisy.wheel.mm==250 && noisy.wheel.rangeText().contains("Obstacle") && noisy.wheel.out=='S' && noisy.wheel.left==0 && noisy.wheel.right==0 && noisy.wheel.release;
            assert !noisy.unoLive(1500);
            System.out.println("PASS: BLE decoder, signed IMU axes, die temperature, wheel quality, echo, stale pages");
            System.out.println("PASS: Android decoded telemetry from the selected ESP32 sketch");
            return;
        }
        app();guard();
        try(OutputStream out=Files.newOutputStream(Paths.get(args[0]))) {
            byte[] nonce=Arrays.copyOfRange(info(0,0,'S'),8,16);
            for(int i=1;i<=96;i++)
                for(char c:"FBLRSX".toCharArray()) out.write(Protocol.encode(nonce,i,c));
        }
    }
}
