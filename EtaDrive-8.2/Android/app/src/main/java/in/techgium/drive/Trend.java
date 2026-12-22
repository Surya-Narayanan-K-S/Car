package in.techgium.drive;

/** A 30 second rolling strip. NaN explicitly leaves a gap for an unavailable reading. */
final class Trend {
    static final int CAPACITY=224;
    static final long WINDOW_MS=30000;
    final long[] time=new long[CAPACITY];
    final float[] rpm=new float[CAPACITY], cm=new float[CAPACITY];
    int next, count;
    void add(DriveSession s, long now) {
        time[next]=now;
        rpm[next]=s.live(now) && Reading.measured(s.report.quality)?s.report.rpm:Float.NaN;
        cm[next]=s.unoLive(now) && s.wheel.range!=0?s.wheel.mm/10f:Float.NaN;
        next=(next+1)%CAPACITY;
        count=Math.min(count+1,CAPACITY);
    }
    int index(int ordinal) {return (next-count+ordinal+CAPACITY)%CAPACITY;}
}
