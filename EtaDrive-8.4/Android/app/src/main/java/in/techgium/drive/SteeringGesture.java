package in.techgium.drive;

/**
 * Units are fractions of the wheel radius. Touching down alone never drives.
 * One gesture can request at most one direction, with a neutral band to stop.
 */
final class SteeringGesture {
    static final float ENGAGE=16f, RELEASE=7f, LIMIT=85f;
    private float x0, bearing, delta;
    private boolean onRim, tracking;
    private char turn;

    private static float angle(float x,float y) {
        return (float)Math.toDegrees(Math.atan2(y,x));
    }
    boolean begin(float x,float y) {
        cancel();
        float rr=x*x+y*y;
        if(!Float.isFinite(rr) || rr>1.14f*1.14f) return false;
        tracking=true;
        x0=x;
        onRim=rr>=.55f*.55f;
        bearing=angle(x,y);
        return true;
    }
    char move(float x,float y) {
        float rr=x*x+y*y;
        if(!tracking || !Float.isFinite(rr) || rr>1.48f*1.48f ||
                (onRim && rr<.32f*.32f)) return cancel();
        if(onRim) {
            float b=angle(x,y);
            float d=b-bearing;
            if(d>180) d-=360;
            if(d< -180) d+=360;
            // Reject an ambiguous jump across the rim.
            if(Math.abs(d)>105f) return cancel();
            delta+=d;
            bearing=b;
        } else {
            // Horizontal thumb drag on the hub. Right is clockwise.
            delta=(x-x0)*93f;
        }
        delta=Math.max(-LIMIT,Math.min(LIMIT,delta));
        if((turn=='L' && delta>=-RELEASE) || (turn=='R' && delta<=RELEASE)) return cancel();
        if(turn==0 && Math.abs(delta)>=ENGAGE) turn=delta<0?'L':'R';
        return turn;
    }
    float rotation() { return delta; }
    boolean active() { return tracking; }
    char direction() { return turn; }
    char cancel() {
        tracking=false;
        delta=0;
        turn=0;
        return 0;
    }
}
