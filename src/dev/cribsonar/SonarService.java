package dev.cribsonar;
import android.app.*; import android.content.*; import android.content.pm.ServiceInfo; import android.os.*;
public class SonarService extends Service {
  static final String CH="sonar"; PowerManager.WakeLock wl; SonarEngine engine; WebServer web;
  @Override public IBinder onBind(Intent i){ return null; }
  @Override public int onStartCommand(Intent intent,int flags,int id){
    if(intent!=null && "stop".equals(intent.getAction())){ stopSelf(); return START_NOT_STICKY; }
    NotificationManager nm=getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel(CH,"Recording",NotificationManager.IMPORTANCE_LOW));
    PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
    PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,SonarService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
    Notification n=new Notification.Builder(this,CH).setContentTitle("Crib Sonar is recording").setContentText("Experimental. Not a safety monitor.")
      .setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true).setContentIntent(open)
      .addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build();
    if(Build.VERSION.SDK_INT>=29) startForeground(1,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE); else startForeground(1,n);
    if(wl==null){ wl=((PowerManager)getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"cribsonar:rec"); wl.acquire(12*60*60*1000L); }
    if(engine==null){ engine=new SonarEngine(this); SonarEngine.instance=engine; engine.start(); }
    if(web==null){ web=new WebServer(this); web.start(); }
    return START_NOT_STICKY;
  }
  @Override public void onDestroy(){ if(engine!=null) engine.stop(); if(web!=null) web.stop(); if(wl!=null&&wl.isHeld()) wl.release(); super.onDestroy(); }
}
