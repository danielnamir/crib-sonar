import android.media.*;
import java.io.*;
public class SonarCue {
  public static void main(String[] a) throws Exception {
    android.os.Looper.prepare();
    final int SR=48000, P=480; double f0=18000, f1=21000, T=P/(double)SR;
    double secs=Double.parseDouble(a[0]), amp=Double.parseDouble(a[1]); int src=Integer.parseInt(a[2]);
    double period=Double.parseDouble(a[3]), lead=10;
    final int total=(int)((secs+1)*SR); final short[] out=new short[total*2];
    double[] ch=new double[P];
    for(int i=0;i<P;i++){double t=i/(double)SR; double w=1;int e=24; if(i<e)w=0.5-0.5*Math.cos(Math.PI*i/e); else if(i>P-1-e)w=0.5-0.5*Math.cos(Math.PI*(P-1-i)/e); ch[i]=amp*w*Math.sin(2*Math.PI*(f0*t+(f1-f0)/(2*T)*t*t));}
    double[] mix=new double[total];
    for(int i=0;i<total;i++) mix[i]=ch[i%P];
    // countdown beeps: 1 kHz, 120 ms, at 0..9 s
    for(int s=0;s<10;s++) addTone(mix,SR,s,0.12,1000,1000,0.15);
    // breath cues: rising at inhale, falling at exhale
    for(double t=lead;t<secs;t+=period){ addTone(mix,SR,t,0.25,600,900,0.18); if(t+period/2<secs) addTone(mix,SR,t+period/2,0.25,900,600,0.18);} 
    for(int i=0;i<total;i++){short v=(short)Math.max(-32767,Math.min(32767,32767*mix[i])); out[2*i]=v; out[2*i+1]=v;}
    final AudioTrack tr=new AudioTrack.Builder()
      .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
      .setAudioFormat(new AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
      .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(SR*2*2).build();
    AudioRecord r=new AudioRecord(src,SR,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,SR*2);
    if(r.getState()!=AudioRecord.STATE_INITIALIZED){System.out.println("rec init failed");System.exit(2);}
    Thread wr=new Thread(()->{ int off=0; while(off<out.length){int n=tr.write(out,off,Math.min(9600,out.length-off)); if(n<=0)break; off+=n;} });
    r.startRecording(); tr.play(); wr.start();
    int rl=(int)(secs*SR); short[] rec=new short[rl]; int got=0;
    while(got<rl){int n=r.read(rec,got,Math.min(4800,rl-got)); if(n<=0)break; got+=n;}
    r.stop(); r.release(); wr.join(5000); tr.stop(); tr.release();
    DataOutputStream o=new DataOutputStream(new BufferedOutputStream(new FileOutputStream("/data/local/tmp/sonar.pcm")));
    for(int i=0;i<got;i++){o.writeByte(rec[i]&0xff);o.writeByte((rec[i]>>8)&0xff);} o.close();
    int pk=0; for(int i=0;i<got;i++)pk=Math.max(pk,Math.abs(rec[i]));
    System.out.println("recorded "+got+" samples, peak "+pk); System.exit(0);
  }
  static void addTone(double[] m,int SR,double t0,double dur,double fa,double fb,double amp){
    int s=(int)(t0*SR), n=(int)(dur*SR); double ph=0;
    for(int i=0;i<n&&s+i<m.length;i++){ double f=fa+(fb-fa)*i/(double)n; ph+=2*Math.PI*f/SR; double w=Math.sin(Math.PI*i/n); m[s+i]+=amp*w*Math.sin(ph);} }
}
