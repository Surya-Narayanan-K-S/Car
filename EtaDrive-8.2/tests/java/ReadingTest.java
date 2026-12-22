package in.techgium.drive;

import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

public class ReadingTest {
    static Map<String,Object> sample(DriveSession s,long now,int kind) {
        return new Reading(s,now,1735336800000L,kind).fields();
    }
    public static void main(String[] args)throws Exception {
        DriveSession s=new DriveSession();
        byte[] q=ControlTest.info(8,0,'S');
        s.accept(q,1000);
        Map<String,Object> first=sample(s,1000,0x22);
        assert first.get("distance_cm")==null && first.get("rpm")==null;
        assert "UNKNOWN".equals(first.get("front_state")) && "ONE_WAY".equals(first.get("uno_link"));
        assert first.get("chip_c")==null && first.get("left_pwm")==null;
        assert !first.containsKey("nonce") && first.get("packet").equals("STATUS");
        assert first.get("sample_no").equals(1L);
        String sql=Files.readString(Paths.get("../EtaDrive_Supabase.sql"));
        String columns=sql.substring(sql.indexOf("create table"),sql.indexOf("create index"));
        Matcher names=Pattern.compile("([a-z_0-9]+) (?:uuid|text|timestamptz|smallint|integer|bigint|real|boolean)\\b").matcher(columns);
        Set<String> exposed=new TreeSet<>();
        while(names.find())exposed.add(names.group(1));
        exposed.remove("owner_id");exposed.remove("received_at");
        assert first.keySet().equals(exposed):exposed+" vs "+first.keySet();
        q[1]=28;q[19]=1;q[3]=1;q[4]=88;q[5]=2;q[6]=74;
        s.accept(q,1100);
        byte[] imu=new byte[20];imu[0]=0x32;imu[1]=0x68;imu[3]=64;imu[16]=42;
        s.accept(imu,1101);
        String[] states={"NO_ECHO","BLOCKED","CHECKING","CLEAR"};
        int[] mm={0,180,285,440};
        for(int i=0;i<4;i++) {
            byte[] w=ControlTest.range(8+i,'S');
            w[6]=(byte)mm[i];w[7]=(byte)(mm[i]>>8);w[16]=(byte)244;w[17]=1;w[8]=10;
            s.accept(w,1120+i);
            Map<String,Object> a=sample(s,1120+i,0x33);
            assert states[i].equals(Reading.front(s,1120+i)) && states[i].equals(a.get("front_state"));
            assert a.get("rpm").equals(60f) && a.get("speed_kmh").equals(.74f);
            assert a.get("pulses_total").equals(42L) && a.get("ax_g").equals(1f);
            assert a.get("edges").equals(10L) && a.get("sample_ms").equals(500);
            assert a.keySet().equals(first.keySet()) && !a.get("sample_id").equals(first.get("sample_id"));
            if(i>0)assert a.get("distance_cm").equals(mm[i]/10f);else assert a.get("distance_cm")==null;
        }
        q[3]=2;s.accept(q,2250);
        Map<String,Object> stale=sample(s,2251,0x22);
        assert stale.get("rpm")==null && stale.get("chip_c")==null && stale.get("distance_cm")==null;
        assert stale.get("front_state").equals("UNKNOWN") && stale.get("uno_link").equals("LOST");
        System.out.println("PASS: "+exposed.size()+" sample fields match SQL, known speed, missing and noisy sensors, blocked, missing echo, clear and stale distance");
    }
}
