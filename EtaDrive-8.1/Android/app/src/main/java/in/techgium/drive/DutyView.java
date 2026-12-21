package in.techgium.drive;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** The actual PWM values reported by the UNO, independent of the phone's request. */
final class DutyView extends View {
    private int l=-1,r=-1;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    DutyView(Context context) {
        super(context);
        dp=getResources().getDisplayMetrics().density;
        ink.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
        setContentDescription("Motor PWM unavailable");
    }
    void update(int left,int right) {
        if(left==l && right==r) return;
        l=left;r=right;
        setContentDescription(l<0?"Motor PWM unavailable":"Left PWM "+l+", right PWM "+r);
        invalidate();
    }
    @Override protected void onDraw(Canvas canvas) {
        float w=getWidth(),h=getHeight();
        if(w<60*dp || h<20*dp)return;
        float x=10*dp;
        float title=Math.min(11*dp,Math.min(w*.101f,h*.19f));
        ink.setTextSize(title);
        ink.setColor(Board.MUTE);
        ink.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("MOTOR PWM",w/2,h*.26f,ink);
        for(int i=0;i<2;i++) {
            float start=i==0?x:w/2+4*dp;
            float end=i==0?w/2-4*dp:w-x;
            int v=i==0?l:r;
            int color=v>0?Board.ACCENT:v<0?Board.MUTE:Color.WHITE;
            ink.setTextSize(Math.min(17*dp,Math.min(w*.102f,h*.28f)));
            ink.setColor(color);
            canvas.drawText((i==0?"L  ":"R  ")+(v<0?"—":Integer.toString(v)),(start+end)/2,h*.64f,ink);
            ink.setColor(Board.LINE);
            canvas.drawRoundRect(start,h*.78f,end,h*.85f,4*dp,4*dp,ink);
            ink.setColor(color);
            if(v>0)canvas.drawRoundRect(start,h*.78f,start+(end-start)*v/255f,h*.85f,4*dp,4*dp,ink);
        }
    }
}
