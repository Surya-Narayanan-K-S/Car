package in.techgium.drive;

import java.util.UUID;
import java.nio.file.*;
import java.util.*;

public class ProfileTest {
    public static void main(String[] args)throws Exception{
        boolean wantClassic=args[0].equals("wroom");
        assert Board.WROOM==wantClassic;
        assert Board.TX==(wantClassic?17:18) && Board.ENCODER==(wantClassic?5:12);
        String dir=wantClassic?"EtaDrive_ESP32_WROOM":"EtaDrive_S3_Link";
        String sketch=Files.readString(Paths.get("..",dir,dir+".ino"));
        assert sketch.contains("SERVICE_ID = \""+BoardLink.SERVICE+"\"");
        assert sketch.contains("DEVICE_NAME = \""+Board.LABEL+"\"");
        assert !BoardLink.SERVICE.equals(Protocol.SERVICE);
        assert BoardLink.SERVICE.toString().startsWith(wantClassic?"0c2ab200":"0c2ab300");
        String run=BoardLink.sessionId();
        assert !BoardLink.sessionId().equals(run);
        assert UUID.fromString(run).version()==8 && UUID.fromString(run).variant()==2;
        assert run.startsWith(wantClassic?"ed320007-":"ed330007-");
        assert BoardLink.historyFilter().contains("gte."+Board.TAG+"-0000");
        assert BoardLink.historyFilter().contains("lte."+Board.TAG+"-ffff");
        assert !BoardLink.matches(null) && !BoardLink.matches(new byte[0]);
        for(int bits=0;bits<256;bits++){
            byte[] status=ControlTest.info(bits,0,'S');
            assert BoardLink.matches(status)==(((bits&32)!=0)==wantClassic);
            for (byte b:new byte[]{0x21,0x32,0x33,0x23,0}) {
                status[0]=b; assert !BoardLink.matches(status);
            }
        }
        byte[] reports=Files.readAllBytes(Paths.get(args[1]));
        byte[] other=Files.readAllBytes(Paths.get(args[2]));
        assert BoardLink.matches(Arrays.copyOf(reports,20));
        assert !BoardLink.matches(Arrays.copyOf(other,20));
        DriveSession d=new DriveSession();
        byte[] status=ControlTest.info(wantClassic?32:0,0,'S');
        status[19]=1;
        d.accept(status,100);assert d.poll(100)[0]=='S';d.completed();
        status[1]|=8;status[16]=1;d.accept(status,120);
        assert !d.ready(125);
        d.trend.add(d,125);
        assert Float.isNaN(d.trend.rpm[0]) && Float.isNaN(d.trend.cm[0]);
        byte[] page=ControlTest.range(11,'S');
        page[6]=(byte)194; page[7]=1;
        d.accept(page,130);
        status[3]=1;status[4]=88;status[5]=2;
        d.accept(status,140);
        d.trend.add(d,140);
        assert d.trend.rpm[1]==60 && d.trend.cm[1]==45;
        Map<String,Object> log=new Reading(d,140,1777797777200L,0x33).fields();
        SamplePage pageView=new SamplePage(5L,log);
        assert pageView.left.contains("60.0 RPM") && pageView.left.contains("45.0 cm");
        assert pageView.left.contains("Chip     —") && pageView.right.contains("Stop");
        assert SamplePage.route(pageView,-1).contains("or=(captured_at.lt.");
        assert SamplePage.route(pageView,1).contains("sample_id.gt."+log.get("sample_id"));
        assert SamplePage.route(null,0).endsWith("sample_id.desc&limit=1");
        log.put("captured_at","2026-12-21T21:00:01.100+00:00");
        assert new SamplePage(4L,log).instant.equals("2026-12-21T21:00:01.100Z");
        System.out.println("PASS: historical values, missing sensors and stable cloud page ordering");
        assert d.press('F',145);assert d.poll(145)[0]=='F';d.completed();
        status[19]=0;status[16]=2;
        d.accept(status,150);assert d.held==0 && !d.ready(150);
        assert d.poll(150)[0]=='S';d.completed();
        for(int i=0;i<300;i++)d.trend.add(d,200+i*150);
        assert d.trend.count==Trend.CAPACITY && d.trend.time[d.trend.index(Trend.CAPACITY-1)]==200+299*150;
        assert Float.isNaN(d.trend.cm[d.trend.index(5)]) && Float.isNaN(d.trend.rpm[d.trend.index(5)]);
        System.out.println("PASS: "+Board.MODEL+" profile, simulated board reports, opposite board rejected, Supabase session namespace, trend gaps, return loss stops motion");
    }
}
