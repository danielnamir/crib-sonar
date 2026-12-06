package dev.cribsonar;
import android.content.Context; import java.io.*; import java.net.*; import java.util.*;
public class WebServer {
  public static final int PORT=8080; public static volatile String token; public static volatile String url;
  ServerSocket ss; Thread th; final Context ctx; volatile boolean on;
  public WebServer(Context c){ ctx=c; }
  public void start(){
    token=tokenFor(ctx);
    on=true; th=new Thread(() -> { try{ ss=new ServerSocket(PORT); while(on){ final Socket s=ss.accept(); new Thread(() -> handle(s)).start(); } }catch(IOException e){ } },"web"); th.start();
    url=currentUrl(ctx);
  }
  public void stop(){ on=false; try{ if(ss!=null) ss.close(); }catch(IOException ignored){} }
  public static String tokenFor(Context c){ android.content.SharedPreferences sp=c.getSharedPreferences("cribsonar",Context.MODE_PRIVATE); String t=sp.getString("token",null);
    if(t==null){ java.security.SecureRandom r=new java.security.SecureRandom(); StringBuilder b=new StringBuilder(); String a="abcdefghjkmnpqrstuvwxyz23456789"; for(int i=0;i<8;i++) b.append(a.charAt(r.nextInt(a.length()))); t=b.toString(); sp.edit().putString("token",t).apply(); } return t; }
  public static String currentUrl(Context c){ String ip=lanIp(); return ip==null? null : "http://"+ip+":"+PORT+"/?k="+tokenFor(c); }
  static class SecureRandomHolder{ static void init(){ java.security.SecureRandom r=new java.security.SecureRandom(); StringBuilder b=new StringBuilder(); String a="abcdefghjkmnpqrstuvwxyz23456789"; for(int i=0;i<8;i++) b.append(a.charAt(r.nextInt(a.length()))); token=b.toString(); } }
  static String lanIp(){ try{ for(NetworkInterface ni:Collections.list(NetworkInterface.getNetworkInterfaces())){ if(!ni.isUp()||ni.isLoopback()) continue;
        for(InetAddress ad:Collections.list(ni.getInetAddresses())) if(ad instanceof Inet4Address && ad.isSiteLocalAddress() && ni.getName().startsWith("wlan")) return ad.getHostAddress(); }
      for(NetworkInterface ni:Collections.list(NetworkInterface.getNetworkInterfaces())) for(InetAddress ad:Collections.list(ni.getInetAddresses())) if(ad instanceof Inet4Address && ad.isSiteLocalAddress()) return ad.getHostAddress();
    }catch(Exception ignored){} return null; }
  void handle(Socket s){
    try{ s.setSoTimeout(5000); BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream(),"UTF-8")); String line=in.readLine(); if(line==null){ s.close(); return; }
      String[] p=line.split(" "); String path=p.length>1?p[1]:"/"; while((line=in.readLine())!=null && !line.isEmpty()){}
      String q=path.contains("?")?path.substring(path.indexOf('?')+1):""; String base=path.contains("?")?path.substring(0,path.indexOf('?')):path;
      boolean ok=false; for(String kv:q.split("&")) if(kv.equals("k="+token)) ok=true;
      OutputStream o=s.getOutputStream();
      if(!ok){ send(o,"403 Forbidden","text/plain","Open the link shown in the Crib Sonar app (it includes the access code).".getBytes("UTF-8")); }
      else if(base.equals("/")){ InputStream a=ctx.getAssets().open("index.html"); ByteArrayOutputStream bo=new ByteArrayOutputStream(); byte[] b=new byte[8192]; int n; while((n=a.read(b))>0) bo.write(b,0,n); a.close(); send(o,"200 OK","text/html; charset=utf-8",bo.toByteArray()); }
      else if(base.equals("/live.json")){ send(o,"200 OK","application/json",json().getBytes("UTF-8")); }
      else send(o,"404 Not Found","text/plain","not found".getBytes("UTF-8"));
      s.close();
    }catch(Exception e){ try{ s.close(); }catch(IOException ignored){} } }
  static void send(OutputStream o,String st,String ct,byte[] body) throws IOException {
    String h="HTTP/1.1 "+st+"\r\nContent-Type: "+ct+"\r\nContent-Length: "+body.length+"\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"; o.write(h.getBytes("UTF-8")); o.write(body); o.flush(); }
  static String f(double v){ return Double.isNaN(v)||Double.isInfinite(v)?"null":String.format(Locale.US,"%.3f",v); }
  static String json(){ SonarEngine e=SonarEngine.instance; if(e==null) return "{\"status\":\"not recording\"}";
    Result r=e.latest; String st=e.running?"running":(e.status==null?"stopped":e.status);
    if(r==null) return "{\"status\":\""+(e.running?"collecting data":st)+"\"}";
    StringBuilder b=new StringBuilder(8192); b.append("{\"status\":\"").append(e.running?"running":"finished").append("\",\"run_s\":").append(f(r.runSec)).append(",\"win_t0\":").append(f(r.waveT0)).append(",\"fs\":").append(f(r.fs))
      .append(",\"range_cm\":").append(f(r.rangeCm)).append(",\"rate_spectral\":").append(f(r.rateRhythm)).append(",\"rate_breaths\":").append(f(r.rateBreaths)).append(",\"breath_db\":").append(f(r.breathDb))
      .append(",\"motion_db\":").append(f(r.motionDb)).append(",\"wave_sd_mm\":").append(f(r.waveSd)).append(",\"last_breath_ago\":").append(f(r.lastBreathAgo)).append(",\"signal_ok\":").append(r.signalOk).append(",\"state\":").append(r.state).append(",\"rate_low\":").append(f(r.rateLow)).append(",\"rate_high\":").append(f(r.rateHigh)).append(",\"rhythm_strong\":").append(r.rhythmStrong).append(",\"reason\":\"").append(r.reason.replace("\"","'")).append("\",\"mics\":\"").append(r.micInfo.replace("\"","'")).append("\"").append(",\"since_valid_breath\":").append(f(r.sinceValidBreath)).append(",\"breaths\":[");
    for(int i=0;i<r.breaths.length;i++){ if(i>0) b.append(','); b.append(f(r.breaths[i])); } b.append("],\"wave\":[");
    for(int i=0;i<r.wave.length;i++){ if(i>0) b.append(','); b.append(String.format(Locale.US,"%.4f",r.wave[i])); } b.append("],\"profile\":[");
    for(int i=0;i<r.profile.length;i++){ if(i>0) b.append(','); b.append('[').append(f(r.profile[i][0])).append(',').append(f(r.profile[i][1])).append(",0]"); } b.append("],\"history\":[");
    synchronized(e.history){ int s0=Math.max(0,e.history.size()-1800); for(int i=s0;i<e.history.size();i++){ double[] h=e.history.get(i); if(i>s0) b.append(','); b.append('[').append(f(h[0])).append(',').append(f(h[1])).append(',').append(f(h[2])).append(',').append(f(h[3])).append(',').append(h.length>4?String.valueOf((int)h[4]):"null").append(']'); } }
    b.append("]}"); return b.toString(); }
}
