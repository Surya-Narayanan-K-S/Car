package in.techgium.drive;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

/** Rotary rim plus a left/right thumb drag across the hub. */
final class SteeringWheel extends View {
    interface Driver {
        boolean available();
        boolean press(char turn);
        void stop();
    }
    private final Driver driver;
    private final SteeringGesture gesture=new SteeringGesture();
    private int finger=-1;
    private float cx,cy,radius;
    private static final int MINT=Board.ACCENT, ICE=0xffddedea;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path spoke=new Path(), arrow=new Path();
    private final RectF rim=new RectF(-81,-81,81,81);
    private final RectF scale=new RectF(-99,-99,99,99);
    private final LinearGradient metal=new LinearGradient(0,-21,0,24,
        new int[]{0xffb3c1bc,0xff728282,0xff435456},null,Shader.TileMode.CLAMP);
    private final LinearGradient grip=new LinearGradient(0,-88,0,91,
        new int[]{0xff526163,0xff314146,0xff1c282d},null,Shader.TileMode.CLAMP);
    private final RadialGradient hub=new RadialGradient(-6,-10,44,0xff38474b,0xff142125,Shader.TileMode.CLAMP);
    SteeringWheel(Context context,Driver driver) {
        super(context);
        this.driver=driver;
        setContentDescription("Steering wheel. Drag the centre left or right. Release to stop.");
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeJoin(Paint.Join.ROUND);
        spoke.moveTo(17,-15);spoke.lineTo(76,-10);spoke.lineTo(78,8);
        spoke.lineTo(54,10);spoke.quadTo(40,12,22,26);spoke.close();
        arrow.moveTo(-5,-8);arrow.lineTo(3,0);arrow.lineTo(-5,8);
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh) {
        super.onSizeChanged(w,h,ow,oh);
        cx=w*.5f;cy=h*.5f;radius=Math.min(w*.422f,h*.436f);
    }
    void reset() {
        if(!gesture.active() && finger<0) return;
        gesture.cancel();finger=-1;
        if(getParent()!=null) getParent().requestDisallowInterceptTouchEvent(false);
        invalidate();
    }
    void update(boolean usable,char held) {
        if(!usable || (gesture.direction()!=0 && held!=gesture.direction())) reset();
        setEnabled(usable);
        setAlpha(usable?1f:.52f);
    }
    private void finish() {
        boolean stop=gesture.direction()!=0;
        reset();
        if(stop) driver.stop();
    }
    private boolean inside(float x,float y) {
        return x>=0 && x<getWidth() && y>=0 && y<getHeight();
    }
    @SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e) {
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN) {
            if(!isEnabled() || !driver.available() || radius<=0 || e.getPointerCount()!=1 ||
               !gesture.begin((e.getX()-cx)/radius,(e.getY()-cy)/radius)) return false;
            finger=e.getPointerId(0);
            getParent().requestDisallowInterceptTouchEvent(true);
            invalidate();
            return true;
        }
        if(finger<0) return true;
        if(action!=MotionEvent.ACTION_MOVE || e.getPointerCount()!=1 || e.getPointerId(0)!=finger) {
            finish();
            return true;
        }
        for(int i=0;i<=e.getHistorySize();i++) {
            boolean last=i==e.getHistorySize();
            float x=last?e.getX():e.getHistoricalX(i);
            float y=last?e.getY():e.getHistoricalY(i);
            if(!inside(x,y)) {finish();break;}
            char old=gesture.direction();
            char now=gesture.move((x-cx)/radius,(y-cy)/radius);
            if(!gesture.active()) {
                reset();
                if(old!=0) driver.stop();
                break;
            }
            if(now!=0 && old==0 && !driver.press(now)) {reset();break;}
        }
        invalidate();
        return true;
    }
    private Paint line(int color,float width) {
        ink.setShader(null);ink.setStyle(Paint.Style.STROKE);
        ink.setColor(color);ink.setStrokeWidth(width);return ink;
    }
    private Paint fill(int color) {
        ink.setShader(null);ink.setStyle(Paint.Style.FILL);ink.setColor(color);return ink;
    }
    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if(radius<=0)return;
        float tilt=gesture.rotation();
        char turn=gesture.direction();
        c.save();
        c.translate(cx,cy);c.scale(radius/92f,radius/92f);
        c.drawCircle(0,1,93,fill(0xff10191e));
        c.drawArc(scale,-175,170,false,line(0xff35484c,1.7f));
        for(int n=-8;n<=8;n++) {
            c.save();c.rotate(n*10);
            c.drawLine(0,-99,0,n%4==0?-104:-101,line(n==0?ICE:0xff697b7c,1.4f));
            c.restore();
        }
        if(tilt!=0) c.drawArc(scale,-90,tilt,false,line(turn==0?ICE:MINT,3.4f));
        for(int side=-1;side<=1;side+=2) {
            c.save();c.translate(side*102,0);c.scale(side,1);
            c.drawPath(arrow,line(turn==(side==1?'R':'L')?MINT:0xff96a9a8,3));
            c.restore();
        }
        c.save();c.rotate(tilt);
        for(int a=0;a<3;a++) {
            c.save();
            if(a==1)c.scale(-1,1);
            if(a==2){c.rotate(90);c.scale(1,.72f);}
            fill(ICE).setShader(metal);c.drawPath(spoke,ink);
            c.drawLine(38,0,68,0,line(0xff1a282a,7));
            c.drawLine(41,-1,66,-1,line(0xff536164,1));
            c.restore();
        }
        c.drawCircle(0,1,81,line(0xff080d10,24));
        line(ICE,21).setShader(grip);c.drawCircle(0,0,81,ink);
        c.drawCircle(0,0,91,line(0xff69777b,1));
        c.drawCircle(0,0,71,line(0xff43545a,1.4f));
        for(int i=0;i<2;i++) {
            c.save();c.rotate(i*180);
            c.drawArc(rim,-25,50,false,line(0xff1a262b,19));
            for(int a=-24;a<=24;a+=6) {
                c.save();c.rotate(a);c.drawLine(77,0,84,0,line(0xff415156,1.4f));c.restore();
            }
            c.restore();
        }
        c.drawRoundRect(-5,-92,5,-70,2,2,fill(MINT));
        c.drawCircle(0,0,34,fill(0xff10191c));
        fill(ICE).setShader(hub);c.drawCircle(0,0,31,ink);
        c.drawCircle(0,0,31,line(turn==0?0xff5e7173:MINT,1.5f));
        c.restore();
        // The hub label stays upright so the requested turn remains readable.
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
        ink.setTextSize(turn==0?12:turn=='R'?13:15);
        c.drawText(turn==0?"DRAG":turn=='L'?"LEFT":"RIGHT",0,4.6f,fill(turn==0?ICE:MINT));
        c.restore();
    }
}
