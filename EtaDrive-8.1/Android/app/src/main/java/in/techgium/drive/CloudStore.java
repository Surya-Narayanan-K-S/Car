package in.techgium.drive;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Network, Android Keystore and SQLite work stay off the BLE/UI thread.
 * Each saved row keeps the same UUID on retry, including after an app restart.
 */
final class CloudStore {
    // Supabase client configuration. User access is limited by signed sessions and RLS.
    static final String DEFAULT_URL="https://bdmwcdokbptuohkccefe.supabase.co", DEFAULT_KEY="sb_publishable_hnsOA4Qx_nJy5Uh3E6lz9g_MqenVkYB";
    private static final String ALIAS="etadrive.refresh.6";
    private static CloudStore instance;
    static synchronized CloudStore get(Context c) {
        if(instance==null) instance=new CloudStore(c.getApplicationContext());
        return instance;
    }
    private final ScheduledExecutorService network=Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService disk=Executors.newSingleThreadExecutor();
    private final QueueDb db;
    private final SharedPreferences prefs;
    private volatile String target="";
    volatile String url="",key="",user="",status="Preparing local log…",last="",history="";
    volatile int queued=0;
    volatile boolean working=false,writeError=false;
    private String access="";
    private long expires, nextAttempt;
    private final Object gate=new Object();
    private CloudStore(Context c) {
        prefs=c.getSharedPreferences("ed_sync",Context.MODE_PRIVATE);
        db=new QueueDb(c);
        url=prefs.getString("url",DEFAULT_URL);
        key=prefs.getString("key",DEFAULT_KEY);
        user=prefs.getString("uid","");
        target=user.isEmpty()?"":url+"/"+user;
        status=user.isEmpty()?"Saved on phone · Sign in to upload":"Checking connection…";
        network.scheduleWithFixedDelay(this::tick,1,4,TimeUnit.SECONDS);
    }
    void record(Reading sample,Map<String,Object> extra) {
        final String destination=target;
        disk.execute(()->{
            try {
                JSONObject row=new JSONObject();
                for(Map.Entry<String,Object> e:sample.fields().entrySet())
                    row.put(e.getKey(),e.getValue()==null?JSONObject.NULL:e.getValue());
                for(Map.Entry<String,Object> e:extra.entrySet())row.put(e.getKey(),e.getValue());
                String payload=row.toString();
                synchronized(gate) {db.add(destination.isEmpty()?target:destination,payload);}
            } catch(Exception e) {writeError=true;}
        });
    }
    String summary(){
        if(writeError) return "Phone storage error · Some readings could not be saved";
        return status+"   ·   "+queued+" pending"+(last.isEmpty()?"":"   ·   "+last);
    }
    void login(String raw,String pub,String email,String password) {
        if(working) return;
        String host=raw.trim().toLowerCase(Locale.ROOT).replaceFirst("/+$","");
        String k=pub.trim();
        if(!host.matches("https://[a-z0-9-]{3,80}\\.supabase\\.co") ||
           !k.matches("sb_publishable_[A-Za-z0-9_-]{10,200}") || email.trim().isEmpty() || password.isEmpty()) {
            status="Use https://PROJECT.supabase.co, a publishable key, email and password";
            return;
        }
        network.execute(()->{
            working=true;status="Signing in…";
            try {
                JSONObject body=new JSONObject().put("email",email.trim()).put("password",password);
                authenticate(host,k,body,false);
                status="Signed in";nextAttempt=0;
                sync(true);
            } catch(Exception e) {failure(e);}
            finally {working=false;}
        });
    }
        /* Sign out locally and discard pending sign-in. */
    void signOut(){
        network.execute(()->{
            working=true;
            try{
                if(!prefs.edit().remove("pkce").remove("uid").remove("token").commit()) {
                    status="Could not sign out. Check phone storage.";return;
                }
                synchronized(gate) {target="";user="";}
                access="";history="";expires=0;last="";queued=0;
                status="Signed out · Previous pending data stays with that account";
            }finally {working=false;}
        });
    }
    interface Receiver { void show(SamplePage page,String error); }
    void browse(boolean remote, SamplePage anchor,int step,Receiver receiver) {
        final String binding=target;
        Runnable task=()->{
            SamplePage result=null;
            String problem="";
            try {
                String raw=null;
                long localId=-1;
                if(remote) {
                    if(binding.isEmpty() || !binding.equals(target)) throw new IllegalStateException();
                    token();
                    JSONArray rows=new JSONArray(request(url,key,SamplePage.route(anchor,step),access,null));
                    if(rows.length()!=0)raw=rows.getJSONObject(0).toString();
                } else {
                    String window=step==0?"order by seq desc":step<0?"and seq<? order by seq desc":"and seq>? order by seq asc";
                    String[] args=step==0?new String[]{binding}:new String[]{binding,Long.toString(anchor.localId)};
                    try(Cursor c=db.getReadableDatabase().rawQuery("select seq,payload from waiting where binding=? "+window+" limit 1",args)) {
                        if(c.moveToFirst()){localId=c.getLong(0);raw=c.getString(1);}
                    }
                }
                if(raw==null)problem=step==0?(remote?"No synced samples for this board yet.":"No pending samples on this phone."):
                    step<0?"No older samples.":"No newer samples.";
                else {
                    JSONObject json=new JSONObject(raw);
                    Map<String,Object> row=new LinkedHashMap<>();
                    for(Iterator<String> it=json.keys();it.hasNext();) {
                        String k=it.next();
                        if(!json.isNull(k))row.put(k,json.get(k));
                    }
                    result=new SamplePage(localId,row);
                }
            }catch(Exception e){problem=remote?"Cannot read Supabase. Check your connection and sign-in.":"Cannot read the local queue.";}
            final SamplePage snapshot=result;
            final String error=problem;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{
                if(binding.equals(target))receiver.show(snapshot,error);
                else receiver.show(null,"Account changed. Reopen the log.");
            });
        };
        (remote?network:disk).execute(task);
    }
    void refresh(){
        network.execute(()->{
            working=true;
            try {nextAttempt=0;sync(true);}
            catch(Exception e){failure(e);}
            finally {working=false;}
        });
    }
    private void tick() {
        if(working) return;
        try {
            queued=db.count(target);
            if(user.isEmpty() || Radio.now()<nextAttempt || (queued==0 && !access.isEmpty() && !history.isEmpty())) return;
            working=true; sync(false);
        } catch(Exception e){failure(e);}
        finally {working=false;}
    }
    private void sync(boolean read) throws Exception {
        String binding=target;
        if(binding.isEmpty()) return;
        // Rows collected before sign-in join this account only on explicit login.
        synchronized(gate) {db.claim(binding);}
        queued=db.count(binding);
        token();
        int sent=0;
        for(int pass=0;pass<4;pass++) {
            Batch b=db.take(binding);
            if(b.rows==0) break;
            status="Uploading…";
            request(url,key,"/rest/v1/etadrive_samples",access,b.body);
            db.ack(binding,b.until);
            sent+=b.rows;
            queued=db.count(binding);
        }
        if(sent>0) last="Uploaded "+sent+" at "+new java.text.SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date());
        if(read || history.isEmpty()) {
            String rows=request(url,key,"/rest/v1/etadrive_samples?select=captured_at,rpm,speed_kmh,distance_cm,front_state,s3_tx,uno_out,left_pwm,right_pwm,chip_c"+BoardLink.historyFilter()+"&order=captured_at.desc,sample_no.desc&limit=8",access,null);
            JSONArray data=new JSONArray(rows);
            StringBuilder s=new StringBuilder();
            for(int i=0;i<data.length();i++){
                JSONObject o=data.getJSONObject(i);
                String ts=o.getString("captured_at");
                s.append(ts.length()>=19?ts.substring(0,19).replace('T',' '):ts)
                 .append("   ·   ").append(o.getString("s3_tx")).append("   ·   ")
                 .append(number(o,"rpm")).append(" rpm   /   ").append(number(o,"speed_kmh"))
                 .append(" km/h   /   ").append(number(o,"distance_cm")).append(" cm   ·   ")
                 .append(o.getString("front_state").replace('_',' ')).append("\n")
                 .append("UNO  ").append(o.isNull("uno_out")?"—":o.getString("uno_out"))
                 .append("     L / R PWM  ").append(o.isNull("left_pwm")?"—":o.getString("left_pwm"))
                 .append(" / ").append(o.isNull("right_pwm")?"—":o.getString("right_pwm"))
                 .append("     MPU  ").append(number(o,"chip_c")).append(" °C\n\n");
            }
            history=data.length()==0?"Connected. No saved samples yet.":s.toString().trim();
        }
        status=queued==0?"Supabase synced":"Syncing";
        nextAttempt=0;
    }
    private static String number(JSONObject o,String name)throws JSONException {
        return o.isNull(name)?"—":String.format(Locale.US,"%.2f",o.getDouble(name));
    }
    private void failure(Exception e) {
        nextAttempt=Radio.now()+30000;
        if(e instanceof Problem) {
            int code=((Problem)e).code;
            if(code==401) expires=0;
            status=code==404?"Table missing · Run the setup SQL":
                    code==403?"Access denied · Check row policies":
                    code==401?"Session or key rejected · Sign in again":
                    code==400 && user.isEmpty()?"Check project, email and password":
                    code==429?"Rate limit · Retrying later":"Supabase error "+code+" · Check setup";
        } else if(e instanceof IOException) status="Offline · Retrying when connected";
        else if(e instanceof SQLiteException) status="Local storage error";
        else status="Cannot start session · Sign in again";
    }
    private void token() throws Exception {
        if(!access.isEmpty() && System.currentTimeMillis()<expires) return;
        String refresh=unseal(prefs.getString("token",""),target);
        authenticate(url,key,new JSONObject().put("refresh_token",refresh),true);
    }
    private void authenticate(String host,String pub,JSONObject body,boolean refresh) throws Exception {
        JSONObject response=new JSONObject(request(host,pub,"/auth/v1/token?grant_type="+
            (refresh?"refresh_token":body.has("auth_code")?"pkce":"password"),"",body.toString()));
        String id=UUID.fromString(response.getJSONObject("user").getString("id")).toString();
        String binding=host+"/"+id;
        if(refresh && !binding.equals(target)) throw new SecurityException();
        String session=response.getString("access_token");
        String sealed=seal(response.getString("refresh_token"),binding);
        if(!prefs.edit().putString("url",host).putString("key",pub).putString("uid",id)
                .putString("token",sealed).commit()) throw new IOException();
        synchronized(gate) {url=host;key=pub;target=binding;user=id;}
        access=session;
        expires=System.currentTimeMillis()+Math.max(30,response.optLong("expires_in",3600)-90)*1000L;
        if(!refresh){history="";last="";}
    }
    private String callback(){return "in.techgium.drive."+(Board.WROOM?"wroom":"s3")+"://auth/callback";}
    private String encode64(byte[] data){return android.util.Base64.encodeToString(data,11);}
    void google(android.app.Activity a){
        if(working||!user.isEmpty())return;
        try{
            byte[] bytes=new byte[48];
            new java.security.SecureRandom().nextBytes(bytes);
            String verifier=encode64(bytes);
            String challenge=encode64(java.security.MessageDigest.getInstance("SHA-256").digest(verifier.getBytes("US-ASCII")));
            prefs.edit().putString("pkce",verifier).putLong("started",System.currentTimeMillis()).apply();
            android.net.Uri uri=android.net.Uri.parse(DEFAULT_URL+"/auth/v1/authorize").buildUpon()
                .appendQueryParameter("provider","google").appendQueryParameter("redirect_to",callback())
                .appendQueryParameter("code_challenge",challenge).appendQueryParameter("code_challenge_method","s256").build();
            status="Complete Google sign-in in your browser";
            a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,uri));
        }catch(Exception e){status="Cannot open Google sign-in";}
    }
    void returned(android.net.Uri uri){
        if(uri==null||!uri.isHierarchical()||!callback().equals(uri.buildUpon().clearQuery().fragment(null).build().toString()))return;
        String v=prefs.getString("pkce","");
        if(v.isEmpty()||!user.isEmpty())return;
        long age=System.currentTimeMillis()-prefs.getLong("started",0);
        prefs.edit().remove("pkce").apply();
        String code=uri.getQueryParameter("code");
        if(age<0||age>600000||code==null||code.isEmpty()){status="Google login cancelled or expired";return;}
        network.execute(()->{
            if(!user.isEmpty())return;
            working=true;
            try{
                authenticate(DEFAULT_URL,DEFAULT_KEY,new JSONObject().put("auth_code",code).put("code_verifier",v),false);
                status="Google connected";nextAttempt=0;sync(true);
            }catch(Exception e){failure(e);}
            finally{working=false;}
        });
    }
    private static final class Problem extends Exception {
        final int code; Problem(int code){this.code=code;}
    }
    private static String request(String host,String pub,String path,String bearer,String body)throws Exception{
        URL u=new URL(host+path);
        HttpsURLConnection c=(HttpsURLConnection)u.openConnection();
        try{
            c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setConnectTimeout(7000);c.setReadTimeout(10000);
            c.setRequestProperty("apikey",pub);
            if(!bearer.isEmpty())c.setRequestProperty("Authorization","Bearer "+bearer);
            if(body!=null) {
                byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
                c.setRequestMethod("POST");c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json");
                if(path.startsWith("/rest/"))c.setRequestProperty("Prefer","resolution=ignore-duplicates,return=minimal");
                c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }
            int code=c.getResponseCode();
            if(code<200 || code>299) throw new Problem(code);
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buf=new byte[4096];int n;
                while((n=in.read(buf))!=-1){if(out.size()+n>262144)throw new IOException();out.write(buf,0,n);}
                return out.toString("UTF-8");
            }
        }finally{c.disconnect();}
    }
    private static SecretKey secret()throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        KeyGenerator gen=KeyGenerator.getInstance("AES","AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return gen.generateKey();
    }
    private static String seal(String value,String binding)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,secret());c.updateAAD(binding.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+"."+
               Base64.encodeToString(c.doFinal(value.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
    }
    private static String unseal(String value,String binding)throws Exception{
        String[] p=value.split("\\.");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,secret(),new GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)));
        c.updateAAD(binding.getBytes(StandardCharsets.UTF_8));
        return new String(c.doFinal(Base64.decode(p[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
    private static final class Batch { long until;int rows;String body; }
    private static final class QueueDb extends SQLiteOpenHelper{
        QueueDb(Context c){super(c,"eta_readings.db",null,1);setWriteAheadLoggingEnabled(true);}
        @Override public void onCreate(SQLiteDatabase db){
            db.execSQL("create table waiting (seq integer primary key autoincrement,binding text not null,payload text not null)");
            db.execSQL("create index destination on waiting(binding,seq)");
        }
        @Override public void onUpgrade(SQLiteDatabase d,int a,int b){throw new IllegalStateException();}
        void add(String binding,String value){
            getWritableDatabase().execSQL("insert into waiting(binding,payload) values(?,?)",new Object[]{binding,value});
        }
        void claim(String binding){
            getWritableDatabase().execSQL("update waiting set binding=? where binding=''",new Object[]{binding});
        }
        int count(String binding){
            try(Cursor c=getReadableDatabase().rawQuery("select count(*) from waiting where binding=?",new String[]{binding})){
                c.moveToFirst();return c.getInt(0);
            }
        }
        Batch take(String binding) {
            Batch b=new Batch();StringBuilder json=new StringBuilder("[");
            try(Cursor c=getReadableDatabase().rawQuery("select seq,payload from waiting where binding=? order by seq limit 100",new String[]{binding})){
                while(c.moveToNext()){if(b.rows++>0)json.append(',');json.append(c.getString(1));b.until=c.getLong(0);}
            }
            b.body=json.append(']').toString();return b;
        }
        void ack(String binding,long seq){
            getWritableDatabase().delete("waiting","binding=? and seq<=?",new String[]{binding,Long.toString(seq)});
        }
    }
}
