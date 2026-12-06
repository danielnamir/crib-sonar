package dev.cribsonar;
import java.nio.*; import java.nio.file.*; import java.util.*;
public class Halving { public static void main(String[] a) throws Exception {
  byte[] b=Files.readAllBytes(Paths.get(a[0])); ShortBuffer sb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); int n=b.length/4,P=2048; int mic=Integer.parseInt(a[1]);
  SonarEngine e=new SonarEngine(null); short[] il=new short[2*P]; int next=30; double fs=48000.0/P/2;
  for(int off=0; off+P<=n; off+=P){ sb.position(2*off); sb.get(il); short[] c=new short[P]; for(int i=0;i<P;i++) c[i]=il[2*i+mic]; e.processFrame(new short[][]{c});
    double t=(off+P)/48000.0; if(t<next) continue; next+=20;
    int gEnd=(int)e.groups, nn=Math.min(e.G,gEnd); float[][] Re=new float[nn][], Im=new float[nn][]; for(int i=0;i<nn;i++){ int slot=(gEnd-nn+i)%e.G; Re[i]=e.rRe[0][slot].clone(); Im[i]=e.rIm[0][slot].clone(); }
    SonarEngine.Mic m=e.analyzeMic(Re,Im,nn,fs); if(!m.ok) continue;
    double oldGap=SonarEngine.b2bRate(SonarEngine.peaks(m.s,fs,m.sdRaw,0.6),fs), newGap=SonarEngine.b2bRate(SonarEngine.peaks(m.s,fs,m.sdRaw,Math.max(0.6,0.5*60/m.rhythm)),fs);
    double[] ps=Diag2.spec(m.s1,fs,10,90,0.5); int j1=(int)Math.round((m.rhythm-10)/0.5), j2=(int)Math.round((2*m.rhythm-10)/0.5); double p1=ps[Math.max(0,Math.min(ps.length-1,j1))], p2=j2<ps.length?ps[j2]:0;
    double tot=0; for(double x:ps) tot+=x;
    System.out.printf(Locale.US,"  t=%4.0fs rhythm %4.0f | peaks(no gap rule) %5.1f | peaks(0.6 gap rule) %5.1f | waveform energy at rhythm %4.1f%%, at 2x rhythm %4.1f%% | repeat %5.1f%n",t,m.rhythm,oldGap,newGap,100*p1/tot,100*p2/tot,Diag2.acorrRate(m.s,fs));
  } } }
