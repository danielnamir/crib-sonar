import android.media.*;
public class SonarTest {
  static final int SR = 48000;
  static final double[] F = {14000,16000,17000,18000,19000,20000,21000,22000};
  static double goertzel(short[] x, int off, int n, double f) {
    double w = 2*Math.PI*f/SR, c = 2*Math.cos(w), s1=0, s2=0;
    for (int i=0;i<n;i++){ double h=0.5-0.5*Math.cos(2*Math.PI*i/(n-1)); double s=x[off+i]*h + c*s1 - s2; s2=s1; s1=s; }
    return s1*s1 + s2*s2 - c*s1*s2;
  }
  public static void main(String[] a) throws Exception {
    android.os.Looper.prepare();
    int[] sources = {9,6,1,5}; String[] names={"UNPROCESSED","VOICE_RECOGNITION","MIC","CAMCORDER"};
    double amp = a.length>0 ? Double.parseDouble(a[0]) : 0.3;
    // play signal: 0.5s silence, then each tone 0.4s with 20ms fades, 0.1s gaps
    int seg = (int)(0.4*SR), gap=(int)(0.1*SR), lead=(int)(0.5*SR), fade=(int)(0.02*SR);
    int total = lead + F.length*(seg+gap);
    short[] play = new short[total*2];
    for (int k=0;k<F.length;k++){ int st=lead+k*(seg+gap);
      for(int i=0;i<seg;i++){ double e=Math.min(1,Math.min(i,seg-1-i)/(double)fade);
        short v=(short)(32767*amp*e*Math.sin(2*Math.PI*F[k]*i/SR)); play[2*(st+i)]=v; play[2*(st+i)+1]=v; } }
    for (int si=0; si<sources.length; si++){
      int recLen = total + SR/2;
      AudioRecord r;
      try { r = new AudioRecord(sources[si], SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, Math.max(AudioRecord.getMinBufferSize(SR,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)*4, 48000)); }
      catch (Throwable t){ System.out.println(names[si]+": create failed "+t); continue; }
      if (r.getState()!=AudioRecord.STATE_INITIALIZED){ System.out.println(names[si]+": not initialized"); r.release(); continue; }
      AudioTrack tr = new AudioTrack.Builder()
        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setAudioFormat(new AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(play.length*2).build();
      tr.write(play,0,play.length);
      short[] rec = new short[recLen];
      r.startRecording(); int got=0;
      int warm = r.read(new short[SR/5],0,SR/5); // discard 200ms
      tr.play();
      while (got<recLen){ int n=r.read(rec,got,Math.min(4800,recLen-got)); if(n<=0)break; got+=n; }
      r.stop(); r.release(); tr.stop(); tr.release();
      int win=2400; // 50ms
      StringBuilder sb=new StringBuilder(names[si]+String.format(" (got %d samples, routed? peak=%d)\n", got, peak(rec,got)));
      for (double f: F){
        double noise=Double.MAX_VALUE, sig=0;
        for(int o=0;o+win<=got;o+=win/2){ double p=goertzel(rec,o,win,f); if(o< SR*3/10) noise=Math.min(noise, p)==0?noise:Math.min(noise,p); sig=Math.max(sig,p);}
        // noise: median-ish of windows in first 0.3s (before tones arrive)
        java.util.ArrayList<Double> ns=new java.util.ArrayList<>(); for(int o=0;o+win<=SR*3/10;o+=win/2) ns.add(goertzel(rec,o,win,f));
        java.util.Collections.sort(ns); double nm=ns.get(ns.size()/2)+1e-9;
        sb.append(String.format("  %5.0f Hz: tone %6.1f dBFS   noise %6.1f dBFS   SNR %5.1f dB\n", f, db(sig,win), db(nm,win), 10*Math.log10(sig/nm)));
      }
      System.out.print(sb); System.out.flush(); Thread.sleep(300);
    }
    System.exit(0);
  }
  static { }
  static int peak(short[] x,int n){int p=0;for(int i=0;i<n;i++)p=Math.max(p,Math.abs(x[i]));return p;}
  static double db(double p,int win){ double amp = 2*Math.sqrt(p)/(win*0.5); return 20*Math.log10(amp/32768+1e-12); }
}
