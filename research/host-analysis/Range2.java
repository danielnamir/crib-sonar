import java.nio.*; import java.nio.file.*;
public class Range2 {
  // args: file P t0 t1 [maxcm]
  public static void main(String[] a) throws Exception {
    byte[] b=Files.readAllBytes(Paths.get(a[0])); int n=b.length/2; short[] x=new short[n]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(x);
    int SR=48000, P=Integer.parseInt(a[1]); double t0=Double.parseDouble(a[2]), t1=Double.parseDouble(a[3]); int maxcm=a.length>4?Integer.parseInt(a[4]):400; double bmin=Double.parseDouble(System.getProperty("bmin","4")), bmax=Double.parseDouble(System.getProperty("bmax","40")); int mincm=Integer.parseInt(System.getProperty("mincm","0"));
    double bw=SR/(double)P; int k0=(int)Math.ceil(18000/bw), k1=(int)Math.floor(21000/bw), K=k1-k0+1;
    double fr=SR/(double)P; int D=4; double fs=fr/D;
    int F0=(int)(t0*fr), F1=Math.min(n/P,(int)(t1*fr)); int G=(F1-F0)/D;
    double[] cs=new double[P], sn=new double[P]; for(int i=0;i<P;i++){cs[i]=Math.cos(2*Math.PI*i/P); sn[i]=-Math.sin(2*Math.PI*i/P);}
    // template spectrum
    double T=P/(double)SR; int e=P/20; double[] c=new double[P];
    for(int i=0;i<P;i++){double t=i/(double)SR; double w=1; if(i<e)w=0.5-0.5*Math.cos(Math.PI*i/e); else if(i>P-1-e)w=0.5-0.5*Math.cos(Math.PI*(P-1-i)/e); c[i]=w*Math.sin(2*Math.PI*(18000*t+3000/(2*T)*t*t));}
    double[][] C=new double[K][2]; for(int k=0;k<K;k++){double r=0,q=0;int bin=k0+k;for(int i=0;i<P;i++){int m=(int)(((long)bin*i)%P); r+=c[i]*cs[m]; q+=c[i]*sn[m];} C[k][0]=r;C[k][1]=q;}
    double[][][] H=new double[G][K][2];
    for(int f=F0;f<F0+G*D;f++){int g=(f-F0)/D; for(int k=0;k<K;k++){int bin=k0+k; double r=0,q=0; for(int i=0;i<P;i++){int m=(int)(((long)bin*i)%P); double v=x[f*P+i]; r+=v*cs[m]; q+=v*sn[m];}
      double m2=C[k][0]*C[k][0]+C[k][1]*C[k][1]; H[g][k][0]+=(r*C[k][0]+q*C[k][1])/m2/D; H[g][k][1]+=(q*C[k][0]-r*C[k][1])/m2/D; }}
    // CIR (Hann across band), only taus needed
    int maxTau=(int)(maxcm*2.8)+40;
    double[] wk=new double[K]; for(int k=0;k<K;k++) wk[k]=0.5-0.5*Math.cos(2*Math.PI*(k+0.5)/K);
    // find direct path from mean CIR over full range
    double[][] Hm=new double[K][2]; for(int g=0;g<G;g++)for(int k=0;k<K;k++){Hm[k][0]+=H[g][k][0]/G;Hm[k][1]+=H[g][k][1]/G;}
    int dp=0; double best=0; for(int t=0;t<P;t++){double r=0,q=0; for(int k=0;k<K;k++){int m=(int)(((long)(k0+k)*t)%P); double co=cs[m], si=-sn[m]; r+=wk[k]*(Hm[k][0]*co-Hm[k][1]*si); q+=wk[k]*(Hm[k][0]*si+Hm[k][1]*co);} double mm=r*r+q*q; if(mm>best){best=mm;dp=t;}}
    System.out.printf("%s  P=%d (range limit %.0f cm)  %d bins %.0f-%.0f Hz  %.0f-%.0f s  fs=%.2f Hz  direct path tau=%d%n",a[0],P,P/2.8,K,k0*bw,k1*bw,t0,t1,fs,dp);
    int nT=maxTau; double[][][] h=new double[G][nT][2];
    for(int g=0;g<G;g++) for(int o=0;o<nT;o++){int t=(dp-20+o+P)%P; double r=0,q=0; for(int k=0;k<K;k++){int m=(int)(((long)(k0+k)*t)%P); double co=cs[m], si=-sn[m]; r+=wk[k]*(H[g][k][0]*co-H[g][k][1]*si); q+=wk[k]*(H[g][k][0]*si+H[g][k][1]*co);} h[g][o][0]=r;h[g][o][1]=q;}
    double ref=best;
    // per tau: complex spectrum of dynamic part; breathing band 4-40 bpm, total 4-300 bpm
    double[] brP=new double[nT], dyn=new double[nT], bpm=new double[nT];
    for(int o=0;o<nT;o++){ double mr=0,mi=0; for(int g=0;g<G;g++){mr+=h[g][o][0];mi+=h[g][o][1];} mr/=G;mi/=G;
      double[] u=new double[G], v=new double[G]; for(int g=0;g<G;g++){u[g]=h[g][o][0]-mr; v[g]=h[g][o][1]-mi; dyn[o]+=u[g]*u[g]+v[g]*v[g];} dyn[o]/=G;
      double pk=0,pf=0,sum=0; int cnt=0;
      for(double f=bmin/60.0; f<=bmax/60.0; f+=0.005){ double p=0; for(int sg=-1;sg<=1;sg+=2){double r=0,q=0; for(int g=0;g<G;g++){double w=0.5-0.5*Math.cos(2*Math.PI*g/(G-1)); double ph=sg*2*Math.PI*f*g/fs; r+=w*(u[g]*Math.cos(ph)+v[g]*Math.sin(ph)); q+=w*(v[g]*Math.cos(ph)-u[g]*Math.sin(ph));} p+=r*r+q*q;}
        sum+=p; cnt++; if(p>pk){pk=p;pf=f;} }
      brP[o]=pk/(G*G); bpm[o]=pf*60; }
    System.out.println("   range       motion(dB rel direct)   breathing-band peak(dB rel direct)  rate");
    for(int cm=0; cm<maxcm; cm+=10){ int a0=20+(int)(cm*2.8), a1=Math.min(nT,20+(int)((cm+10)*2.8)); int bo=a0; for(int o=a0;o<a1;o++) if(brP[o]>brP[bo]) bo=o; double md=0; for(int o=a0;o<a1;o++) md=Math.max(md,dyn[o]);
      double db=10*Math.log10(brP[bo]/ref); StringBuilder bar=new StringBuilder(); for(int i=0;i<Math.max(0,(int)Math.round(db+90));i++) bar.append('#');
      System.out.printf("  %3d-%3d cm   %6.1f            %6.1f  %5.1f bpm  %s%n",cm,cm+10,10*Math.log10(md/ref),db,bpm[bo],bar); }
    { int bb=-1; double bv=0; for(int cm=mincm; cm<maxcm; cm+=10){ int a0=20+(int)(cm*2.8), a1=Math.min(nT,20+(int)((cm+10)*2.8)); for(int o=a0;o<a1;o++) if(brP[o]>bv){bv=brP[o];bb=o;} }
      if(bb>=0){ double md=0; for(int o=Math.max(0,bb-14);o<Math.min(nT,bb+14);o++) md=Math.max(md,dyn[o]); System.out.printf("SUMMARY best_range_cm=%.0f motion_db=%.1f breath_db=%.1f rate_bpm=%.1f%n",(bb-20)/2.8,10*Math.log10(md/ref),10*Math.log10(bv/ref),bpm[bb]); } }
    if(a.length>5){ int cmT=Integer.parseInt(a[5]); int a0=20+(int)((cmT-10)*2.8), a1=20+(int)((cmT+10)*2.8); int bo=a0; for(int o=a0;o<a1;o++) if(brP[o]>brP[bo]) bo=o;
      System.out.printf("%nfocus tau offset %d (~%.0f cm): unwrapped phase -> displacement%n",bo,(bo-20)/2.8);
      double lam=34300.0/19500; double[] ph=new double[G]; double prev=0, acc=0;
      for(int g=0;g<G;g++){ double p0=Math.atan2(h[g][bo][1],h[g][bo][0]); if(g>0){double d=p0-prev; while(d>Math.PI)d-=2*Math.PI; while(d<-Math.PI)d+=2*Math.PI; acc+=d;} prev=p0; ph[g]=acc; }
      // displacement mm (round trip -> lambda/4pi per rad); remove 20 s moving average drift
      double[] dsp=new double[G]; for(int g=0;g<G;g++){double m=0;int cc=0; for(int j=-58;j<=58;j++){int q=g+j; if(q>=0&&q<G){m+=ph[q];cc++;}} dsp[g]=(ph[g]-m/cc)*lam/(4*Math.PI)*10; }
      double mx=0; for(double z:dsp) mx=Math.max(mx,Math.abs(z));
      // spectrum of displacement
      double pk=0,pf=0; java.util.TreeMap<Double,Double> top=new java.util.TreeMap<>();
      for(double f=bmin/60.0; f<=bmax/60.0; f+=0.0025){double r=0,q=0; for(int g=0;g<G;g++){double w=0.5-0.5*Math.cos(2*Math.PI*g/(G-1)); r+=w*dsp[g]*Math.cos(2*Math.PI*f*g/fs); q+=w*dsp[g]*Math.sin(2*Math.PI*f*g/fs);} double p=r*r+q*q; top.put(-p,f*60);}
      int i=0; System.out.print("  displacement spectrum top peaks (bpm): "); double lastb=-99; for(java.util.Map.Entry<Double,Double> en:top.entrySet()){ if(Math.abs(en.getValue()-lastb)<0.8) continue; System.out.printf("%.1f ",en.getValue()); lastb=en.getValue(); if(++i>=6)break;} System.out.println();
      // count breaths: upward crossings with hysteresis on 1-s smoothed signal
      double[] sm=new double[G]; for(int g=0;g<G;g++){double m=0;int cc=0;for(int j=-3;j<=3;j++){int q=g+j;if(q>=0&&q<G){m+=dsp[q];cc++;}} sm[g]=m/cc;}
      double sx=0; for(double z:sm) sx=Math.max(sx,Math.abs(z)); int cr=0; boolean up=false; java.util.ArrayList<Double> tc=new java.util.ArrayList<>();
      for(int g=0;g<G;g++){ if(!up&&sm[g]>0.2*sx){up=true;cr++;tc.add(t0+g/fs);} else if(up&&sm[g]<-0.2*sx) up=false; }
      System.out.printf("  peak-to-peak displacement ~%.1f mm; breaths counted %d in %.0f s -> %.1f/min%n", 2*sx, cr, t1-t0, cr*60/(t1-t0));
      StringBuilder tsb=new StringBuilder("  breath start times (s):"); for(double t:tc) tsb.append(String.format(" %.1f",t)); System.out.println(tsb);
      String lv=" .:-=+*#%@"; StringBuilder sb=new StringBuilder("  waveform (1 s/char): "); for(int g=0;g<G;g+=(int)Math.round(fs)){double z=sm[g]; sb.append(lv.charAt((int)Math.min(9,Math.max(0,Math.round((z/sx+1)/2*9)))));} System.out.println(sb); }
  }
}