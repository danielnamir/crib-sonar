import java.nio.*; import java.nio.file.*; import java.io.*;
public class Breath {
  public static void main(String[] a) throws Exception {
    byte[] b=Files.readAllBytes(Paths.get(a[0])); int n=b.length/2; short[] x=new short[n];
    ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(x);
    double t0=Double.parseDouble(a[1]), t1=Double.parseDouble(a[2]);
    int P=480,k0=180,K=31,D=10; double fs=100.0/D; // 10 Hz
    int f0=(int)(t0*100), f1=(int)(t1*100); int G=(f1-f0)/D;
    double[][] re=new double[G][K], im=new double[G][K];
    for(int fr=f0;fr<f0+G*D;fr++){int g=(fr-f0)/D; for(int k=0;k<K;k++){int bin=k0+k;double r=0,q=0;for(int i=0;i<P;i++){double ph=-2*Math.PI*((bin*i)%P)/P;double v=x[fr*P+i];r+=v*Math.cos(ph);q+=v*Math.sin(ph);} re[g][k]+=r/D; im[g][k]+=q/D;}}
    if(a.length>=6){ // mask cue windows: cues every a[4] s starting at a[5] s, blank [-0.1,+0.6] s, interpolate
      double cp=Double.parseDouble(a[4]), cs=Double.parseDouble(a[5]); boolean[] bad=new boolean[G];
      for(double c=cs;c<t1+1;c+=cp){ for(int g=0;g<G;g++){double t=t0+g/fs; if(t>=c-0.1&&t<=c+0.6) bad[g]=true;} }
      int nb=0; for(boolean z:bad) if(z) nb++;
      for(int k=0;k<K;k++){ for(int g=0;g<G;g++) if(bad[g]){ int l=g-1; while(l>=0&&bad[l])l--; int r=g+1; while(r<G&&bad[r])r++;
        if(l<0){re[g][k]=re[r][k];im[g][k]=im[r][k];} else if(r>=G){re[g][k]=re[l][k];im[g][k]=im[l][k];} else {double w=(g-l)/(double)(r-l); re[g][k]=re[l][k]*(1-w)+re[r][k]*w; im[g][k]=im[l][k]*(1-w)+im[r][k]*w;} } }
      // note: interpolation reads already-filled neighbours only via l/r which are good samples
      System.out.printf("masked %d of %d samples (cue windows)%n",nb,G); }
    // remove mean (static), build real 2K-dim vectors, first principal component by power iteration
    int M=2*K; double[][] y=new double[G][M]; double[] mu=new double[M];
    for(int g=0;g<G;g++)for(int k=0;k<K;k++){y[g][k]=re[g][k];y[g][K+k]=im[g][k];}
    for(int g=0;g<G;g++)for(int m=0;m<M;m++)mu[m]+=y[g][m]/G; for(int g=0;g<G;g++)for(int m=0;m<M;m++)y[g][m]-=mu[m];
    double[] v=new double[M]; java.util.Arrays.fill(v,1);
    for(int it=0;it<200;it++){double[] w=new double[M]; for(int g=0;g<G;g++){double p=0;for(int m=0;m<M;m++)p+=y[g][m]*v[m]; for(int m=0;m<M;m++)w[m]+=p*y[g][m];} double nn=0;for(double z:w)nn+=z*z; nn=Math.sqrt(nn); for(int m=0;m<M;m++)v[m]=w[m]/nn;}
    double[] s=new double[G]; for(int g=0;g<G;g++){double p=0;for(int m=0;m<M;m++)p+=y[g][m]*v[m]; s[g]=p;}
    // detrend + light smoothing (0.5 s moving avg)
    double sm=0,st=0,stt=0,sts=0; for(int g=0;g<G;g++){sm+=s[g];st+=g;stt+=(double)g*g;sts+=g*s[g];} double sl=(G*sts-st*sm)/(G*stt-st*st),ic=(sm-sl*st)/G; for(int g=0;g<G;g++)s[g]-=ic+sl*g;
    double[] hp=new double[G]; for(int g=0;g<G;g++){double acc=0;int c=0;for(int j=-40;j<=40;j++){int q=g+j;if(q>=0&&q<G){acc+=s[q];c++;}} hp[g]=s[g]-acc/c;} // remove <~0.12 Hz drift (8 s window)
    double[] ss=new double[G]; for(int g=0;g<G;g++){double acc=0;int c=0;for(int j=-2;j<=2;j++){int q=g+j;if(q>=0&&q<G){acc+=hp[q];c++;}} ss[g]=acc/c;}
    // spectrum 4-40 bpm
    double best=0,bf=0; java.util.ArrayList<Double> nl=new java.util.ArrayList<>(); StringBuilder top=new StringBuilder();
    for(double f=4/60.0; f<=1.5; f+=0.005){double r=0,q=0;for(int g=0;g<G;g++){double w=0.5-0.5*Math.cos(2*Math.PI*g/(G-1));double ph=2*Math.PI*f*g/fs;r+=w*ss[g]*Math.cos(ph);q+=w*ss[g]*Math.sin(ph);} double p=r*r+q*q; if(f<=40/60.0){if(p>best){best=p;bf=f;}} else nl.add(p);}
    java.util.Collections.sort(nl); double nm=nl.get(nl.size()/2);
    System.out.printf("segment %.0f-%.0f s: dominant rate %.1f breaths/min, %.1f dB above 40-90 bpm median%n",t0,t1,bf*60,10*Math.log10(best/nm));
    // peak count (zero crossings upward of smoothed signal with hysteresis)
    double mx=0; for(double z:ss)mx=Math.max(mx,Math.abs(z)); int cross=0; boolean up=false; for(double z:ss){ if(!up&&z>0.25*mx){up=true;cross++;} else if(up&&z<-0.25*mx) up=false; }
    System.out.printf("  upward swings counted: %d in %.0f s -> %.1f per min%n",cross,t1-t0,cross*60.0/(t1-t0));
    String lv=" .:-=+*#%@"; StringBuilder sb=new StringBuilder(); for(int g=0;g<G;g+=5){double z=ss[g]; sb.append(lv.charAt((int)Math.min(9,Math.max(0,Math.round((z/mx+1)/2*9)))));} System.out.println("  waveform (0.5 s/char): "+sb);
    PrintWriter pw=new PrintWriter(a[3]); for(int g=0;g<G;g++) pw.printf("%.2f,%.6g%n", t0+g/fs, ss[g]); pw.close();
  }
}
