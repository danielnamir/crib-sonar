import android.media.*;
import java.io.*;
public class SonarRec3 {
  // args: secs amp source P delaySecs outfile   (streams to file; stops early if /data/local/tmp/sonar.stop exists)
  public static void main(String[] a) throws Exception {
    android.os.Looper.prepare();
    int SR=48000; double secs=Double.parseDouble(a[0]), amp=Double.parseDouble(a[1]); int src=Integer.parseInt(a[2]), P=Integer.parseInt(a[3]);
    double delay=Double.parseDouble(a[4]); String outf=a[5]; File stop=new File("/data/local/tmp/sonar.stop");
    double f0=18000,f1=21000,T=P/(double)SR; int nCh=(SR+P-1)/P; short[] buf=new short[P*nCh*2]; int e=P/20;
    for(int k=0;k<nCh;k++) for(int i=0;i<P;i++){ double t=i/(double)SR; double w=1;
      if(i<e) w=0.5-0.5*Math.cos(Math.PI*i/e); else if(i>P-1-e) w=0.5-0.5*Math.cos(Math.PI*(P-1-i)/e);
      short v=(short)(32767*amp*w*Math.sin(2*Math.PI*(f0*t+(f1-f0)/(2*T)*t*t))); buf[2*(k*P+i)]=v; buf[2*(k*P+i)+1]=v; }
    if(delay>0){ System.out.println("waiting "+delay+" s"); System.out.flush(); long end=System.currentTimeMillis()+(long)(delay*1000); while(System.currentTimeMillis()<end){ if(stop.exists()){System.out.println("stopped during delay");System.exit(0);} Thread.sleep(200);} }
    AudioTrack tr=new AudioTrack.Builder()
      .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
      .setAudioFormat(new AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
      .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(buf.length*2).build();
    tr.write(buf,0,buf.length); tr.setLoopPoints(0,P*nCh,-1);
    AudioRecord r=new AudioRecord(src,SR,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,SR*2);
    if(r.getState()!=AudioRecord.STATE_INITIALIZED){System.out.println("rec init failed");System.exit(2);}
    FileOutputStream fo=new FileOutputStream(outf);
    long total=(long)(secs*SR), got=0; short[] chunk=new short[4800]; byte[] bb=new byte[9600]; int pk=0; boolean stopped=false;
    tr.play(); Thread.sleep(300); r.startRecording(); long ts=System.currentTimeMillis();
    System.out.println("recording started epoch_ms "+ts); System.out.flush();
    while(got<total){ int n=r.read(chunk,0,(int)Math.min(4800,total-got)); if(n<=0)break;
      for(int i=0;i<n;i++){ bb[2*i]=(byte)(chunk[i]&0xff); bb[2*i+1]=(byte)((chunk[i]>>8)&0xff); pk=Math.max(pk,Math.abs(chunk[i])); }
      fo.write(bb,0,2*n); got+=n;
      if(got%(SR*5)<4800){ fo.flush(); if(stop.exists()){stopped=true;break;} } }
    fo.close(); r.stop(); r.release(); tr.stop(); tr.release();
    System.out.println((stopped?"STOPPED early: ":"")+"recorded "+got+" samples ("+(got/SR)+" s), peak "+pk); System.exit(0);
  }
}
