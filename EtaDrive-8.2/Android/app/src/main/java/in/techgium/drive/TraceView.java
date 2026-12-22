package in.techgium.drive;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Each strip uses its own zero baseline and the scale printed at the left. */
final class TraceView extends View {
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private Trend series;
    private long now;
    private final boolean speed;
    TraceView(Context context,boolean rpm) {
        super(context);
        dp=getResources().getDisplayMetrics().density;
        speed=rpm;
        ink.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        ink.setTextSize(11*dp);
        ink.setStrokeCap(Paint.Cap.ROUND);
        setContentDescription(rpm?"Wheel RPM over the last 30 seconds":"Front distance over the last 30 seconds");
    }
    void update(Trend data,long at) {series=data;now=at;invalidate();}
    @Override protected void onDraw(Canvas canvas) {
        if(series==null) return;
        float[] values=speed?series.rpm:series.cm;
        long start=now-Trend.WINDOW_MS;
        int count=0;
        float max=0;
        for (int n=0;n<series.count;n++) {
            int i=series.index(n);
            if(series.time[i]<start || Float.isNaN(values[i]))continue;
            max=Math.max(max,values[i]);count++;
        }
        int scale=Math.max(50,50*(int)Math.ceil(max/50));
        float left=62*dp,top=8*dp,base=getHeight()-8*dp,w=getWidth()-left-4*dp,h=base-top;
        if(w<=0 || h<=0) return;
        ink.setColor(Board.LINE);ink.setStrokeWidth(dp);
        for(int n=0;n<=6;n++)canvas.drawLine(left+w*n/6,top,left+w*n/6,base,ink);
        for(int n=0;n<=2;n++)canvas.drawLine(left,top+h*n/2,left+w,top+h*n/2,ink);
        ink.setColor(Board.MUTE);
        canvas.drawText(count>0?Integer.toString(scale):"—",0,top+4*dp,ink);
        canvas.drawText("0",0,base+3*dp,ink);
        ink.setColor(speed?Board.ACCENT:Board.SECONDARY);
        canvas.drawText(speed?"RPM":"cm",0,top+h*.5f+4*dp,ink);
        if(count==0){
            ink.setColor(Board.MUTE);
            canvas.drawText(speed?"Waiting for wheel pulses":"Waiting for a valid echo",left+9*dp,top+h*.5f+4*dp,ink);
            return;
        }
        ink.setStrokeWidth(2*dp);
        long last=-1;
        float px=0,py=0;
        for(int n=0;n<series.count;n++) {
            int i=series.index(n);
            long t=series.time[i];
            if(t<start || Float.isNaN(values[i])) { last=-1;continue; }
            float x=left+w*(t-start)/Trend.WINDOW_MS;
            float y=base-h*values[i]/scale;
            ink.setColor(!speed && values[i]<=25 ? 0xffff817d : speed?Board.ACCENT:Board.SECONDARY);
            if(last>=0 && t-last<480) canvas.drawLine(px,py,x,y,ink);
            else canvas.drawCircle(x,y,1.6f*dp,ink);
            last=t;px=x;py=y;
        }
        if(last>=0)canvas.drawCircle(px,py,3*dp,ink);
    }
}
