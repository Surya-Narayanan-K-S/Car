package in.techgium.drive;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** BLE packets are 20 bytes so the default ATT MTU works. */
final class Protocol {
    static final UUID SERVICE = UUID.fromString("0c2ab100-e543-4b54-9429-89d380fe6411");
    static final UUID COMMAND = UUID.fromString("0c2ab101-e543-4b54-9429-89d380fe6411");
    static final UUID REPORT = UUID.fromString("0c2ab102-e543-4b54-9429-89d380fe6411");
    static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private static final String KEY = "678b71cc6057cb4c7d0ab6ae7d639d27fe90b91a1ee8d6bd5b148d61c4a8159e";

    static int u16(byte[] b, int i) {
        return (b[i] & 255) | ((b[i+1] & 255) << 8);
    }
    static final class Report {
        final byte[] nonce;
        final int ack;
        final boolean ready, latched, pressed, imu, buzzer, hasUno, wroom;
        final int quality;
        final char tx;
        final float rpm, kmh;
        Report(byte[] b) {
            if (b.length != 20 || b[0] != 0x22 || "FBLRS".indexOf(b[2]) < 0)
                throw new IllegalArgumentException("Incompatible board");
            latched = (b[1] & 1) != 0;
            pressed = (b[1] & 2) != 0;
            imu = (b[1] & 4) != 0;
            ready = (b[1] & 8) != 0 && !latched && !pressed;
            tx = (char)b[2];
            quality = b[3] & 255;
            buzzer = (b[1] & 16) != 0;
            hasUno = b[19] == 1;
            wroom = (b[1] & 32) != 0;
            rpm = u16(b,4) / 10.0f;
            kmh = u16(b,6) / 100.0f;
            nonce = Arrays.copyOfRange(b,8,16);
            ack = u16(b,16) | ((b[18] & 255) << 16);
        }
    }
    static long u32(byte[] b,int i) {
        return u16(b,i) | ((long)u16(b,i+2) << 16);
    }
    static final class Motion {
        final int address;
        final float[] acceleration = new float[3], rotation = new float[3];
        final float chipC;
        final long pulseTotal;
        Motion(byte[] b) {
            address = b[1]&255;
            for(int i=0;i<3;i++) {
                acceleration[i]=(short)u16(b,2+2*i)/16384f;
                rotation[i]=(short)u16(b,10+2*i)/131f;
            }
            chipC=(short)u16(b,8)/340f + 36.53f;
            pulseTotal=u32(b,16);
        }
    }
    static final class Wheel {
        final boolean hasUno, uart, release;
        final char rx, out;
        final int left, right, range, mm, windowMs, ageMs;
        final long edges, glitches;
        Wheel(byte[] b) {
            hasUno=(b[1]&128)!=0;
            uart=(b[1]&8)!=0;
            release=(b[1]&4)!=0;
            range=b[1]&3;
            rx=(char)b[2]; out=(char)b[3];
            left=b[4]&255; right=b[5]&255;
            mm=u16(b,6);
            edges=u32(b,8);
            glitches=u32(b,12);
            windowMs=u16(b,16);
            ageMs=u16(b,18);
        }
        String rangeText() {
            if (!hasUno) return "No range";
            if (range==0) return "No echo";
            if (range==1) return "Obstacle nearby";
            if (range==2) return "Waiting for two readings ≥30 cm";
            return "Front clear";
        }
    }
    static byte[] encode(byte[] nonce, int sequence, char command) {
        if (nonce.length != 8 || sequence <= 0 || sequence > 0xFFFFFF ||
            "FBLRSX".indexOf(command)<0) throw new IllegalArgumentException("Invalid control packet");
        byte[] packet = new byte[20];
        packet[0]=(byte)command;
        for (int i=0; i<3; ++i) packet[i+1]=(byte)(sequence >> (8*i));
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(KEY.getBytes(StandardCharsets.US_ASCII), "HmacSHA256"));
            mac.update(nonce);
            mac.update(packet,0,4);
            System.arraycopy(mac.doFinal(),0,packet,4,16);
            return packet;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
    private Protocol() {}
}
