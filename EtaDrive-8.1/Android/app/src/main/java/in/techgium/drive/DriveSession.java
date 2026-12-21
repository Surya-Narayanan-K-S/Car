package in.techgium.drive;

import java.util.Arrays;

/** Only the UI thread touches this state. There is never a queue of directions. */
final class DriveSession {
    final String runId=BoardLink.sessionId();
    long readingNo, lastSampleUtc;
    int lastKind;
    final Trend trend=new Trend();
    long statusAge(long now) { return now-lastFeedback; }
    Protocol.Report report, lastDrive;
    Protocol.Wheel lastDriveWheel;
    long lastDriveAt;
    private int sequence, stopSequence;
    private long lastFeedback, lastWrite, lastMotion, awaitingSince;
    private boolean busy, seenUno;
    private char pending;
    char held;

    Protocol.Motion motion;
    Protocol.Wheel wheel;
    long lastMotionPage, lastWheelPage;
    boolean live(long now) {return report!=null && now-lastFeedback < 500;}
    boolean motionLive(long now) {return live(now) && motion!=null && now-lastMotionPage<850;}
    boolean wheelLive(long now) {return live(now) && wheel!=null && now-lastWheelPage<850;}
    boolean unoLive(long now) {
        return wheelLive(now) && report.hasUno && wheel.hasUno &&
            now-lastWheelPage+wheel.ageMs < 850;
    }
    enum ReturnLink { OFFLINE, WAITING, ONE_WAY, LIVE, LOST }
    ReturnLink returnLink(long now) {
        if(!live(now)) return ReturnLink.OFFLINE;
        if(unoLive(now)) return ReturnLink.LIVE;
        if(seenUno) return ReturnLink.LOST;
        return report.hasUno?ReturnLink.WAITING:ReturnLink.ONE_WAY;
    }
    void accept(byte[] bytes, long now) {
        // Only a primary status packet can refresh the motor-control heartbeat.
        if(bytes.length==20 && bytes[0]==0x32) {
            if(report!=null) {motion=new Protocol.Motion(bytes); lastMotionPage=now;}
            return;
        }
        if(bytes.length==20 && bytes[0]==0x33) {
            if(report!=null) {
                wheel=new Protocol.Wheel(bytes);
                lastWheelPage=now;
                if(unoLive(now)) seenUno=true;
                if(held!=0 && blocked(now)) stop();
                if(report.tx!='S' && unoLive(now) && wheel.rx==report.tx) {
                    lastDriveWheel=wheel;
                }
            }
            return;
        }
        Protocol.Report next = new Protocol.Report(bytes);
        if (report == null) {
            pending = 'S'; // Require a verified stop handshake on every connection.
        } else {
            if (!Arrays.equals(next.nonce, report.nonce) || next.ack < report.ack ||
                next.ack > sequence) throw new IllegalArgumentException("Session changed");
            if (held != 0 && (!next.ready || now-lastFeedback >= 350)) stop();
        }
        report = next;
        lastFeedback = now;
        if(unoLive(now)) seenUno=true;
        if (next.tx!='S') {
            lastDrive=next;
            lastDriveAt=now;
            lastDriveWheel=unoLive(now) && wheel.rx==next.tx ? wheel : null;
        }
        if(held!=0 && blocked(now)) stop();
    }
    // The guard itself runs on the UNO, including with no return wire.
    // A reported fault also cancels the phone's held direction.
    private boolean blocked(long now) {
        // A genuinely one-way installation still has the UNO's local front guard.
        // Once feedback has been seen, a lost return path cancels the hold.
        if (!unoLive(now)) return seenUno || (report!=null && report.hasUno);
        return !wheel.uart || wheel.release || wheel.range!=3;
    }
    boolean confirmed() {
        return report != null && pending == 0 && stopSequence > 0 && report.ack >= stopSequence;
    }
    boolean ready(long now) {
        return confirmed() && report.ready && now-lastFeedback < 350 && !blocked(now);
    }
    boolean press(char dir, long now) {
        if (held != 0 || !ready(now) || "FBLR".indexOf(dir)<0) return false;
        held = dir;
        lastMotion = now - 120;
        return true;
    }
    void stop() {
        held = 0;
        if (report != null) pending = 'S';
    }
    void clearLatch() {
        if (confirmed() && report.latched && !report.pressed && held == 0) pending = 'X';
    }
    void completed() { busy = false; }

    // Returns null when no write is due. No missed heartbeat restarts motion.
    byte[] poll(long now) {
        if (report == null) return null;
        if (now-lastFeedback >= 950 || (busy && now-lastWrite >= 650))
            throw new IllegalStateException("Bluetooth link timed out");
        if (stopSequence != 0 && report.ack < stopSequence && now-awaitingSince >= 1800)
            throw new IllegalStateException("Check the matching BLE sketch");
        if (held != 0 && (!ready(now) || now-lastMotion >= 350)) stop();
        if (busy) return null;
        char next = pending;
        if (next == 0) {
            if (held == 0 || now-lastMotion < 120) return null;
            next = held;
            lastMotion = now;
        } else {
            pending = 0;
            stopSequence = sequence+1;
            awaitingSince = now;
        }
        busy = true;
        lastWrite = now;
        return Protocol.encode(report.nonce, ++sequence, next);
    }
}
