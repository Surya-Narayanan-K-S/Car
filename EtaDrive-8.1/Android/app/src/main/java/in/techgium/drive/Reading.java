package in.techgium.drive;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** A snapshot of the decoded fields for each accepted BLE notification.
 * The packet column identifies which group was refreshed. Never log command
 * authentication data, keys, tokens, Bluetooth addresses or the raw packet.
 */
final class Reading {
    private final Protocol.Report r;
    private final Protocol.Wheel w;
    private final Protocol.Motion m;
    private final boolean uno, imu;
    private final long age, wall;
    private final String link, packet, session;
    private final char held;
    private final long seq;
    private static final String[] STATES={"NO_ECHO","BLOCKED","CHECKING","CLEAR"};
    private static final String[] QUALITY={"NO_PULSES","MEASURED","NOISY","QUIET","COUNTING","DISABLED"};
    static String front(DriveSession s,long now) {
        return s.unoLive(now)?STATES[s.wheel.range]:"UNKNOWN";
    }
    static boolean measured(int quality) {return quality==1 || quality==3;}
    Reading(DriveSession s,long now,long utc,int kind) {
        wall=utc;
        session=s.runId;
        seq=++s.readingNo;
        r=s.report;
        w=s.wheelLive(now)?s.wheel:null;
        m=s.motionLive(now)?s.motion:null;
        uno=s.unoLive(now);
        imu=m!=null && r.imu && m.address!=0;
        held=s.held;
        age=uno?now-s.lastWheelPage+w.ageMs:0;
        link=s.returnLink(now).name();
        packet=kind==0x32?"IMU":kind==0x33?"WHEEL":"STATUS";
    }
    Map<String,Object> fields() {
        Map<String,Object> a=new LinkedHashMap<>();
        a.put("sample_id",UUID.randomUUID().toString());
        a.put("session_id",session);
        a.put("sample_no",seq);
        a.put("captured_at",Instant.ofEpochMilli(wall).toString());
        a.put("packet",packet);
        a.put("rpm",measured(r.quality)?r.rpm:null);
        a.put("speed_kmh",measured(r.quality)?r.kmh:null);
        a.put("distance_cm",uno && w.range!=0?w.mm/10.0f:null);
        a.put("front_state",uno?STATES[w.range]:"UNKNOWN");
        a.put("uno_link",link);
        a.put("uno_rx",uno && w.uart?String.valueOf(w.rx):null);
        a.put("uno_out",uno?String.valueOf(w.out):null);
        a.put("left_pwm",uno?w.left:null);a.put("right_pwm",uno?w.right:null);
        a.put("uart_ok",uno?w.uart:null);
        a.put("release_needed",uno?w.release:null);
        a.put("uno_age_ms",uno?age:null);
        a.put("s3_tx",String.valueOf(r.tx));a.put("held_command",held==0?null:String.valueOf(held));
        a.put("ack_no",r.ack);
        a.put("drive_ready",r.ready);a.put("stop_pressed",r.pressed);
        a.put("stop_latched",r.latched);a.put("buzzer_on",r.buzzer);
        a.put("encoder_state",r.quality<QUALITY.length?QUALITY[r.quality]:"UNKNOWN");
        a.put("pulses_total",m!=null?m.pulseTotal:null);
        a.put("edges",w!=null && w.windowMs>0?w.edges:null);
        a.put("fast_edges",w!=null && w.windowMs>0?w.glitches:null);
        a.put("sample_ms",w!=null && w.windowMs>0?w.windowMs:null);
        a.put("imu_online",r.imu);
        a.put("imu_address",imu?m.address:null);
        a.put("chip_c",imu?m.chipC:null);
        for(int i=0;i<3;i++) {
            a.put("a"+"xyz".charAt(i)+"_g",imu?m.acceleration[i]:null);
            a.put("g"+"xyz".charAt(i)+"_dps",imu?m.rotation[i]:null);
        }
        return a;
    }
}
