package dev.cribsonar;
import android.content.Context; import android.media.*; import java.io.*; import java.util.*;
public class SonarEngine {
  public static final int SR=48000, P=2048, D=2; public static final double WIN=30, RMIN=15, RMAX=70, BMIN=15, BMAX=80, PROF_MAX=100, MIN_SD_MM=0.01, MIN_SIGNAL_DB=-80;
  // movement guardrail thresholds (set from recordings; see notes in Result)
  public static boolean DETREND=false, RHYTHM_GAP=true; public static double RHYTHM_STRONG=10.0; public static double MOVE_SD_MM=0.10, MOVE_SPIKE_RATIO=6.0, AGREE_FRAC=0.25;
  public static volatile SonarEngine instance;
  public volatile Result latest; public volatile String status="idle"; public volatile String error=null; public volatile String micInfo=""; public static volatile String speakerMode="right"; // both | left | right
  public final List<double[]> history=Collections.synchronizedList(new ArrayList<double[]>());
  public File pcmFile; public volatile boolean running; double lastValidBreathT=Double.NaN;
  final Context ctx; final int k0,K; final float[] cosT=new float[P], sinT=new float[P]; final double[] Cre,Cim,Cm2, wk;
  final int G; public int nMic=1; float[][][] rRe, rIm; double[][] aRe, aIm; long groups=0; int aN=0; long frames=0; // package-visible for offline diagnostics
  AudioTrack track; AudioRecord rec; Thread recT, anaT; FileOutputStream pcmOut; int prevVol=-1; AudioManager am; int recChannels=1;
  public SonarEngine(Context c){ ctx=c; double bw=SR/(double)P; k0=(int)Math.ceil(18000/bw); int k1=(int)Math.floor(21000/bw); K=k1-k0+1;
    for(int i=0;i<P;i++){cosT[i]=(float)Math.cos(2*Math.PI*i/P); sinT[i]=(float)Math.sin(2*Math.PI*i/P);}
    double[] ch=chirp(1.0); Cre=new double[K]; Cim=new double[K]; Cm2=new double[K];
    for(int k=0;k<K;k++){int bin=k0+k,idx=0; double r=0,q=0; for(int i=0;i<P;i++){ r+=ch[i]*cosT[idx]; q-=ch[i]*sinT[idx]; idx+=bin; if(idx>=P) idx-=P; } Cre[k]=r;Cim[k]=q;Cm2[k]=r*r+q*q;}
    wk=new double[K]; for(int k=0;k<K;k++) wk[k]=0.5-0.5*Math.cos(2*Math.PI*(k+0.5)/K);
    G=(int)Math.round(WIN*SR/(double)P/D); setMics(1); }
  public void setMics(int n){ nMic=n; rRe=new float[n][G][K]; rIm=new float[n][G][K]; aRe=new double[n][K]; aIm=new double[n][K]; groups=0; aN=0; }
  static double[] chirp(double amp){ double T=P/(double)SR; int e=P/20; double[] c=new double[P];
    for(int i=0;i<P;i++){double t=i/(double)SR; double w=1; if(i<e)w=0.5-0.5*Math.cos(Math.PI*i/e); else if(i>P-1-e)w=0.5-0.5*Math.cos(Math.PI*(P-1-i)/e); c[i]=amp*w*Math.sin(2*Math.PI*(18000*t+3000/(2*T)*t*t));} return c; }

  public synchronized void start(){
    if(running) return; error=null; history.clear(); latest=null; frames=0; lastValidBreathT=Double.NaN;
    am=(AudioManager)ctx.getSystemService(Context.AUDIO_SERVICE);
    prevVol=am.getStreamVolume(AudioManager.STREAM_MUSIC); int max=am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    try{ am.setStreamVolume(AudioManager.STREAM_MUSIC,(int)Math.round(max*0.8),0);}catch(Exception ex){ error="Could not set volume: "+ex.getMessage(); }
    int nCh=(SR+P-1)/P; double[] c=chirp(0.7); short[] buf=new short[P*nCh*2];
    boolean pl=!"right".equals(speakerMode), pr=!"left".equals(speakerMode); for(int k=0;k<nCh;k++) for(int i=0;i<P;i++){short v=(short)Math.round(32767*c[i]); buf[2*(k*P+i)]=pl?v:0; buf[2*(k*P+i)+1]=pr?v:0;}
    track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
      .setAudioFormat(new AudioFormat.Builder().setSampleRate(SR).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
      .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(buf.length*2).build();
    track.write(buf,0,buf.length); track.setLoopPoints(0,P*nCh,-1);
    rec=null; recChannels=1;
    try{ AudioRecord r2=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,SR,AudioFormat.CHANNEL_IN_STEREO,AudioFormat.ENCODING_PCM_16BIT,SR*4); if(r2.getState()==AudioRecord.STATE_INITIALIZED){ rec=r2; recChannels=2; } else r2.release(); }catch(Exception ignored){}
    if(rec==null) rec=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,SR,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,SR*2);
    if(rec.getState()!=AudioRecord.STATE_INITIALIZED){ error="Microphone could not be opened"; status="error"; track.release(); restoreVolume(); return; }
    setMics(recChannels); micInfo=(recChannels==2?"2 microphones (checking…)":"1 microphone")+" · speaker "+speakerMode;
    try{ File dir=ctx.getExternalFilesDir(null); String ts=new java.text.SimpleDateFormat("yyyyMMdd_HHmmss",Locale.US).format(new Date()); pcmFile=new File(dir,"cribsonar_"+ts+(recChannels==2?"_stereo":"")+("both".equals(speakerMode)?"":"_spk"+speakerMode)+".pcm"); pcmOut=new FileOutputStream(pcmFile);}catch(Exception ex){ pcmOut=null; pcmFile=null; }
    running=true; status="recording"; track.play(); rec.startRecording();
    recT=new Thread(this::recLoop,"sonar-rec"); recT.setPriority(Thread.MAX_PRIORITY); recT.start();
    anaT=new Thread(this::anaLoop,"sonar-ana"); anaT.start(); instance=this;
  }
  public synchronized void stop(){
    if(!running) return; running=false;
    try{ recT.join(2000);}catch(Exception ignored){} try{ anaT.interrupt(); anaT.join(3000);}catch(Exception ignored){}
    try{ rec.stop(); }catch(Exception ignored){} rec.release(); try{ track.stop(); }catch(Exception ignored){} track.release();
    try{ if(pcmOut!=null) pcmOut.close(); }catch(Exception ignored){} restoreVolume(); status="stopped";
  }
  void restoreVolume(){ try{ if(prevVol>=0) am.setStreamVolume(AudioManager.STREAM_MUSIC,prevVol,0);}catch(Exception ignored){} }

  // duplicate-channel check: if the two channels are (nearly) identical, use one mic only
  int dupChecked=0; double dupCorrSum=0; int dupN=0;
  void recLoop(){ int C=recChannels; short[] il=new short[P*C]; short[][] ch=new short[C][P]; byte[] bb=new byte[2*P*C];
    while(running){ int got=0; while(got<P*C&&running){ int n=rec.read(il,got,P*C-got); if(n<=0){ error="Microphone read failed ("+n+")"; running=false; break; } got+=n; }
      if(got<P*C) break;
      for(int i=0;i<P;i++) for(int c=0;c<C;c++) ch[c][i]=il[i*C+c];
      if(C==2 && nMic==2 && dupChecked==0 && frames>=24){ double sxy=0,sxx=0,syy=0; for(int i=0;i<P;i++){ double x=ch[0][i], y=ch[1][i]; sxy+=x*y; sxx+=x*x; syy+=y*y; }
        dupCorrSum+= sxy/Math.sqrt(sxx*syy+1e-9); dupN++;
        if(dupN==24){ double corr=dupCorrSum/dupN; if(corr>0.995){ synchronized(this){ setMics(1); } micInfo=String.format(Locale.US,"1 microphone (stereo channels identical, r=%.3f) · speaker %s",corr,speakerMode); }
          else micInfo=String.format(Locale.US,"2 microphones (channel similarity r=%.2f) · speaker %s",corr,speakerMode); dupChecked=1; } }
      short[][] use = nMic==2? ch : new short[][]{ch[0]};
      processFrame(use);
      if(pcmOut!=null){ for(int i=0;i<P*C;i++){ bb[2*i]=(byte)(il[i]&0xff); bb[2*i+1]=(byte)((il[i]>>8)&0xff);} try{ pcmOut.write(bb);}catch(Exception ex){ pcmOut=null; } }
    } }
  void processFrame(short[][] b){
    int M=Math.min(nMic,b.length);
    for(int m=0;m<M;m++) for(int k=0;k<K;k++){ int bin=k0+k, idx=0; double r=0,q=0; short[] x=b[m]; for(int i=0;i<P;i++){ float v=x[i]; r+=v*cosT[idx]; q-=v*sinT[idx]; idx+=bin; if(idx>=P) idx-=P; }
      aRe[m][k]+=(r*Cre[k]+q*Cim[k])/Cm2[k]; aIm[m][k]+=(q*Cre[k]-r*Cim[k])/Cm2[k]; }
    if(++aN==D){ synchronized(this){ int slot=(int)(groups%G); for(int m=0;m<M;m++) for(int k=0;k<K;k++){ rRe[m][slot][k]=(float)(aRe[m][k]/D); rIm[m][slot][k]=(float)(aIm[m][k]/D); aRe[m][k]=0; aIm[m][k]=0; } groups++; } aN=0; }
    frames++;
  }
  void anaLoop(){ while(running){ try{ Thread.sleep(2000);}catch(InterruptedException ie){ return; }
      try{ Result r=analyze(); if(r!=null){ latest=r; history.add(new double[]{r.runSec, r.state>0?r.rateBreaths:Double.NaN, (r.state>0&&r.rhythmStrong)?r.rateRhythm:Double.NaN, r.rangeCm, r.state}); if(history.size()>3000) history.remove(0);} }catch(Throwable t){ error="Analysis: "+t; } } }

  static class Mic { int bo; double[] s, s1; double rhythmPeakiness; boolean rhythmStrong; double sdRaw, breathDb, motionDb, rangeCm, rhythm; float[][] profile; boolean ok; }
  Mic analyzeMic(float[][] Re, float[][] Im, int n, double fs){ return analyzeMic(Re,Im,n,fs,-1); }
  Mic analyzeMic(float[][] Re, float[][] Im, int n, double fs, int forceBo){
    double[] mr=new double[K], mi=new double[K]; for(int g=0;g<n;g++) for(int k=0;k<K;k++){ mr[k]+=Re[g][k]; mi[k]+=Im[g][k]; }
    int dp=0; double best=0; for(int t=0;t<P;t++){ double r=0,q=0; for(int k=0;k<K;k++){ int m=(int)(((long)(k0+k)*t)%P); double co=cosT[m], si=sinT[m]; r+=wk[k]*(mr[k]*co-mi[k]*si); q+=wk[k]*(mr[k]*si+mi[k]*co);} double mm=(r*r+q*q)/((double)n*n); if(mm>best){best=mm;dp=t;} }
    int nT=(int)(PROF_MAX*2.8)+40; double[][] hr=new double[n][nT], hi=new double[n][nT];
    int[][] mIdx=new int[nT][K]; for(int o=0;o<nT;o++){ int t=(dp-20+o+P)%P; for(int k=0;k<K;k++) mIdx[o][k]=(int)(((long)(k0+k)*t)%P); }
    for(int g=0;g<n;g++) for(int o=0;o<nT;o++){ double r=0,q=0; int[] mm=mIdx[o]; for(int k=0;k<K;k++){ double co=cosT[mm[k]], si=sinT[mm[k]]; double w=wk[k]; r+=w*(Re[g][k]*co-Im[g][k]*si); q+=w*(Re[g][k]*si+Im[g][k]*co);} hr[g][o]=r; hi[g][o]=q; }
    int nf=(int)Math.round(BMAX-BMIN)+1; double[][] fc=new double[nf][n], fsn=new double[nf][n]; double[] hw=new double[n];
    for(int g=0;g<n;g++) hw[g]=0.5-0.5*Math.cos(2*Math.PI*g/(n-1));
    for(int j=0;j<nf;j++){ double f=(BMIN+j)/60.0; for(int g=0;g<n;g++){ double ph=2*Math.PI*f*g/fs; fc[j][g]=Math.cos(ph)*hw[g]; fsn[j][g]=Math.sin(ph)*hw[g]; } }
    double[] brP=new double[nT], bpm=new double[nT], dyn=new double[nT];
    for(int o=0;o<nT;o++){ double ar=0,ai=0; for(int g=0;g<n;g++){ ar+=hr[g][o]; ai+=hi[g][o]; } ar/=n; ai/=n;
      double[] u=new double[n], v=new double[n]; for(int g=0;g<n;g++){ u[g]=hr[g][o]-ar; v[g]=hi[g][o]-ai; dyn[o]+=u[g]*u[g]+v[g]*v[g]; } dyn[o]/=n;
      if(DETREND){ int hwD=(int)Math.round(2.0*fs); double[] cu=new double[n+1], cv=new double[n+1]; for(int g=0;g<n;g++){ cu[g+1]=cu[g]+u[g]; cv[g+1]=cv[g]+v[g]; }
        double[] u2=new double[n], v2=new double[n]; for(int g=0;g<n;g++){ int a0=Math.max(0,g-hwD), a1=Math.min(n,g+hwD+1); u2[g]=u[g]-(cu[a1]-cu[a0])/(a1-a0); v2[g]=v[g]-(cv[a1]-cv[a0])/(a1-a0); } u=u2; v=v2; }
      double pk=0; int pj=0; for(int j=0;j<nf;j++){ double r1=0,q1=0,r2=0,q2=0; double[] C=fc[j], S=fsn[j];
        for(int g=0;g<n;g++){ r1+=u[g]*C[g]+v[g]*S[g]; q1+=v[g]*C[g]-u[g]*S[g]; r2+=u[g]*C[g]-v[g]*S[g]; q2+=v[g]*C[g]+u[g]*S[g]; }
        double p=r1*r1+q1*q1+r2*r2+q2*q2; if(p>pk){pk=p;pj=j;} }
      brP[o]=pk/((double)n*n); bpm[o]=BMIN+pj; }
    int bo=-1; double bv=0; if(forceBo>=0 && forceBo<nT){ bo=forceBo; bv=brP[bo]; } else for(int o=20+(int)(RMIN*2.8); o<Math.min(nT,20+(int)(RMAX*2.8)); o++) if(brP[o]>bv){bv=brP[o];bo=o;}
    double lam=34300.0/19500; double[] ph=new double[n]; double prev=0, acc=0;
    for(int g=0;g<n;g++){ double p0=Math.atan2(hi[g][bo],hr[g][bo]); if(g>0){ double d=p0-prev; while(d>Math.PI)d-=2*Math.PI; while(d<-Math.PI)d+=2*Math.PI; acc+=d; } prev=p0; ph[g]=acc*lam/(4*Math.PI)*10; }
    int hw2=(int)Math.round(1.5*fs); double[] s1=new double[n]; for(int g=0;g<n;g++){ double m=0; int c=0; for(int j=-hw2;j<=hw2;j++){ int q=g+j; if(q>=0&&q<n){ m+=ph[q]; c++; } } s1[g]=ph[g]-m/c; }
    Mic r=new Mic(); r.bo=bo; r.s1=s1; r.s=new double[n]; for(int g=0;g<n;g++){ double m=0; int c=0; for(int j=-1;j<=1;j++){ int q=g+j; if(q>=0&&q<n){ m+=s1[q]; c++; } } r.s[g]=m/c; }
    r.sdRaw=robustSd(r.s); r.breathDb=10*Math.log10(bv/best+1e-30); r.rangeCm=(bo-20)/2.8; r.rhythm=bpm[bo];
    { int nb2=(int)Math.round((BMAX-BMIN)/0.5)+1; double[] sp=new double[nb2]; for(int j=0;j<nb2;j++){ double f=(BMIN+0.5*j)/60.0, re=0, im=0; for(int g=0;g<n;g++){ double w=hw[g]; re+=w*s1[g]*Math.cos(2*Math.PI*f*g/fs); im+=w*s1[g]*Math.sin(2*Math.PI*f*g/fs);} sp[j]=re*re+im*im; }
      double[] so=sp.clone(); Arrays.sort(so); double med=so[nb2/2]+1e-30; int jr=(int)Math.round((r.rhythm-BMIN)/0.5); double pk=0; for(int j=Math.max(0,jr-2);j<=Math.min(nb2-1,jr+2);j++) pk=Math.max(pk,sp[j]);
      r.rhythmPeakiness=pk/med; r.rhythmStrong = r.rhythmPeakiness>=RHYTHM_STRONG && r.rhythm>BMIN+2; }
    double md=0; for(int o=Math.max(0,bo-14);o<Math.min(nT,bo+14);o++) md=Math.max(md,dyn[o]); r.motionDb=10*Math.log10(md/best+1e-30);
    int nb=(int)(PROF_MAX/5); r.profile=new float[nb][2]; for(int b=0;b<nb;b++){ int a0=20+(int)(b*5*2.8), a1=Math.min(nT,20+(int)((b+1)*5*2.8)); double m=0; for(int o=a0;o<a1;o++) m=Math.max(m,brP[o]); r.profile[b][0]=b*5; r.profile[b][1]=(float)(10*Math.log10(m/best+1e-30)); }
    r.ok = r.sdRaw>=MIN_SD_MM && r.breathDb>=MIN_SIGNAL_DB; return r; }
  static double hfRatio(double[] x,double fs){ int n=x.length; double lo=0, hi=0;
    for(double f=0.25; f<=4.5; f+=0.05){ double r=0,q=0; for(int g=0;g<n;g++){ double w=0.5-0.5*Math.cos(2*Math.PI*g/(n-1)); double ph=2*Math.PI*f*g/fs; r+=w*x[g]*Math.cos(ph); q+=w*x[g]*Math.sin(ph);} double p=r*r+q*q; if(f<=1.3) lo+=p; else if(f>=1.6) hi+=p; }
    return hi/(lo+1e-30); }
  static double robustSd(double[] s){ double[] ab=new double[s.length]; for(int g=0;g<s.length;g++) ab[g]=Math.abs(s[g]); Arrays.sort(ab); return 1.4826*ab[s.length/2]+1e-9; }
  static List<Integer> peaks(double[] s,double fs,double sdRaw){ return peaks(s,fs,sdRaw,0.6); }
  static List<Integer> peaks(double[] s,double fs,double sdRaw,double minGapS){ int n=s.length; double sd=Math.max(sdRaw,MIN_SD_MM); int kk=Math.max(1,(int)Math.floor(0.25*fs)), minGap=(int)Math.round(minGapS*fs); List<Integer> pks=new ArrayList<Integer>();
    for(int g=kk; g<n-kk; g++){ boolean mx=true; for(int j=-kk;j<=kk;j++) if(s[g+j]>s[g]){mx=false;break;} if(!mx||s[g]<0.3*sd) continue;
      if(!pks.isEmpty()){ int last=pks.get(pks.size()-1); double tr=Double.MAX_VALUE; for(int q=last;q<=g;q++) tr=Math.min(tr,s[q]);
        if(g-last<minGap || Math.min(s[g],s[last])-tr<0.8*sd){ if(s[g]>s[last]&&g-last<minGap) pks.set(pks.size()-1,g); continue; } }
      pks.add(g); } return pks; }
  static double b2bRate(List<Integer> pks,double fs){ if(pks.size()<3) return Double.NaN; double[] iv=new double[pks.size()-1]; for(int i=1;i<pks.size();i++) iv[i-1]=(pks.get(i)-pks.get(i-1))/fs; Arrays.sort(iv); return 60/iv[iv.length/2]; }

  Result analyze(){
    int n; long gEnd; int M; float[][][] Re, Im;
    synchronized(this){ gEnd=groups; M=nMic; n=(int)Math.min(G,gEnd); if(n<(int)(10*SR/(double)P/D)) return null; Re=new float[M][n][]; Im=new float[M][n][];
      for(int m=0;m<M;m++) for(int i=0;i<n;i++){ int slot=(int)((gEnd-n+i)%G); Re[m][i]=rRe[m][slot].clone(); Im[m][i]=rIm[m][slot].clone(); } }
    double fs=SR/(double)P/D; Mic[] mics=new Mic[M]; for(int m=0;m<M;m++) mics[m]=analyzeMic(Re[m],Im[m],n,fs);
    // pick primary = valid mic with strongest breathing signal; fuse with the other if it is valid and correlated
    double[] micB2b=new double[M]; int[] score=new int[M];
    for(int m=0;m<M;m++){ micB2b[m]=b2bRate(peaks(mics[m].s,fs,mics[m].sdRaw,mics[m].rhythmStrong?Math.max(0.6,0.5*60.0/mics[m].rhythm):0.6),fs);
      boolean cons=mics[m].rhythmStrong && !Double.isNaN(micB2b[m]) && Math.abs(micB2b[m]-mics[m].rhythm)<=AGREE_FRAC*micB2b[m]; score[m]=(mics[m].ok?2:0)+(cons?1:0); }
    int pi=0; for(int m=1;m<M;m++){ boolean better = score[m]>score[pi] || (score[m]==score[pi] && mics[m].breathDb>mics[pi].breathDb); if(better) pi=m; }
    Mic P0=mics[pi]; double[] s=P0.s.clone(); int used=1; double corr=Double.NaN;
    if(M==2){ Mic Q=mics[1-pi]; double sxy=0,sxx=0,syy=0; for(int g=0;g<n;g++){ sxy+=P0.s[g]*Q.s[g]; sxx+=P0.s[g]*P0.s[g]; syy+=Q.s[g]*Q.s[g]; } corr=sxy/Math.sqrt(sxx*syy+1e-30);
      if(P0.ok && Q.ok && Math.abs(corr)>=0.5){ double w0=1/(P0.sdRaw*P0.sdRaw), w1=1/(Q.sdRaw*Q.sdRaw), sg=Math.signum(corr); for(int g=0;g<n;g++) s[g]=(w0*P0.s[g]+w1*sg*Q.s[g])/(w0+w1); used=2; } }
    double sdRaw=robustSd(s); double gapS=0.6; if(RHYTHM_GAP && P0.rhythmStrong) gapS=Math.max(0.6,0.5*60.0/P0.rhythm); List<Integer> pks=peaks(s,fs,sdRaw,gapS);
    Result r=new Result(); double gDur=D*P/(double)SR; long g0=gEnd-n; r.fs=fs; r.runSec=frames*P/(double)SR; r.waveT0=(g0+0.5)*gDur; r.micsUsed=used; r.micCorr=corr; r.micInfo=micInfo;
    r.wave=new float[n]; double mx=0; for(int g=0;g<n;g++){ r.wave[g]=(float)s[g]; mx=Math.max(mx,Math.abs(s[g])); }
    r.breaths=new double[pks.size()]; for(int i=0;i<pks.size();i++) r.breaths[i]=(g0+pks.get(i)+0.5)*gDur;
    r.rateBreaths=b2bRate(pks,fs); r.rateRhythm=P0.rhythm; r.rangeCm=P0.rangeCm; r.breathDb=P0.breathDb; r.motionDb=P0.motionDb; r.profile=P0.profile; r.waveSd=sdRaw; r.spikeRatio=mx/sdRaw; r.hfRatio=hfRatio(P0.s1,fs);
    r.lastBreathAgo= pks.isEmpty()? n/fs : (gEnd*gDur)-r.breaths[r.breaths.length-1];
    boolean anyOk=false; for(Mic m:mics) anyOk|=m.ok; r.signalOk=anyOk;
    // state: 0 = no breathing signal, 1 = breathing (steady), 2 = moving / irregular (rate unreliable)
    if(!anyOk){ r.state=0; r.reason="no breathing movement detected"; }
    else { List<String> why=new ArrayList<String>();
      if(Double.isNaN(r.rateBreaths)) why.add("too few clear breaths");
      else if(!P0.rhythmStrong) why.add("no clear rhythm");
      else if(Math.abs(r.rateBreaths-r.rateRhythm)>AGREE_FRAC*r.rateBreaths) why.add("breath count and rhythm disagree");
      if(M==2 && score[0]==3 && score[1]==3 && Math.abs(mics[0].rhythm-mics[1].rhythm)>AGREE_FRAC*Math.max(mics[0].rhythm,mics[1].rhythm)) why.add("microphones disagree");
      r.state= why.isEmpty()?1:2; r.reason= why.isEmpty()?"steady breathing":String.join(", ",why); }
    r.rhythmStrong=P0.rhythmStrong; r.rhythmPeakiness=P0.rhythmPeakiness;
    if(!Double.isNaN(r.rateBreaths)){ r.rateLow=r.rateBreaths; r.rateHigh=r.rateBreaths; if(P0.rhythmStrong){ r.rateLow=Math.min(r.rateLow,r.rateRhythm); r.rateHigh=Math.max(r.rateHigh,r.rateRhythm); } }
    if(r.state==1 && r.breaths.length>0) lastValidBreathT=r.breaths[r.breaths.length-1];
    if(r.state==0){ r.breaths=new double[0]; r.rateBreaths=Double.NaN; r.rateRhythm=Double.NaN; r.rateLow=Double.NaN; r.rateHigh=Double.NaN; r.lastBreathAgo=Double.NaN; }
    r.sinceValidBreath = Double.isNaN(lastValidBreathT)? Double.NaN : gEnd*gDur-lastValidBreathT;
    return r;
  }
}
