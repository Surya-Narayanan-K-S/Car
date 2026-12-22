package in.techgium.drive;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.net.URLEncoder;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Single snapshot with stable paging even while fresh samples are arriving. */
final class SamplePage {
    final long localId, seq;
    final String title, left, right;
    final String instant, sampleId;
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("dd MMM · HH:mm:ss.SSS",Locale.US);
    private static String val(Map<String,Object> row,String key,String unit,int digits) {
        Object v=row.get(key);
        if(v==null) return "—";
        if(v instanceof Boolean) return (Boolean)v?"Yes":"No";
        if(v instanceof Number && digits>0)
            return String.format(Locale.US,"%."+digits+"f",((Number)v).doubleValue())+unit;
        return v.toString().replace('_',' ')+unit;
    }
    private static String val(Map<String,Object> row,String key) {return val(row,key,"",0);}
    private static String direction(Map<String,Object> row,String key){
        switch(val(row,key)){
            case "F":return "Forward";
            case "B":return "Reverse";
            case "S":return "Stop";
            case "L":return "Left";
            case "R":return "Right";
            default:return "—";
        }
    }
    private static String axes(Map<String,Object> row,String prefix,String suffix,int dp) {
        return val(row,prefix+"x"+suffix,"",dp)+"   /   "+val(row,prefix+"y"+suffix,"",dp)+
                "   /   "+val(row,prefix+"z"+suffix,"",dp);
    }
    SamplePage(long localId,Map<String,Object> row) {
        this.localId=localId;
        instant=Instant.parse((String)row.get("captured_at")).toString();
        sampleId=UUID.fromString((String)row.get("sample_id")).toString();
        seq=((Number)row.get("sample_no")).longValue();
        String time=Instant.parse(instant).atZone(ZoneId.systemDefault()).format(TIME);
        title=Board.MODEL+"   /   "+time+"   /   "+val(row,"packet")+" #"+seq;
        left="Wheel     "+val(row,"rpm"," RPM",1)+"    "+val(row,"speed_kmh"," km/h",2)+
            "\nFront     "+val(row,"distance_cm"," cm",1)+"    "+val(row,"front_state")+
            "\nEncoder     "+val(row,"encoder_state")+
            "\nPulses     "+val(row,"pulses_total")+" total"+
            "\nEdges     "+val(row,"edges")+" in "+val(row,"sample_ms"," ms",0)+
            "\nFast edges     "+val(row,"fast_edges")+
            "\n\nMPU6050 online     "+val(row,"imu_online")+
            "\nAddress     "+(row.get("imu_address")==null?"—":"0x"+Integer.toHexString(((Number)row.get("imu_address")).intValue()))+
            "\nChip     "+val(row,"chip_c"," °C",1)+
            "\nAcceleration · X / Y / Z  (g)\n"+axes(row,"a","_g",3)+
            "\nRotation · X / Y / Z  (°/s)\n"+axes(row,"g","_dps",2);
        right="Touch     "+direction(row,"held_command")+
            "\nESP sent     "+direction(row,"s3_tx")+
            "\nCommand ACK     "+val(row,"ack_no")+
            "\nESP ready     "+val(row,"drive_ready")+
            "\nButton pressed     "+val(row,"stop_pressed")+
            "\nStop latched     "+val(row,"stop_latched")+
            "\nBuzzer active     "+val(row,"buzzer_on")+
            "\n\nUNO return     "+val(row,"uno_link")+
            "\nSample age     "+val(row,"uno_age_ms"," ms",0)+
            "\nUART active     "+val(row,"uart_ok")+
            "\nUNO received     "+direction(row,"uno_rx")+
            "\nUNO output     "+direction(row,"uno_out")+
            "\nPWM · L / R     "+val(row,"left_pwm")+" / "+val(row,"right_pwm")+
            "\nRelease needed     "+val(row,"release_needed");
    }
    static String route(SamplePage reference,int step) throws Exception {
        String order=step>0?".asc":".desc", op=step>0?"gt.":"lt.";
        String path="/rest/v1/etadrive_samples?select=*"+BoardLink.historyFilter();
        if (step!=0 && reference!=null) {
            String t=URLEncoder.encode(reference.instant,"UTF-8");
            path+="&or=(captured_at."+op+t+",and(captured_at.eq."+t+",sample_no."+op+reference.seq+
                "),and(captured_at.eq."+t+",sample_no.eq."+reference.seq+",sample_id."+op+reference.sampleId+"))";
        }
        return path+"&order=captured_at"+order+",sample_no"+order+",sample_id"+order+"&limit=1";
    }
}
