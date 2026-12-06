package dev.cribsonar;
import java.nio.*; import java.nio.file.*; import java.util.*;
public class Diag2 {
  static double[] spec(double[] s,double fs,double lo,double hi,double step){ int n=s.length; int nf=(int)Math.round((hi-lo)/step)+1; double[] p=new double[nf];
    for(int j=0;j<nf;j++){ double f=(lo+j*step)/60; double r=0,q=0; for(int g=0;g<n;g++){ double w=0.5-0.5*Math.cos(2*Math.PI*g/(n-1)); r+=w*s[g]*Math.cos(2*Math.PI*f*g/fs); q+=w*s[g]*Math.sin(2*Math.PI*f*g/fs);} p[j]=r*r+q*q; } return p; }
  static double argmaxRate(double[] p,double lo,double step){ int b=0; for(int j=1;j<p.length;j++) if(p[j]>p[b]) b=j; return lo+b*step; }
  static double acorrRate(double[] s,double fs){ int n=s.length; double m=0; for(double x:s) m+=x; m/=n; double[] x=new double[n]; for(int i=0;i<n;i++) x[i]=s[i]-m; double r0=0; for(double v:x) r0+=v*v;
    int lo=(int)(fs*60/90), hi=(int)(fs*60/10); double best=-1; int bl=lo; double[] r=new double[hi+2];
    for(int L=lo; L<=hi && L<n/2; L++){ double a=0; for(int i=0;i+L<n;i++) a+=x[i]*x[i+L]; r[L]=a/r0; }
    for(int L=lo+1; L<hi && L<n/2-1; L++) if(r[L]>r[L-1]&&r[L]>=r[L+1]&&r[L]>best){ best=r[L]; bl=L; }
    return 60*fs/bl; }
  static double zcRate(double[] s,double fs){ double m=0; for(double x:s) m+=x; m/=s.length; double sd=SonarEngine.robustSd(s); int c=0; boolean up=false; for(double x:s){ if(!up&&x-m>0.3*sd){ up=true; c++; } else if(up&&x-m<-0.3*sd) up=false; } return c*60.0/(s.length/fs); }
  public static void main(String[] a) throws Exception {
    byte[] b=Files.readAllBytes(Paths.get(a[0])); ShortBuffer sb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); boolean stereo=a[1].equals("stereo"); int mic=Integer.parseInt(a[2]);
    int C=stereo?2:1; int n=b.length/(2*C); int P=2048; SonarEngine e=new SonarEngine(null); short[] il=new short[C*P];
    int next=30; List<double[]> rows=new ArrayList<>();
    for(int off=0; off+P<=n; off+=P){ sb.position(C*off); sb.get(il); short[] c=new short[P]; for(int i=0;i<P;i++) c[i]=il[i*C+mic]; e.processFrame(new short[][]{c}); e.frames=e.frames; 
      double t=(off+P)/48000.0; if(t>=next){ next+=30; int gEnd=(int)e.groups, nn=Math.min(e.G,gEnd); float[][] Re=new float[nn][], Im=new float[nn][]; for(int i=0;i<nn;i++){ int slot=(gEnd-nn+i)%e.G; Re[i]=e.rRe[0][slot].clone(); Im[i]=e.rIm[0][slot].clone(); }
        double fs=48000.0/P/2; SonarEngine.Mic m=e.analyzeMic(Re,Im,nn,fs); if(!m.ok) continue;
        double pk=SonarEngine.b2bRate(SonarEngine.peaks(m.s,fs,m.sdRaw),fs);
        double[] ps=spec(m.s1,fs,10,90,0.5); double sr=argmaxRate(ps,10,0.5);
        double ac=acorrRate(m.s,fs), zc=zcRate(m.s,fs);
        // strength at the rhythm rate vs at 2x rhythm in the displacement spectrum
        int j1=(int)Math.round((m.rhythm-10)/0.5), j2=(int)Math.round((2*m.rhythm-10)/0.5); double p1=j1>=0&&j1<ps.length?ps[j1]:0, p2=j2>=0&&j2<ps.length?ps[j2]:0;
        rows.add(new double[]{t,pk,m.rhythm,sr,ac,zc,10*Math.log10((p2+1e-30)/(p1+1e-30))});
        System.out.printf(Locale.US,"  t=%4.0fs  peaks %5.1f | rhythm %4.0f | wave-spectrum %5.1f | repeat %5.1f | crossings %5.1f | 2x-vs-1x %+5.1f dB%n",t,pk,m.rhythm,sr,ac,zc,10*Math.log10((p2+1e-30)/(p1+1e-30)));
      } }
    int closeP=0, closeR=0, tot=0; for(double[] r:rows){ for(int k=3;k<=5;k++){ tot++; if(Math.abs(r[k]-r[1])<0.2*r[1]) closeP++; else if(Math.abs(r[k]-r[2])<0.2*r[2]) closeR++; } }
    System.out.printf("  independent estimates closer to PEAKS: %d, closer to RHYTHM: %d, neither: %d (of %d)%n",closeP,closeR,tot-closeP-closeR,tot);
  }
}
