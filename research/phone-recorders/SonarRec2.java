import android.media.*;
import java.io.*;
public class SonarRec2 {
  // args: secs amp source P delaySecs outfile
  public static void main(String[] a) throws Exception {
    android.os.Looper.prepare();
    int SR=48000; double secs=Double.parseDouble(a[0]), amp=Double.parseDouble(a[1]); int src=Integer.parseInt(a[2]), P=Integer.parseInt(a[3]);
    double delay=Double.parseDouble(a[4]); String outf=a[5];
    double f0=18000,f1=21000,T=P/(double)SR; int nCh=(SR+P-1)/P; short[] buf=new short[P*nCh*2];
    int e=P/20;
    for(int k=0;k<nCh;k++) for(int i=0;i<P;i++){ double t=i/(double)SR; double w=1;
      if(i<e) w=0.5-0.5*Math.cos(Math.PI*i/e); else if(i>P-1-e) w=0.5-0.5*Math.cos(Math.PI*(P-1-i)/e);
      short v=(short)(32767*amp*w*Math.sin(2*Math.PI*(f0*t+(f1-f0)/(2*T)*t*t))); buf[2*(k*P+i)]=v; buf[2*(k*P+i)+1]=v; }
    if(delay>0){ System.out.println("waiting "+delay+" s"); System.out.flush(); Thread.sleep((long)(delay*1000)); }
    AudioTrack tr=new AudioTrack.Builder()
      .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
      .setAudioFormat(new AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
      .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(buf.length*2).build();
    tr.write(buf,0,buf.length); tr.setLoopPoints(0,P*nCh,-1);
    AudioRecord r=new AudioRecord(src,SR,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,SR*2);
    if(r.getState()!=AudioRecord.STATE_INITIALIZED){System.out.println("rec init failed");System.exit(2);}
    int total=(int)(secs*SR); short[] rec=new short[total];
    tr.play(); Thread.sleep(300); r.startRecording(); long ts=System.currentTimeMillis(); int got=0;
    while(got<total){int n=r.read(rec,got,Math.min(4800,total-got)); if(n<=0)break; got+=n;}
    r.stop(); r.release(); tr.stop(); tr.release();
    DataOutputStream o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(outf)));
    for(int i=0;i<got;i++){o.writeByte(rec[i]&0xff);o.writeByte((rec[i]>>8)&0xff);} o.close();
    int pk=0; for(int i=0;i<got;i++)pk=Math.max(pk,Math.abs(rec[i]));
    System.out.println("recorded "+got+" samples, peak "+pk+", started at epoch_ms "+ts); System.exit(0);
  }
}
