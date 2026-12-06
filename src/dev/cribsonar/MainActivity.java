package dev.cribsonar;
import android.Manifest; import android.app.Activity; import android.content.Intent; import android.content.pm.PackageManager; import android.graphics.*; import android.os.*; import android.util.TypedValue; import android.view.*; import android.widget.*; import java.util.*;
public class MainActivity extends Activity {
  static final int BG=0xFF0D131C, CARD=0xFF141C27, INK=0xFFE4E9F0, MUTED=0xFF94A1B3, ACC=0xFF5EEAD4, BREATH=0xFFFB923C, OK=0xFF4ADE80, WARN=0xFFFBBF24, BAD=0xFFF87171, RULE=0xFF253142;
  TextView micLine, linkNote, status, rateB, rateS, last, range, runt, link, file, err; Button btn; PlotView wave, hist, prof; Handler h=new Handler(Looper.getMainLooper()); boolean dim=false;
  int dp(float v){ return (int)TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP,v,getResources().getDisplayMetrics()); }
  TextView tv(float sp,int col,boolean bold){ TextView t=new TextView(this); t.setTextSize(sp); t.setTextColor(col); if(bold) t.setTypeface(Typeface.DEFAULT_BOLD); return t; }
  LinearLayout card(){ LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(12),dp(10),dp(12),dp(10)); android.graphics.drawable.GradientDrawable g=new android.graphics.drawable.GradientDrawable(); g.setColor(CARD); g.setCornerRadius(dp(10)); g.setStroke(1,RULE); l.setBackground(g); return l; }
  TextView stat(LinearLayout row,String label){ LinearLayout c=card(); TextView l=tv(11,MUTED,false); l.setText(label.toUpperCase(Locale.US)); TextView v=tv(24,INK,true); v.setText("–"); c.addView(l); c.addView(v);
    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1); lp.setMargins(dp(3),dp(3),dp(3),dp(3)); row.addView(c,lp); return v; }
  @Override protected void onCreate(Bundle b){ super.onCreate(b);
    getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
    ScrollView sv=new ScrollView(this); sv.setBackgroundColor(BG); LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(dp(16),dp(16),dp(16),dp(24)); sv.addView(root);
    TextView t=tv(24,INK,true); t.setText("Crib Sonar"); root.addView(t);
    TextView d=tv(12,MUTED,false); d.setText("Experimental breathing measurement using ultrasound echoes. Not a medical device and not a safety alarm. Place the phone outside the crib, 30–80 cm from the chest, bottom edge pointing at it, cable out of reach."); root.addView(d);
    status=tv(15,ACC,true); status.setPadding(0,dp(10),0,dp(2)); root.addView(status);
    micLine=tv(11,MUTED,false); micLine.setPadding(0,0,0,dp(6)); root.addView(micLine);
    btn=new Button(this); btn.setAllCaps(false); btn.setTextSize(17); btn.setOnClickListener(v->toggle()); root.addView(btn,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(54)));
    LinearLayout lc=card(); LinearLayout.LayoutParams lcp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT); lcp.setMargins(0,dp(10),0,0); root.addView(lc,lcp);
    TextView ll=tv(11,MUTED,false); ll.setText("VIEW ON ANOTHER DEVICE (SAME WI-FI)"); lc.addView(ll);
    link=tv(16,ACC,true); link.setTextIsSelectable(true); link.setPadding(0,dp(4),0,dp(2)); lc.addView(link);
    linkNote=tv(12,MUTED,false); lc.addView(linkNote);
    LinearLayout lb=new LinearLayout(this); lc.addView(lb);
    Button copy=new Button(this); copy.setAllCaps(false); copy.setText("Copy link"); copy.setOnClickListener(v->{ String u=WebServer.currentUrl(this); if(u==null) return; ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Crib Sonar link",u)); Toast.makeText(this,"Link copied",Toast.LENGTH_SHORT).show(); });
    Button share=new Button(this); share.setAllCaps(false); share.setText("Share link"); share.setOnClickListener(v->{ String u=WebServer.currentUrl(this); if(u==null) return; startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,u),"Share viewer link")); });
    lb.addView(copy,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1)); lb.addView(share,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
    LinearLayout r1=new LinearLayout(this); r1.setPadding(0,dp(8),0,0); root.addView(r1); rateB=stat(r1,"Breathing rate"); rateS=stat(r1,"30 s rhythm");
    LinearLayout r2=new LinearLayout(this); root.addView(r2); last=stat(r2,"Last breath"); range=stat(r2,"Distance"); runt=stat(r2,"Time");
    root.addView(label("Chest movement, last 30 s · dots = detected breaths")); wave=new PlotView(this,0); root.addView(wave,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(190)));
    root.addView(label("Breathing rate over the recording (/min)")); hist=new PlotView(this,1); root.addView(hist,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(150)));
    root.addView(label("Breathing signal by distance")); prof=new PlotView(this,2); root.addView(prof,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(120)));
    Button dimB=new Button(this); dimB.setAllCaps(false); dimB.setText("Dim screen (tap again to restore)"); dimB.setOnClickListener(v->{ dim=!dim; WindowManager.LayoutParams lp=getWindow().getAttributes(); lp.screenBrightness=dim?0.01f:-1f; getWindow().setAttributes(lp); }); root.addView(dimB);
    file=tv(11,MUTED,false); file.setTextIsSelectable(true); root.addView(file); err=tv(12,BAD,false); root.addView(err);
    setContentView(sv); h.post(tick); maybeAutostart(getIntent()); }
  @Override protected void onNewIntent(Intent i){ super.onNewIntent(i); maybeAutostart(i); }
  void maybeAutostart(Intent i){ if(i==null) return; String sp=i.getStringExtra("speaker"); if(sp!=null && !recording()) SonarEngine.speakerMode=sp; if(i.getBooleanExtra("autostart",false) && !recording()) toggle(); }
  TextView label(String s){ TextView l=tv(12,MUTED,false); l.setText(s.toUpperCase(Locale.US)); l.setPadding(0,dp(14),0,dp(4)); return l; }
  boolean recording(){ SonarEngine e=SonarEngine.instance; return e!=null&&e.running; }
  void toggle(){ if(recording()){ startService(new Intent(this,SonarService.class).setAction("stop")); return; }
    List<String> need=new ArrayList<String>(); if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.RECORD_AUDIO);
    if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.POST_NOTIFICATIONS);
    if(!need.isEmpty()){ requestPermissions(need.toArray(new String[0]),1); return; } startRec(); }
  void startRec(){ startForegroundService(new Intent(this,SonarService.class)); }
  @Override public void onRequestPermissionsResult(int c,String[] p,int[] g){ if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) startRec(); else err.setText("Microphone permission is needed to measure."); }
  final Runnable tick=new Runnable(){ public void run(){ update(); h.postDelayed(this,500); } };
  void update(){ SonarEngine e=SonarEngine.instance; boolean rec=recording(); btn.setText(rec?"Stop":"Start measuring");
    String u=WebServer.currentUrl(this); link.setText(u==null?"Not connected to Wi-Fi":u);
    linkNote.setText(u==null?"Connect the phone to Wi-Fi to watch from another device.":rec?"Live now. Open it in a browser on any device on this Wi-Fi.":"The page goes live when you tap Start measuring.");
    if(e==null){ status.setText("Ready"); return; }
    Result r=e.latest; err.setText(e.error==null?"":e.error); file.setText(e.pcmFile==null?"":"Raw recording: "+e.pcmFile.getAbsolutePath());
    if(!rec){ status.setText(r==null?"Stopped":"Stopped · last result shown"); }
    else if(r==null){ status.setText("Measuring · collecting the first 10 seconds…"); }
    else if(r.state==0){ status.setText(String.format(Locale.US,"NO BREATHING SIGNAL%s",Double.isNaN(r.sinceValidBreath)?"":String.format(Locale.US," · steady breathing last seen %.0f s ago",r.sinceValidBreath))); status.setTextColor(BAD); }
    else if(r.state==2){ status.setText("Irregular or moving · rate unreliable ("+r.reason+")"); status.setTextColor(WARN); }
    else { status.setText("Breathing · steady"); status.setTextColor(OK); }
    if(r==null||!rec) status.setTextColor(ACC);
    micLine.setText(e.micInfo==null?"":"Microphones: "+e.micInfo);
    if(r!=null){ if(Double.isNaN(r.rateBreaths)) rateB.setText("–"); else if(r.state==1) rateB.setText(String.format(Locale.US,"%.0f /min",r.rateBreaths)); else if(Math.round(r.rateLow)==Math.round(r.rateHigh)) rateB.setText(String.format(Locale.US,"≈%.0f /min",r.rateBreaths)); else rateB.setText(String.format(Locale.US,"≈%.0f–%.0f",r.rateLow,r.rateHigh)); rateS.setText(Double.isNaN(r.rateRhythm)?"–":r.rhythmStrong?String.format(Locale.US,"%.0f /min",r.rateRhythm):"unclear"); int rc=r.state==1?INK:MUTED; rateB.setTextColor(rc); rateS.setTextColor(rc);
      if(r.state==1){ last.setText(String.format(Locale.US,"%.1f s",r.lastBreathAgo)); last.setTextColor(r.lastBreathAgo<5?OK:r.lastBreathAgo<10?WARN:BAD); }
      else { last.setTextColor(r.state==2?WARN:BAD); last.setText(Double.isNaN(r.sinceValidBreath)?"none":String.format(Locale.US,"%.0f s",r.sinceValidBreath)); if(r.state==0) last.setTextColor(BAD); }
      range.setText(r.signalOk?String.format(Locale.US,"%.0f cm",r.rangeCm):"–"); int s=(int)Math.round(r.runSec); runt.setText(String.format(Locale.US,"%d:%02d",s/60,s%60));
      wave.r=r; prof.r=r; synchronized(e.history){ hist.hist=new ArrayList<double[]>(e.history); } wave.invalidate(); hist.invalidate(); prof.invalidate(); } }
  static class PlotView extends View { final int mode; Result r; List<double[]> hist; final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); final float den;
    PlotView(Activity a,int m){ super(a); mode=m; den=a.getResources().getDisplayMetrics().density; setBackgroundColor(CARD); }
    @Override protected void onDraw(Canvas c){ int w=getWidth(), hh=getHeight(); float L=36*den, B=18*den, T=6*den; p.setTextSize(10*den);
      p.setColor(RULE); p.setStrokeWidth(1); c.drawLine(L,hh-B,w-4*den,hh-B,p);
      if(mode==0&&r!=null&&r.wave.length>1){ float m=0; for(float z:r.wave) m=Math.max(m,Math.abs(z)); if(m==0) m=1; double t0=r.waveT0, dt=1/r.fs, t1=t0+(r.wave.length-1)*dt;
        p.setColor(MUTED); for(double t=Math.ceil(t0/5)*5;t<=t1;t+=5){ float x=(float)(L+(t-t0)/(t1-t0)*(w-L-4*den)); int s=(int)Math.round(t); c.drawText(String.format(Locale.US,"%d:%02d",s/60,s%60),x-12*den,hh-4*den,p); }
        c.drawText(String.format(Locale.US,"%.2f mm",m),2,T+10*den,p); if(!r.signalOk){ p.setColor(BAD); p.setTextSize(13*den); c.drawText("No breathing signal",L+8*den,T+16*den,p); p.setTextSize(10*den); }
        Path path=new Path(); for(int i=0;i<r.wave.length;i++){ float x=(float)(L+(i*dt)/(t1-t0)*(w-L-4*den)); float y=(float)(T+(hh-T-B)/2.0-r.wave[i]/m*((hh-T-B)/2.0)); if(i==0) path.moveTo(x,y); else path.lineTo(x,y); }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2*den); p.setColor(r.signalOk?ACC:MUTED); c.drawPath(path,p); p.setStyle(Paint.Style.FILL); p.setColor(BREATH);
        for(double bt:r.breaths){ int i=(int)Math.round((bt-t0)/dt); if(i<0||i>=r.wave.length) continue; float x=(float)(L+(bt-t0)/(t1-t0)*(w-L-4*den)); float y=(float)(T+(hh-T-B)/2.0-r.wave[i]/m*((hh-T-B)/2.0)); c.drawCircle(x,y,4*den,p); } }
      if(mode==1&&hist!=null&&hist.size()>1){ double tA=hist.get(0)[0], tB=hist.get(hist.size()-1)[0]; double hi=80;
        p.setColor(MUTED); for(int rr=20;rr<=60;rr+=20){ float y=(float)(T+(hh-T-B)*(1-rr/hi)); c.drawText(""+rr,2,y+4*den,p); p.setColor(RULE); c.drawLine(L,y,w-4*den,y,p); p.setColor(MUTED); }
        for(int k=2;k>=1;k--){ Path path=new Path(); boolean on=false; for(double[] q:hist){ double v=q[k]; if(Double.isNaN(v)){ on=false; continue; } float x=(float)(L+(q[0]-tA)/Math.max(1,tB-tA)*(w-L-4*den)); float y=(float)(T+(hh-T-B)*(1-Math.min(hi,v)/hi)); if(on) path.lineTo(x,y); else path.moveTo(x,y); on=true; }
          p.setStyle(Paint.Style.STROKE); p.setStrokeWidth((k==1?2:1.5f)*den); p.setColor(k==1?ACC:MUTED); c.drawPath(path,p); } p.setStyle(Paint.Style.FILL); }
      if(mode==2&&r!=null){ float lo=Float.MAX_VALUE, hi=-Float.MAX_VALUE; for(float[] q:r.profile){ lo=Math.min(lo,q[1]); hi=Math.max(hi,q[1]); } float bw=(w-L-4*den)/r.profile.length;
        for(float[] q:r.profile){ float hgt=Math.max(1,(q[1]-lo)/Math.max(1,hi-lo)*(hh-T-B)); boolean sel=r.rangeCm>=q[0]&&r.rangeCm<q[0]+5; p.setColor(sel?ACC:0xFF3B4A5E); float x=L+q[0]/5*bw; c.drawRect(x+1,hh-B-hgt,x+bw-1,hh-B,p); }
        p.setColor(MUTED); for(int cm=0;cm<=100;cm+=25) c.drawText(cm+" cm",L+cm/5f*bw-8*den,hh-4*den,p); } } }
}
