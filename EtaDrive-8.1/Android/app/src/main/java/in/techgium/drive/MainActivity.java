package in.techgium.drive;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class MainActivity extends Activity {
    TextView peerLine,peerDetail; String previousRisk="";
    static final int BG=Board.BG, CARD=Board.CARD, TILE=Board.TILE, LINE=Board.LINE,
        TEXT=0xfff3f7f4, MUTE=Board.MUTE, LIME=Board.ACCENT, RED=0xffff8076, DARK=Board.DARK;
    static final String DIRECTIONS = "FB";
    SteeringWheel steering;
    boolean cancelTouches;
    final TextView[] controls = new TextView[2];
    Radio radio;
    TextView status, action, description, tx, speed, rpm, front, reset, pulseInfo, help;
    TextView driveHint, motorOut, zeroCount, pulseCounter, measuredCount, sampleInfo;
    TextView leftValue, rightValue, receive, guard, mpuState, temp, switchState, buzzer;
    TextView[] accelerometer=new TextView[3], gyro=new TextView[3];
    long zero=-1;
    DriveSession countSession;
    static final int GOLD=0xffffca7d, SKY=Board.SECONDARY;
    boolean resumed, permissionPending;
    LinearLayout main, ribbonBar;
    Dialog dialog,cloudDialog;
    TextView rpmTop, speedTop, cmTop, pathTop, driveTop, imuTop;
    TextView boardInfo,bleInfo,heldInfo,ackInfo,permitInfo,unoInfo,uartInfo,releaseInfo,
        packetInfo,elapsedInfo,samples,lockInfo,cloudInfo,bootPins;
    TraceView rpmTrace,rangeTrace;
    DutyView duty;
    final java.text.SimpleDateFormat sampleTime=new java.text.SimpleDateFormat("HH:mm:ss.SSS",Locale.US);
    long shownTime;
    
    private boolean noOverlay() {return cloudDialog==null && !dialog.isShowing();}
    TextView dataLink, age, totalCount, previous, encoderPin;
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int fill,int border,int corner) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(corner));
        if (border != 0) g.setStroke(dp(1),border);
        return g;
    }
    private LinearLayout box(int orientation) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(orientation);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private void add(LinearLayout parent, View v, int width, int height, float weight, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
            width > 0 ? dp(width) : width, height > 0 ? dp(height) : height, weight);
        p.topMargin=dp(top);
        parent.addView(v,p);
    }
    private TextView label(String s,float size,int color,boolean bold) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        v.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif",
            bold ? Typeface.BOLD : Typeface.NORMAL));
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }
    private TextView button(String name, int fill, int color) {
        TextView v=label(name,15,color,true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(shape(fill,0,15));
        v.setClickable(true);
        v.setFocusable(true);
        v.setPadding(dp(6),0,dp(6),0);
        v.setStateListAnimator(null);
        return v;
    }
    private TextView metric(LinearLayout row, String name) {
        LinearLayout col = box(LinearLayout.VERTICAL);
        add(row,col,0,-2,1,0);
        TextView title=label(name,10,MUTE,true);
        title.setLetterSpacing(0.07f);
        title.setGravity(Gravity.CENTER);
        add(col,title,-1,-2,0,0);
        TextView val=label("—",18,TEXT,true);
        val.setGravity(Gravity.CENTER);
        add(col,val,-1,-2,0,5);
        return val;
    }


    // Direction glyphs use canvas paths so the same controls fit short screens
    // and phones with a large display cutout, without relying on emoji fonts.
    private final class DriveKey extends TextView {
        final int index;
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        DriveKey(int index,String name) {
            super(MainActivity.this);
            this.index=index;
            setText(name);
            setGravity(Gravity.CENTER);
            setContentDescription(index<0?"Stop":"Hold to drive "+name);
            setFocusable(index<0);
            setClickable(true);
            pen.setStrokeCap(Paint.Cap.ROUND);
            pen.setStrokeJoin(Paint.Join.ROUND);
            pen.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
            if(index<0) {
                setBackground(shape(RED,0,21));
                setTextColor(0xff391510);
            }
        }
        @Override protected void onDraw(Canvas c) {
            float w=getWidth(),h=getHeight();
            boolean horizontal=index>=0 && w>dp(145) && h<dp(120);
            String caption=getText().toString();
            float size=Math.min(dp(index<0?21:17),Math.min(h*0.31f,w*(horizontal?0.14f:0.21f)));
            pen.setTextSize(size);
            pen.setColor(getCurrentTextColor());
            float tw=pen.measureText(caption);
            float radius=Math.min(dp(22), Math.min(w*0.17f,h*(horizontal?0.21f:0.14f)));
            float gap=Math.min(dp(13),h*0.09f);
            float x=horizontal?(w-tw-gap)/2f:w/2f;
            float y=horizontal?h/2f:(h-gap-size)/2f;
            c.save();
            c.translate(x,y);
            if(index<0) {
                pen.setStyle(Paint.Style.FILL);
                c.drawRoundRect(-radius,-radius,radius,radius,radius*.2f,radius*.2f,pen);
            } else {
                c.rotate(index==1?180:0);
                pen.setStrokeWidth(Math.max(2f,radius*0.22f));
                pen.setStyle(Paint.Style.STROKE);
                c.drawLine(0,radius,0,-radius,pen);
                Path tip=new Path();
                tip.moveTo(-radius*.84f,-radius*.14f);
                tip.lineTo(0,-radius);
                tip.lineTo(radius*.84f,-radius*.14f);
                c.drawPath(tip,pen);
            }
            c.restore();
            pen.setStyle(Paint.Style.FILL);
            float labelY=horizontal?y:y+radius+gap+size/2f;
            c.drawText(caption,horizontal?x+radius+gap:(w-tw)/2f,
                    labelY-(pen.ascent()+pen.descent())/2f,pen);
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private void pad(LinearLayout parent, int index, String text) {
        DriveKey v=new DriveKey(index,text);
        if(index>=0) {
            controls[index]=v;
            final char cmd=DIRECTIONS.charAt(index);
            v.setOnTouchListener((view,event)->{
                int a=event.getActionMasked();
                if (a==MotionEvent.ACTION_DOWN) {
                    if (resumed && hasWindowFocus() && noOverlay() &&
                            radio.session.press(cmd,Radio.now())) {
                        view.getParent().requestDisallowInterceptTouchEvent(true);
                        radio.pump();
                        render();
                    }
                } else if(a==MotionEvent.ACTION_UP || a==MotionEvent.ACTION_CANCEL ||
                         a==MotionEvent.ACTION_POINTER_DOWN || event.getPointerCount()>1 ||
                         event.getX()<0 || event.getX()>=view.getWidth() ||
                         event.getY()<0 || event.getY()>=view.getHeight()) {
                    if (radio.session.held==cmd) halt();
                }
                return true;
            });
        } else {
            v.setOnTouchListener((view,e)->{
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN) halt();
                return true;
            });
            v.setOnClickListener(view->halt());
        }
        boolean stack=parent.getOrientation()==LinearLayout.VERTICAL;
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(stack?-1:0,stack?0:-1,1);
        params.setMargins(dp(4),dp(4),dp(4),dp(4));
        parent.addView(v,params);
    }
    private LinearLayout card(LinearLayout parent) {
        LinearLayout l=box(LinearLayout.VERTICAL);
        l.setBackground(shape(CARD,LINE,19));
        l.setPadding(dp(12),dp(10),dp(12),dp(10));
        add(parent,l,-1,-2,0,9);
        return l;
    }
    private TextView line(LinearLayout parent, String key) {
        LinearLayout row=box(LinearLayout.HORIZONTAL);
        add(parent,row,-1,-2,0,6);
        add(row,label(key,12,MUTE,false),0,-2,1,0);
        TextView value=label("—",13,TEXT,true);
        value.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        add(row,value,0,-2,1.7f,0);
        return value;
    }
    private void axes(LinearLayout parent,String title,TextView[] series) {
        LinearLayout row=box(LinearLayout.HORIZONTAL);
        add(parent,row,-1,-2,0,6);
        add(row,label(title,12,MUTE,true),0,-2,1.28f,0);
        for (int i=0;i<3;i++) {
            TextView number=label(series==null?new String[]{"X","Y","Z"}[i]:"—",
                                  series==null?10:13,series==null?MUTE:TEXT,true);
            number.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            if (series!=null) {
                series[i]=number;
                number.setSingleLine(true);
                number.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            add(row,number,0,series==null?14:19,1,0);
        }
    }
    private void fit(TextView v,int min,int max) {
        v.setMaxLines(1);
        v.setAutoSizeTextTypeUniformWithConfiguration(min,max,1,android.util.TypedValue.COMPLEX_UNIT_SP);
    }
    private void gap(LinearLayout row,int width) { add(row,new Space(this),width,1,0,0); }

    private TextView dash(LinearLayout row,String title,int color) {
        LinearLayout cell=box(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        add(row,cell,0,-1,1,0);
        TextView t=label(title,10,MUTE,true);
        t.setGravity(Gravity.CENTER);fit(t,8,11);
        add(cell,t,-1,14,0,0);
        TextView number=label("—",19,color,true);
        number.setGravity(Gravity.CENTER);fit(number,10,20);
        add(cell,number,-1,25,0,0);
        return number;
    }
    private EditText field(LinearLayout col,String hint,String initial,int type) {
        EditText in=new EditText(this);
        in.setBackground(shape(TILE,LINE,11));in.setTextColor(TEXT);in.setTextSize(14);
        in.setHintTextColor(MUTE);in.setHint(hint);in.setSingleLine(true);
        in.setInputType(type);in.setText(initial);in.setSaveEnabled(false);
        in.setPadding(dp(12),0,dp(12),0);
        in.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        add(col,in,-1,46,0,6);
        return in;
    }
    private final class SavedSamples {
        final CloudStore log;
        final Dialog owner;
        final TextView location,title,first,second,note,older,newer,latest;
        boolean remote,loading;
        int id;
        SamplePage current;
        String user;
        SavedSamples(LinearLayout body,CloudStore store,Dialog dialog) {
            owner=dialog;log=store;user=log.user;remote=!user.isEmpty();
            LinearLayout card=card(body);
            LinearLayout head=box(LinearLayout.HORIZONTAL);
            location=label("",15,TEXT,true);
            fit(location,10,15);
            add(head,location,0,-1,1,0);
            latest=button("Latest",LIME,DARK);older=button("Older",TILE,TEXT);newer=button("Newer",TILE,TEXT);
            for(TextView v:new TextView[]{older,newer,latest}){
                fit(v,10,14);gap(head,5);add(head,v,68,44,0,0);
            }
            add(card,head,-1,45,0,0);
            note=label("",12,MUTE,false);add(card,note,-1,-2,0,4);
            title=label("",13,SKY,true);add(card,title,-1,-2,0,8);
            LinearLayout values=box(LinearLayout.HORIZONTAL);values.setGravity(Gravity.TOP);
            first=label("",13,TEXT,false);second=label("",13,TEXT,false);
            first.setLineSpacing(dp(4),1);second.setLineSpacing(dp(4),1);
            add(values,first,0,-2,1,0);gap(values,8);add(values,second,0,-2,1,0);
            add(card,values,-1,-2,0,7);
            latest.setOnClickListener(v->load(0));
            older.setOnClickListener(v->load(-1));newer.setOnClickListener(v->load(1));
            location.setOnClickListener(v->{if(!loading && !log.user.isEmpty())reset(!remote);});
            reset(remote);
        }
        void accountChanged() {
            if(!user.equals(log.user)){user=log.user;reset(!user.isEmpty());}
        }
        void reset(boolean synced) {
            ++id;current=null;remote=synced;loading=false;
            title.setText("");first.setText("");second.setText("");
            location.setText(remote?"Synced  ▾":user.isEmpty()?"Phone queue":"Phone queue  ▾");
            location.setTextColor(user.isEmpty()?TEXT:LIME);
            load(0);
        }
        void state() {
            latest.setEnabled(!loading);older.setEnabled(current!=null && !loading);newer.setEnabled(current!=null && !loading);
            for(TextView v:new TextView[]{older,newer,latest})v.setAlpha(v.isEnabled()?1:.45f);
        }
        void load(int step) {
            if(loading || (current==null && step!=0))return;
            loading=true;state();note.setText("Loading saved sample…");
            final int request=++id;
            log.browse(remote,current,step,(page,why)->{
                if(request!=id || cloudDialog!=owner || isFinishing() || isDestroyed())return;
                loading=false;
                if(page!=null) {
                    current=page;
                    title.setText(page.title);
                    first.setText(page.left);second.setText(page.right);
                }
                String hint=user.isEmpty()?"Pending uploads · local time":"Tap the source to switch between synced and pending samples · local time";
                note.setText(why.isEmpty()?hint:why+"  "+hint);
                state();
            });
        }
    }
    private void showCloud() {
        if(cloudDialog!=null || dialog.isShowing()) return;
        halt();
        CloudStore log=CloudStore.get(this);
        Dialog win=new Dialog(this);
        cloudDialog=win;
        win.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel=box(LinearLayout.VERTICAL);
        panel.setBackground(shape(BG,LINE,20));
        panel.setPadding(dp(16),dp(8),dp(16),dp(10));
        LinearLayout head=box(LinearLayout.HORIZONTAL);
        TextView heading=label(Board.LABEL+"   /   Supabase",18,TEXT,true);
        fit(heading,10,18);add(head,heading,0,-1,1,0);
        TextView sync=button("Sync now",LIME,DARK);
        sync.setOnClickListener(v->log.refresh());
        add(head,sync,100,44,0,0);gap(head,8);
        TextView close=button("Close",TILE,TEXT);
        close.setOnClickListener(v->win.dismiss());add(head,close,76,44,0,0);
        add(panel,head,-1,46,0,0);
        TextView note=label("",13,SKY,true);
        add(panel,note,-1,-2,0,5);
        ScrollView scroll=new ScrollView(this);
        add(panel,scroll,-1,0,1,3);
        LinearLayout body=box(LinearLayout.VERTICAL);
        scroll.addView(body,new FrameLayout.LayoutParams(-1,-2));
        SavedSamples savedSamples=new SavedSamples(body,log,win);
        LinearLayout history=card(body);
        add(history,label(Board.MODEL+" uploads   /   UTC",14,TEXT,true),-1,-2,0,0);
        TextView rows=label("",13,MUTE,false);
        rows.setLineSpacing(dp(5),1);add(history,rows,-1,-2,0,6);
        TextView account=label("",12,MUTE,false);
        add(history,account,-1,-2,0,6);
        TextView logout=button("Sign out on this phone",TILE,TEXT);
        logout.setOnClickListener(v->log.signOut());
        add(history,logout,-1,46,0,10);
        LinearLayout form=card(body);
        add(form,label("Gintani   /   "+Board.LABEL,15,TEXT,true),-1,-2,0,0);
        add(form,label("Sign in with a Gintani app account. This uploads locally saved and future readings to your account.",13,MUTE,false),-1,-2,0,6);
        add(form,label(CloudStore.DEFAULT_URL,12,SKY,false),-1,-2,0,5);
        TextView google=button("Continue with Google",0xffffffff,0xff202124);google.setOnClickListener(v->log.google(this));add(form,google,-1,48,0,10);
        EditText email=field(form,"App user email","",33);
        EditText pass=field(form,"App user password","",129);
        TextView login=button("Sign in & sync",LIME,DARK);
        login.setOnClickListener(v->{
            log.login(CloudStore.DEFAULT_URL,CloudStore.DEFAULT_KEY,email.getText().toString(),pass.getText().toString());
            pass.setText("");
        });
        add(form,login,-1,46,0,9);
        add(form,label("Use an email and password from this project’s Authentication → Users list. Keep dashboard credentials private.",12,GOLD,false),-1,-2,0,7);
        Runnable refresh=new Runnable(){
            @Override public void run(){
                if(cloudDialog!=win)return;
                boolean signed=!log.user.isEmpty();
                savedSamples.accountChanged();
                note.setText(log.summary());
                history.setVisibility(signed?View.VISIBLE:View.GONE);
                form.setVisibility(signed?View.GONE:View.VISIBLE);
                account.setText(log.url);
                rows.setText(log.history.isEmpty()?"Tap Sync now to load saved samples.":log.history);
                sync.setVisibility(signed?View.VISIBLE:View.GONE);
                sync.setEnabled(!log.working);login.setEnabled(!log.working);
                logout.setEnabled(!log.working);
                note.postDelayed(this,600);
            }
        };
        win.setContentView(panel);
        win.setCanceledOnTouchOutside(false);
        win.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        win.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        win.setOnDismissListener(d->{pass.setText("");note.removeCallbacks(refresh);cloudDialog=null;render();});
        win.show();
        win.getWindow().setLayout(Math.min(dp(850),main.getWidth()-dp(22)),main.getHeight()-dp(10));
        refresh.run();render();
        if(!log.user.isEmpty())log.refresh();
    }
    private void ui() {
        LinearLayout surface=box(LinearLayout.VERTICAL);
        surface.setBackgroundColor(BG);
        surface.setOnApplyWindowInsetsListener((v,insets)->{
            Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(i.left,i.top,i.right,i.bottom);
            return insets;
        });
        int sw=getResources().getConfiguration().screenWidthDp;
        int pad=Math.max(sw<630?8:16,(sw-1100)/2);
        main=box(LinearLayout.VERTICAL);
        main.setPadding(dp(pad),dp(6),dp(pad),dp(9));
        add(surface,main,-1,-1,0,0);
        LinearLayout header=box(LinearLayout.HORIZONTAL);
        ImageView icon=new ImageView(this);
        icon.setImageResource(R.drawable.launcher);
        if(sw>=490)add(header,icon,38,38,0,0);
        LinearLayout brand=box(LinearLayout.VERTICAL);
        brand.setPadding(dp(9),0,dp(3),0);
        TextView title=label(Board.LABEL,21,TEXT,true);
        fit(title,13,22);add(brand,title,-1,26,0,0);
        status=label("Offline",12,MUTE,true);
        fit(status,9,12);add(brand,status,-1,17,0,0);
        add(header,brand,0,-2,1,0);
        TextView cloud=button("Log & sync",CARD,LIME);
        fit(cloud,10,14);
        cloud.setBackground(shape(CARD,LINE,15));
        cloud.setOnClickListener(v->showCloud());
        add(header,cloud,sw<530?75:100,48,0,0);
        gap(header,6);
        TextView data=button("Live data",CARD,SKY);
        fit(data,11,15);
        data.setBackground(shape(CARD,LINE,15));
        data.setOnClickListener(v->showData());
        add(header,data,sw<510?84:109,48,0,0);
        gap(header,9);
        action=button("Connect",LIME,DARK);
        fit(action,11,15);
        action.setOnClickListener(v->{
            if(radio.active()) radio.close("Tap Connect to start.");
            else begin();
        });
        add(header,action,sw<510?92:115,48,0,0);
        add(main,header,-1,49,0,0);

        LinearLayout strip=box(LinearLayout.HORIZONTAL);
        strip.setBackground(shape(CARD,LINE,13));
        rpmTop=dash(strip,"WHEEL RPM",LIME);
        speedTop=dash(strip,"SPEED · km/h",TEXT);
        cmTop=dash(strip,"FRONT · cm",SKY);
        pathTop=dash(strip,"PATH",MUTE);
        driveTop=dash(strip,"UNO OUT",TEXT);
        imuTop=dash(strip,"IMU · °C",SKY);
        add(main,strip,-1,47,0,5);
        peerLine=label("V2V",13,TEXT,true); fit(peerLine,9,14); peerLine.setGravity(Gravity.CENTER);add(main,peerLine,-1,29,0,3);
        LinearLayout ribbon=box(LinearLayout.HORIZONTAL);ribbonBar=ribbon;
        ribbon.setBackground(shape(CARD,0,14));
        ribbon.setPadding(dp(12),0,dp(5),0);
        description=label("",14,TEXT,true);
        fit(description,10,15);
        description.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(ribbon,description,0,-1,1,0);
        reset=button("Clear stop lock",RED,0xff370b08);
        fit(reset,10,14);
        reset.setOnClickListener(v->{radio.session.clearLatch();radio.pump();render();});
        add(ribbon,reset,122,-1,0,0);
        driveHint=label("Hold to move",13,MUTE,false);
        driveHint.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        driveHint.setPadding(dp(6),0,dp(8),0);
        fit(driveHint,10,13);
        add(ribbon,driveHint,127,-1,0,0);
        add(main,ribbon,-1,32,0,3);

        // Steering at the left thumb, throttle at the right, always-visible stop.
        LinearLayout padRow=box(LinearLayout.HORIZONTAL);
        steering=new SteeringWheel(this,new SteeringWheel.Driver() {
            @Override public boolean available() {
                return resumed && hasWindowFocus() && noOverlay() &&
                       radio.session.held==0 && radio.session.ready(Radio.now());
            }
            @Override public boolean press(char turn) {
                if(!available() || !radio.session.press(turn,Radio.now())) return false;
                radio.pump();
                render();
                return radio.session.held==turn;
            }
            @Override public void stop() {halt();}
        });
        LinearLayout centre=box(LinearLayout.VERTICAL);
        LinearLayout throttle=box(LinearLayout.VERTICAL);
        duty=new DutyView(this);
        duty.setBackground(shape(CARD,LINE,16));
        LinearLayout.LayoutParams gauge=new LinearLayout.LayoutParams(-1,0,.70f);
        gauge.setMargins(dp(4),dp(4),dp(4),dp(2));
        centre.addView(duty,gauge);
        pad(centre,-1,"STOP");
        pad(throttle,0,"Forward");pad(throttle,1,"Reverse");
        add(padRow,steering,0,-1,42,0);
        add(padRow,centre,0,-1,23,0);
        add(padRow,throttle,0,-1,35,0);
        add(main,padRow,-1,0,1,4);

        buildData();
        setContentView(surface);
    }
    private void buildData() {
        dialog=new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(false);
        LinearLayout panel=box(LinearLayout.VERTICAL);
        panel.setBackground(shape(BG,LINE,22));
        panel.setPadding(dp(13),dp(8),dp(13),dp(9));
        LinearLayout head=box(LinearLayout.HORIZONTAL);
        TextView heading=label(Board.LABEL+"  /  Live data",18,TEXT,true);
        fit(heading,12,20);
        add(head,heading,0,-1,1,0);
        dataLink=label("Offline",13,MUTE,true);
        fit(dataLink,10,14);
        add(head,dataLink,0,-1,1,0);
        TextView stop=button("STOP",RED,0xff391510);
        stop.setOnClickListener(v->halt());
        add(head,stop,79,46,0,0);gap(head,8);
        TextView close=button("Close",TILE,TEXT);
        close.setOnClickListener(v->dialog.dismiss());
        add(head,close,80,46,0,0);
        add(panel,head,-1,48,0,0);
        ScrollView scroll=new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        add(panel,scroll,-1,0,1,1);
        LinearLayout content=box(LinearLayout.VERTICAL);
        content.setPadding(0,0,dp(5),dp(7));
        scroll.addView(content,new FrameLayout.LayoutParams(-1,-2));
        LinearLayout summary=card(content);
        peerDetail=label("",14,SKY,true);peerDetail.setSingleLine(false);peerDetail.setMaxLines(6);add(summary,peerDetail,-1,-2,0,4);
        LinearLayout stats=box(LinearLayout.HORIZONTAL);
        add(summary,stats,-1,-2,0,0);
        rpm=metric(stats,"WHEEL RPM");
        speed=metric(stats,"SPEED · km/h");
        front=metric(stats,"FRONT · cm");
        rpm.setTextColor(LIME);
        guard=label("",14,GOLD,true);
        guard.setGravity(Gravity.CENTER);
        add(summary,guard,-1,-2,0,7);
        help=label("",12,MUTE,false);
        help.setGravity(Gravity.CENTER);
        add(summary,help,-1,-2,0,4);

        LinearLayout pair=box(LinearLayout.HORIZONTAL);
        pair.setGravity(Gravity.TOP);
        LinearLayout left=box(LinearLayout.VERTICAL),right=box(LinearLayout.VERTICAL);
        add(pair,left,0,-2,1,0);gap(pair,9);add(pair,right,0,-2,1,0);
        add(content,pair,-1,-2,0,0);
        LinearLayout motor=card(left);
        add(motor,label("Motor outputs",15,TEXT,true),-1,-2,0,0);
        LinearLayout pwm=box(LinearLayout.HORIZONTAL);
        add(motor,pwm,-1,-2,0,10);
        leftValue=metric(pwm,"LEFT PWM");rightValue=metric(pwm,"RIGHT PWM");
        tx=line(motor,"ESP sent");
        receive=line(motor,"UNO RX");
        motorOut=line(motor,"UNO out");
        switchState=line(motor,"Stop switch");
        buzzer=line(motor,"Buzzer");
        age=line(motor,"UNO sample");
        LinearLayout saved=card(left);
        add(saved,label("Last drive sample",14,TEXT,true),-1,-2,0,0);
        previous=label("—",13,MUTE,false);
        previous.setLineSpacing(dp(3),1);
        add(saved,previous,-1,-2,0,6);
        LinearLayout imu=card(right);
        mpuState=label("MPU6050",14,TEXT,true);
        add(imu,mpuState,-1,-2,0,0);
        axes(imu,"Axis",null);
        axes(imu,"Accel · g",accelerometer);
        axes(imu,"Gyro · °/s",gyro);
        temp=line(imu,"Chip temp");
        LinearLayout wheel=card(right);
        pulseInfo=label("Wheel encoder",14,TEXT,true);
        add(wheel,pulseInfo,-1,-2,0,0);
        pulseCounter=label("Pulse count   —",13,MUTE,false);
        add(wheel,pulseCounter,-1,-2,0,6);
        totalCount=line(wheel,"Total");
        sampleInfo=line(wheel,"Last sample");
        measuredCount=line(wheel,"Fast edges");
        encoderPin=label("",12,MUTE,false);
        add(wheel,encoderPin,-1,-2,0,8);
        zeroCount=button("Zero count",TILE,LIME);
        zeroCount.setTextSize(13);
        zeroCount.setOnClickListener(v->{
            DriveSession s=radio.session;
            if(s.motionLive(Radio.now()) && s.report.tx=='S' && s.held==0) {
                zero=s.motion.pulseTotal; render();
            }
        });
        add(wheel,zeroCount,-1,45,0,9);
        LinearLayout trends=card(content);
        LinearLayout chartHead=box(LinearLayout.HORIZONTAL);
        add(trends,chartHead,-1,20,0,0);
        add(chartHead,label("Last 30 seconds",15,TEXT,true),0,-1,1,0);
        TextView tip=label("Gaps mean no valid reading",12,MUTE,false);
        fit(tip,9,12);tip.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        add(chartHead,tip,0,-1,1.3f,0);
        rpmTrace=new TraceView(this,true);
        rangeTrace=new TraceView(this,false);
        add(trends,rpmTrace,-1,66,0,7);
        add(trends,rangeTrace,-1,66,0,7);
        LinearLayout detail=box(LinearLayout.HORIZONTAL);
        detail.setGravity(Gravity.TOP);
        LinearLayout system=box(LinearLayout.VERTICAL),link=box(LinearLayout.VERTICAL);
        add(detail,system,0,-2,1,0);gap(detail,9);add(detail,link,0,-2,1,0);
        add(content,detail,-1,-2,0,0);
        LinearLayout device=card(system);
        add(device,label("Controller",15,TEXT,true),-1,-2,0,0);
        boardInfo=line(device,"Board");
        bleInfo=line(device,"BLE service");
        heldInfo=line(device,"Touch");
        ackInfo=line(device,"Command ACK");
        permitInfo=line(device,"Controls");
        lockInfo=line(device,"Stop latch");
        unoInfo=line(device,"UNO feedback");
        uartInfo=line(device,"UNO UART");
        releaseInfo=line(device,"Release needed");
        LinearLayout log=card(link);
        add(log,label("Telemetry",15,TEXT,true),-1,-2,0,0);
        packetInfo=line(log,"Last packet");
        elapsedInfo=line(log,"Status age");
        samples=line(log,"Samples");
        cloudInfo=label("",12,MUTE,false);
        add(log,cloudInfo,-1,-2,0,8);
        LinearLayout wiring=card(link);
        add(wiring,label("Wiring for "+Board.MODEL,14,TEXT,true),-1,-2,0,0);
        bootPins=label("",12,MUTE,false);
        bootPins.setLineSpacing(dp(3),1);
        add(wiring,bootPins,-1,-2,0,7);
        bootPins.setText("GPIO"+Board.TX+" → UNO A1  ·  Common GND\n"+
          "UNO D1 → 2.2 kΩ → GPIO16 → 3.3 kΩ → GND\n"+
          "HC-SR04  ·  TRIG A2  /  ECHO A3 on UNO\n"+
          "MPU6050  ·  SDA "+Board.SDA+"  /  SCL "+Board.SCL+"\n"+
          "Stop "+Board.STOP+"  /  Buzzer "+Board.BUZZER+"  /  Encoder "+Board.ENCODER);
        
        dialog.setContentView(panel);
        Window win=dialog.getWindow();
        win.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        win.setDimAmount(.73f);
        dialog.setOnShowListener(d->scroll.scrollTo(0,0));
        dialog.setOnDismissListener(d->render());
    }
    private void showData() {
        if(!noOverlay()) return;
        halt();  // No movement can carry into the data view.
        dialog.show();
        Window w=dialog.getWindow();
        w.setLayout(Math.min(dp(960),main.getWidth()-dp(24)),main.getHeight()-dp(12));
        render();
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        CloudStore.get(this);
        radio=new Radio(this,this::render);
        ui();
        oauth(getIntent());
        render();
    }
    @Override protected void onNewIntent(android.content.Intent i){super.onNewIntent(i);halt();oauth(i);}
    private void oauth(android.content.Intent i){if(i.getData()!=null){CloudStore.get(this).returned(i.getData());i.setData(null);if(cloudDialog==null)main.post(this::showCloud);}}
    private boolean permitted() {
        return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED &&
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;
    }
    private void begin() {
        if (permitted()) radio.start();
        else requestPermissions(new String[] {
            Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},42);
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions,int[] result) {
        super.onRequestPermissionsResult(request,permissions,result);
        if (request!=42) return;
        if (!permitted()) radio.close("Nearby devices permission is required.");
        else if (resumed) radio.start();
        else permissionPending=true;
    }
    private static String command(char c) {
        switch(c) {
            case 'F': return "Forward";
            case 'B': return "Reverse";
            case 'L': return "Left";
            case 'R': return "Right";
            default: return "Stop";
        }
    }
    private void render() {
        DriveSession s=radio.session;
        Protocol.Report r=s.report;
        long now=Radio.now();
        boolean linked=r!=null, fresh=s.live(now);
        
        String txPin="GPIO"+Board.TX;
        String speedPin="GPIO"+Board.ENCODER;
        encoderPin.setText((linked?speedPin+"    /    ":"")+"20 slots    /    65 mm wheel");
        boolean locked=linked && (r.latched||r.pressed);
        String risk=radio.pair.risk(now,locked||"BLOCKED".equals(Reading.front(s,now)));
        int light=risk.equals("STOP")?RED:risk.equals("CLEAR")?0xff51ed96:risk.endsWith("UNKNOWN")?MUTE:0xffffae40;
        peerLine.setBackground(shape(light,0,10));peerLine.setTextColor(DARK);peerLine.setText("V2V   "+risk+"     "+radio.pair.panel(now,false));
        if(peerDetail!=null)peerDetail.setText(radio.pair.panel(now,true));
        if(!risk.equals(previousRisk) && (risk.equals("STOP")||risk.equals("CAUTION")||risk.equals("APPROACH"))){peerLine.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);peerLine.announceForAccessibility(risk);}
        previousRisk=risk;
        boolean enable=s.ready(now) && noOverlay(), uno=s.unoLive(now);
        boolean motion=s.motionLive(now), wheel=s.wheelLive(now);
        Protocol.Motion m=s.motion;
        Protocol.Wheel w=s.wheel;
        boolean online=motion && r.imu && m.address!=0;
        DriveSession.ReturnLink link=s.returnLink(now);
        boolean oneWay=link==DriveSession.ReturnLink.ONE_WAY;
        boolean lost=link==DriveSession.ReturnLink.LOST;
        String message=radio.message;
        int color=MUTE;
        if (locked) {
            message=r.pressed ? "Release the physical stop button." : "Stop locked. Clear it to drive.";
            color=RED;
        } else if (linked) {
            if (!fresh) message="Waiting for a fresh signal…";
            else if (uno && !w.uart) {message="No commands on A1. Check "+txPin+" and GND."; color=RED;}
            else if (uno && w.range==1) {message="Obstacle detected. Move it past 30 cm."; color=RED;}
            else if (uno && w.range==0) {message="No valid echo. Check the front sensor."; color=RED;}
            else if (uno && w.range==2) {message="Waiting for two readings at 30 cm or more."; color=GOLD;}
            else if (uno && w.release) {message="Release the control and tap STOP."; color=GOLD;}
            else if (!s.confirmed()) message="Checking stop signal…";
            else if (!r.ready) message="Tap STOP to enable controls.";
            else if (lost) {message="UNO data lost. Check D1 and the GPIO16 divider."; color=GOLD;}
            else if (oneWay) {
                message=s.held!=0?"One-way control   ·   "+command(s.held)+" requested":
                    "No UNO feedback  ·  Check D1 divider to GPIO16";
                color=s.held==0?SKY:LIME;
            }
            else if (!uno) message="Waiting for UNO readings…";
            else if (s.held!=0) {message=command(s.held)+"  ·  Front clear";color=LIME;}
            else {message="Front clear  ·  Ready to drive";color=LIME;}
        }
        description.setText(message);
        description.setTextColor(color);
        driveHint.setVisibility(locked || getResources().getConfiguration().screenWidthDp<500
                ?View.GONE:View.VISIBLE);
        status.setText(locked?"Stop locked":fresh?"●  "+Board.MODEL+" linked":radio.active()?"Connecting":"Offline");
        status.setTextColor(locked?RED:fresh?LIME:MUTE);
        dataLink.setText(status.getText());
        dataLink.setTextColor(status.getCurrentTextColor());
        action.setText(linked?"Disconnect":radio.active()?"Cancel":"Connect");
        action.setTextColor(radio.active()?TEXT:DARK);
        if(action.getTag()==null || radio.active()!=(Boolean)action.getTag()){
            action.setTag(radio.active());action.setBackground(shape(radio.active()?TILE:LIME,0,15));
        }
        reset.setVisibility(locked?View.VISIBLE:View.GONE);
        if(ribbonBar.getLayoutParams().height!=dp(locked?46:32)) {
            ViewGroup.LayoutParams lp=ribbonBar.getLayoutParams();lp.height=dp(locked?46:32);ribbonBar.setLayoutParams(lp);
        }
        reset.setEnabled(locked && s.confirmed() && !r.pressed);
        reset.setAlpha(reset.isEnabled()?1f:0.45f);
        steering.update(enable && (s.held==0 || s.held=='L' || s.held=='R'),s.held);
        for(int i=0;i<controls.length;i++){
            TextView v=controls[i];
            boolean active=s.held==DIRECTIONS.charAt(i);
            v.setEnabled(enable);
            v.setAlpha(enable?1f:0.48f);
            if(v.getTag()==null || active!=(Boolean)v.getTag()){
                v.setTag(active);
                v.setBackground(shape(active?LIME:TILE,active?LIME:LINE,17));
                v.setTextColor(active?DARK:TEXT);
            }
        }
        int q=fresh?r.quality:-1;
        boolean measured=q==1 || q==3;
        speed.setText(measured?fmt("%.2f",r.kmh):"—");
        rpm.setText(measured?fmt("%.1f",r.rpm):"—");
        front.setText(uno && w.range!=0 ? fmt("%.1f",w.mm/10f):"—");
        rpmTop.setText(rpm.getText());speedTop.setText(speed.getText());cmTop.setText(front.getText());
        String path=Reading.front(s,now);
        pathTop.setText(path.replace('_',' '));
        pathTop.setTextColor(path.equals("CLEAR")?LIME:path.equals("CHECKING")?GOLD:
            path.equals("UNKNOWN")?MUTE:RED);
        boolean close=uno && w.range==1;
        cmTop.setTextColor(close?RED:SKY);
        front.setTextColor(close?RED:SKY);
        guard.setText(uno?w.rangeText()+(w.range==3?"  ·  Range valid":"  ·  Drive locked"):
                oneWay?"One-way control  ·  No return data":
                lost?"UNO data lost":fresh?"Waiting for UNO readings":"Waiting for the car");
        guard.setTextColor(oneWay?SKY:uno && w.range==3?LIME:uno && w.range<2?RED:GOLD);
        driveHint.setText(s.held==0?"Hold to move":"Release to stop");
        leftValue.setText(uno?Integer.toString(w.left):"—");
        rightValue.setText(uno?Integer.toString(w.right):"—");
        leftValue.setTextColor(uno && w.left>0?LIME:MUTE);
        rightValue.setTextColor(uno && w.right>0?LIME:MUTE);
        tx.setText(fresh?command(r.tx):"—");
        tx.setTextColor(fresh && r.tx!='S'?LIME:MUTE);
        motorOut.setText(uno?command(w.out):"—");
        motorOut.setTextColor(uno && w.out!='S'?LIME:MUTE);
        receive.setText(uno?w.uart?command(w.rx):"UART lost":"—");
        receive.setTextColor(uno?w.uart?LIME:RED:MUTE);
        switchState.setText(!fresh?"—":r.pressed?"Pressed":r.latched?"Stop locked":"Released");
        switchState.setTextColor(locked?RED:MUTE);
        buzzer.setText(!fresh?"—":r.buzzer?"On":"Off");
        mpuState.setText("MPU6050   "+(online?"·  0x"+Integer.toHexString(m.address):!fresh?"":!r.imu?"·  Offline":"·  Waiting"));
        mpuState.setTextColor(online?LIME:fresh?GOLD:TEXT);
        for(int i=0;i<3;i++){
            accelerometer[i].setText(online?fmt("%.2f",m.acceleration[i]):"—");
            gyro[i].setText(online?fmt("%.1f",m.rotation[i]):"—");
        }
        temp.setText(online?fmt("%.1f °C",m.chipC):"—");
        String state="Wheel encoder";
        switch(q){
            case 0: state="No pulses detected"; break;
            case 1: state="Encoder active"; break;
            case 2: state="Noisy input · "+speedPin; break;
            case 3: state="No recent pulses"; break;
            case 4: state="Counting pulses…"; break;
            case 5: state="Encoder disabled"; break;
        }
        pulseInfo.setText(state);
        pulseInfo.setTextColor(q==2?GOLD:q==1?LIME:TEXT);
        if(s!=countSession) {zero=-1;shownTime=0;countSession=s;}
        pulseCounter.setText("Pulse count   "+(motion ? Long.toString(zero<0?m.pulseTotal:(m.pulseTotal-zero)&0xffffffffL):"—"));
        zeroCount.setEnabled(motion && r.tx=='S' && s.held==0);
        zeroCount.setAlpha(zeroCount.isEnabled()?1f:0.45f);
        sampleInfo.setText(wheel && w.windowMs>0?w.edges+" in "+w.windowMs+" ms":"—");
        measuredCount.setText(wheel && w.windowMs>0?Long.toString(w.glitches):"—");
        if(!fresh) help.setText("Connect to "+Board.LABEL+" to view live readings. Check the pin guide below.");
        else if(oneWay) help.setText("The UNO checks obstacles locally. Distance and PWM need D1/TX through a voltage divider to GPIO16.");
        else if(lost) help.setText("Stop and check D1/TX, the voltage divider to GPIO16 and shared ground.");
        else if(!uno) help.setText("Waiting for the latest sensor packet from the ESP32.");
        else if(!w.uart) help.setText("No UART commands. Check "+txPin+" to A1 and common ground.");
        else if(w.range==0) help.setText("Motion locked. Check 5V, GND, TRIG on A2 and ECHO on A3.");
        else if(w.range<3) help.setText("Release the control. Wait for two readings of 30 cm or more before pressing again.");
        else if(w.release) help.setText("Release the direction and tap STOP before driving again.");
        else if((w.left>0 && w.left!=250)||(w.right>0 && w.right!=250)) help.setText("Unexpected PWM. Check the UNO sketch version.");
        else help.setText("Opening Live data sends Stop. RPM measures one wheel. The last drive sample is saved below.");
        age.setText(uno?(now-s.lastWheelPage+w.ageMs)+" ms ago":"—");
        totalCount.setText(motion?Long.toString(m.pulseTotal):"—");
        Protocol.Report last=s.lastDrive;
        Protocol.Wheel old=s.lastDriveWheel;
        if(last==null) previous.setText("No drive sample this session.");
        else {
            boolean valid=last.quality==1 || last.quality==3;
            previous.setText("ESP sent "+command(last.tx)+"  ·  "+((now-s.lastDriveAt)/1000)+" s ago\n"+
                    (valid?fmt("%.1f RPM",last.rpm)+"   /   "+fmt("%.2f km/h",last.kmh):"Wheel speed unavailable")+"\n"+
                    (old==null?(oneWay?"Motor output unconfirmed":"No matching UNO sample"):"UNO "+command(old.out)+"   /   PWM "+old.left+" + "+old.right+
                    (old.range==0?"\nNo echo":"\nFront  "+fmt("%.1f cm",old.mm/10f))));
        }
        driveTop.setText(uno?command(w.out):"—");
        driveTop.setTextColor(uno && w.out!='S'?LIME:uno?TEXT:MUTE);
        imuTop.setText(online?fmt("%.1f",m.chipC):fresh && !r.imu?"Offline":"—");
        imuTop.setTextColor(online?SKY:fresh && !r.imu?GOLD:MUTE);
        duty.update(uno?w.left:-1,uno?w.right:-1);
        if(dialog.isShowing()) {
            boardInfo.setText(Board.MODEL);
            bleInfo.setText(!fresh?"—":radio.legacy?"Shared v6":"Dedicated v7");
            heldInfo.setText(!fresh?"—":s.held==0?"Released":command(s.held));
            ackInfo.setText(fresh?Integer.toString(r.ack):"—");
            permitInfo.setText(!fresh?"—":s.ready(now)?"Ready after close":"Locked");
            lockInfo.setText(!fresh?"—":r.latched?"Locked":"Off");
            unoInfo.setText(link.name().replace('_',' '));
            unoInfo.setTextColor(uno?LIME:fresh?GOLD:MUTE);
            uartInfo.setText(!uno?"—":w.uart?"Active":"Timed out");
            releaseInfo.setText(!uno?"—":w.release?"Yes":"No");
            if(s.lastSampleUtc!=shownTime || !linked) {
                shownTime=s.lastSampleUtc;
                packetInfo.setText(!linked?"—":(s.lastKind==0x32?"IMU":s.lastKind==0x33?"Wheel":"Status")+
                    "  "+sampleTime.format(new java.util.Date(shownTime)));
            }
            elapsedInfo.setText(linked?s.statusAge(now)+" ms":"—");
            samples.setText(linked?Long.toString(s.readingNo):"—");
            cloudInfo.setText(CloudStore.get(this).summary());
            rpmTrace.update(s.trend,now);
            rangeTrace.update(s.trend,now);
        }
        if(linked)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
    private String fmt(String pattern, float value) {
        return String.format(Locale.US,pattern,value);
    }
    private void halt() {
        steering.reset();
        radio.session.stop();
        radio.pump();
        render();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_DOWN) cancelTouches=false;
        if(cancelTouches) return true;
        // Do not let a second pointer transfer control between wheel and throttle.
        if(a==MotionEvent.ACTION_POINTER_DOWN || e.getPointerCount()>1) {
            cancelTouches=true;
            halt();
            MotionEvent cancel=MotionEvent.obtain(e);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            return true;
        }
        if(a==MotionEvent.ACTION_CANCEL || a==MotionEvent.ACTION_UP) {
            if(radio.session.held!=0) halt();
            else steering.reset();
        }
        return super.dispatchTouchEvent(e);
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (!focus && steering!=null) {
            if (radio.session.held!=0) halt();
            else steering.reset();
        }
    }
    @Override protected void onResume() {
        super.onResume();
        resumed=true;
        if (permissionPending && permitted()) { permissionPending=false; radio.start(); }
    }
    @Override protected void onDestroy() {
        if(cloudDialog!=null) {
            cloudDialog.setOnDismissListener(null);cloudDialog.dismiss();cloudDialog=null;
        }
        if (dialog!=null) {
            dialog.setOnDismissListener(null);
            dialog.dismiss();
        }
        super.onDestroy();
    }
    @Override protected void onPause() {
        resumed=false;
        steering.reset();
        if (radio.active()) radio.close("Paused. Reconnect to drive.");
        super.onPause();
    }
}
