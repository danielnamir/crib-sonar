import java.io.*; import java.nio.*; import java.nio.file.*;
public class Analyze {
  public static void main(String[] a) throws Exception {
    byte[] b=Files.readAllBytes(Paths.get(a[0])); int n=b.length/2; short[] x=new short[n];
    ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(x);
    if(a.length>=4){int s0=(int)(Double.parseDouble(a[2])*48000)/480*480, s1=Math.min(n,(int)(Double.parseDouble(a[3])*48000)); x=java.util.Arrays.copyOfRange(x,s0,s1); n=x.length; System.out.println("segment "+a[2]+"-"+a[3]+" s");}
    int SR=48000,P=480; double f0=18000,f1=21000,T=P/(double)SR;
    // template
    double[] c=new double[P]; for(int i=0;i<P;i++){double t=i/(double)SR; double w=1;int e=24; if(i<e)w=0.5-0.5*Math.cos(Math.PI*i/e); else if(i>P-1-e)w=0.5-0.5*Math.cos(Math.PI*(P-1-i)/e); c[i]=w*Math.sin(2*Math.PI*(f0*t+(f1-f0)/(2*T)*t*t));}
    int k0=180,k1=210, K=k1-k0+1; // bins 100Hz each
    double[][] cr=new double[K][2]; for(int k=0;k<K;k++){double re=0,im=0;for(int i=0;i<P;i++){double ph=-2*Math.PI*(k0+k)*i/P;re+=c[i]*Math.cos(ph);im+=c[i]*Math.sin(ph);} cr[k][0]=re;cr[k][1]=im;}
    // per-frame spectrum in band + out-of-band check
    int F=n/P; double[][][] H=new double[F][K][2]; double inb=0,outb=0;
    double[] cs=new double[P],sn=new double[P];
    for(int fr=0;fr<F;fr++){ for(int k=0;k<K;k++){double re=0,im=0;int bin=k0+k; for(int i=0;i<P;i++){int m=(bin*i)%P; double ph=-2*Math.PI*m/P; double v=x[fr*P+i]; re+=v*Math.cos(ph); im+=v*Math.sin(ph);}
        // H = RX * conj(C) / |C|^2
        double cr0=cr[k][0],ci0=cr[k][1],m2=cr0*cr0+ci0*ci0; H[fr][k][0]=(re*cr0+im*ci0)/m2; H[fr][k][1]=(im*cr0-re*ci0)/m2; inb+=re*re+im*im; }
      if(fr%50==0){ for(int bin:new int[]{120,150,230}){double re=0,im=0;for(int i=0;i<P;i++){int m=(bin*i)%P;double ph=-2*Math.PI*m/P;double v=x[fr*P+i];re+=v*Math.cos(ph);im+=v*Math.sin(ph);} outb+=(re*re+im*im)*50*K/3.0;} } }
    System.out.printf("frames=%d  in-band(18-21k) vs out-of-band power ratio: %.1f dB%n",F,10*Math.log10(inb/outb));
    // CIR via inverse DFT over band: h[tau] = sum_k H_k e^{+j2pi (k0+k) tau / P}
    int D=5, G=F/D; double fs=SR/(double)P/D; // 20 Hz
    double[][][] h=new double[G][P][2];
    for(int g=0;g<G;g++){ double[][] Hs=new double[K][2]; for(int d=0;d<D;d++)for(int k=0;k<K;k++){Hs[k][0]+=H[g*D+d][k][0];Hs[k][1]+=H[g*D+d][k][1];}
      for(int tau=0;tau<P;tau++){double re=0,im=0; for(int k=0;k<K;k++){double ph=2*Math.PI*(((k0+k)*tau)%P)/P; re+=Hs[k][0]*Math.cos(ph)-Hs[k][1]*Math.sin(ph); im+=Hs[k][0]*Math.sin(ph)+Hs[k][1]*Math.cos(ph);} h[g][tau][0]=re/D; h[g][tau][1]=im/D;} }
    // static profile -> direct path
    double[] mag=new double[P]; for(int tau=0;tau<P;tau++){double re=0,im=0;for(int g=0;g<G;g++){re+=h[g][tau][0];im+=h[g][tau][1];} mag[tau]=Math.hypot(re,im)/G;}
    int dp=0; for(int t=0;t<P;t++) if(mag[t]>mag[dp]) dp=t;
    if(a.length>=5){ // motion timeline: per 1 s, variance within the second, offsets 0..200 incl. direct path region
      int per=(int)Math.round(fs); StringBuilder tl=new StringBuilder("motion per second (within-second variance, dB rel. median):\n"); double[] e=new double[G/per];
      for(int sI=0;sI<e.length;sI++){ double v=0; for(int off=0;off<=200;off++){int tau=(dp+off)%P; double mr=0,mi=0; for(int g=sI*per;g<(sI+1)*per;g++){mr+=h[g][tau][0];mi+=h[g][tau][1];} mr/=per; mi/=per; for(int g=sI*per;g<(sI+1)*per;g++){double dr=h[g][tau][0]-mr, di=h[g][tau][1]-mi; v+=dr*dr+di*di;}} e[sI]=v; }
      double[] cp=e.clone(); java.util.Arrays.sort(cp); double md=cp[cp.length/2];
      for(int sI=0;sI<e.length;sI++){ double d=10*Math.log10(e[sI]/md); tl.append(String.format("  t=%2ds %6.1f dB ",sI,d)); for(int k=0;k<Math.max(0,Math.min(60,(int)Math.round(d+5)));k++) tl.append('#'); tl.append('\n'); }
      System.out.print(tl); }
    System.out.printf("direct path at tau=%d, mag %.3g%n",dp,mag[dp]);
    if(a.length>=6){ System.out.println("direct-path tracking (every 5 s): peak tau, |h|, phase(rad)");
      for(int g=0;g<G;g+=(int)(5*fs)){ int bt=0; double bm=0; for(int t=0;t<P;t++){double m=Math.hypot(h[g][t][0],h[g][t][1]); if(m>bm){bm=m;bt=t;}}
        System.out.printf("  t=%4.1fs tau=%d |h|=%.3g phase=%.2f%n", g/fs, bt, bm, Math.atan2(h[g][dp][1],h[g][dp][0])); } }
    // per-tau breathing analysis
    int bestT=-1; double bestScore=0, bestBpm=0; double[] bestSig=null; StringBuilder prof=new StringBuilder();
    double[] score=new double[P]; double[] bpmAt=new double[P]; double[] agg=new double[71];
    for(int off=4; off<P/2; off++){ int tau=(dp+off)%P;
      double mr=0,mi=0; for(int g=0;g<G;g++){mr+=h[g][tau][0];mi+=h[g][tau][1];} mr/=G; mi/=G;
      // PCA projection of dynamic part
      double sxx=0,syy=0,sxy=0; for(int g=0;g<G;g++){double u=h[g][tau][0]-mr,v=h[g][tau][1]-mi;sxx+=u*u;syy+=v*v;sxy+=u*v;}
      double th=0.5*Math.atan2(2*sxy,sxx-syy); double[] s=new double[G];
      for(int g=0;g<G;g++) s[g]=(h[g][tau][0]-mr)*Math.cos(th)+(h[g][tau][1]-mi)*Math.sin(th);
      // detrend linear
      double sm=0,st=0,stt=0,sts=0; for(int g=0;g<G;g++){sm+=s[g];st+=g;stt+=g*(double)g;sts+=g*s[g];} double sl=(G*sts-st*sm)/(G*stt-st*st), ic=(sm-sl*st)/G; for(int g=0;g<G;g++) s[g]-=ic+sl*g;
      // spectrum 0.05..5 Hz step 0.01
      double pk=0,pf=0; java.util.ArrayList<Double> noise=new java.util.ArrayList<>();
      for(double f=0.05; f<=5.0; f+=0.01){ double re=0,im=0; for(int g=0;g<G;g++){double ph=2*Math.PI*f*g/fs; double w=0.5-0.5*Math.cos(2*Math.PI*g/(G-1)); re+=w*s[g]*Math.cos(ph); im+=w*s[g]*Math.sin(ph);} double p=re*re+im*im;
        int fi=(int)Math.round((f-0.05)/0.01); if(fi<71 && off>=15 && off<=300){ double tot=0; agg[fi]+=p; }
        if(f>=0.1&&f<=0.75){ if(p>pk){pk=p;pf=f;} } else if(f>=1.5) noise.add(p); }
      java.util.Collections.sort(noise); double nm=noise.get(noise.size()/2);
      score[tau]=10*Math.log10(pk/nm); bpmAt[tau]=pf*60;
      if(off<=200 && score[tau]>bestScore){bestScore=score[tau];bestT=off;bestBpm=pf*60;bestSig=s;}
    }
    if(agg!=null){ System.out.println("aggregate spectrum peaks (5-107 cm):"); Integer[] idx=new Integer[agg.length]; for(int i=0;i<idx.length;i++)idx[i]=i; final double[] A2=agg; java.util.Arrays.sort(idx,(p1,p2)->Double.compare(A2[p2],A2[p1])); double med; double[] cp=agg.clone(); java.util.Arrays.sort(cp); med=cp[cp.length/2]; for(int i=0;i<6;i++) System.out.printf("  %.1f bpm  %.1f dB over median%n", (0.05+idx[i]*0.01)*60, 10*Math.log10(agg[idx[i]]/med)); }
    System.out.println("range-offset(cm) : breathing-band peak / noise (dB), est bpm");
    for(int off=8; off<=200; off+=8){ int tau=(dp+off)%P; System.out.printf("  %5.1f cm : %5.1f dB  %4.1f bpm%n", off/2.8, score[tau], bpmAt[tau]); }
    System.out.printf("BEST: offset %d samples (~%.0f cm beyond direct path), SNR %.1f dB, rate %.1f breaths/min%n",bestT,bestT/2.8,bestScore,bestBpm);
    // breathing waveform ascii (2 Hz resample, smoothed)
    PrintWriter pw=new PrintWriter(a[1]); for(int g=0;g<G;g++) pw.printf("%.3f,%.6g%n", g/fs, bestSig[g]); pw.close();
    double mx=0; int step=(int)(fs/2); double[] sm2=new double[G/step]; for(int i=0;i<sm2.length;i++){double v=0;for(int j=0;j<step;j++)v+=bestSig[i*step+j];sm2[i]=v/step;mx=Math.max(mx,Math.abs(sm2[i]));}
    String lv=" .:-=+*#%@"; StringBuilder sb=new StringBuilder(); for(double v:sm2) sb.append(lv.charAt((int)Math.min(9,Math.round((v/mx+1)/2*9)))); System.out.println("waveform (0.5 s/char):\n"+sb);
  }
}
