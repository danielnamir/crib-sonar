package dev.cribsonar;
import java.nio.*; import java.nio.file.*; import java.util.*;
public class SameSpot {
  static double corr(double[] a,double[] b){ double sxy=0,sxx=0,syy=0; for(int i=0;i<a.length;i++){ sxy+=a[i]*b[i]; sxx+=a[i]*a[i]; syy+=b[i]*b[i]; } return sxy/Math.sqrt(sxx*syy+1e-30); }
  public static void main(String[] a) throws Exception {
    byte[] b=Files.readAllBytes(Paths.get(a[0])); ShortBuffer sb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); int n=b.length/4, P=2048;
    SonarEngine e=new SonarEngine(null); e.setMics(2); short[] il=new short[2*P]; int next=30; double fs=48000.0/P/2;
    List<Double> cFree=new ArrayList<>(), cSame=new ArrayList<>(), cNear=new ArrayList<>(); int agreeFree=0, agreeNear=0, tot=0;
    for(int off=0; off+P<=n; off+=P){ sb.position(2*off); sb.get(il); short[] c0=new short[P], c1=new short[P]; for(int i=0;i<P;i++){ c0[i]=il[2*i]; c1[i]=il[2*i+1]; } e.processFrame(new short[][]{c0,c1});
      double t=(off+P)/48000.0; if(t<next) continue; next+=30;
      int gEnd=(int)e.groups, nn=Math.min(e.G,gEnd); float[][][] Re=new float[2][nn][], Im=new float[2][nn][];
      for(int m=0;m<2;m++) for(int i=0;i<nn;i++){ int slot=(gEnd-nn+i)%e.G; Re[m][i]=e.rRe[m][slot].clone(); Im[m][i]=e.rIm[m][slot].clone(); }
      SonarEngine.Mic m0=e.analyzeMic(Re[0],Im[0],nn,fs), m1=e.analyzeMic(Re[1],Im[1],nn,fs); if(!m0.ok) continue;
      double free=corr(m0.s,m1.s);
      SonarEngine.Mic same=e.analyzeMic(Re[1],Im[1],nn,fs,m0.bo); double cs=corr(m0.s,same.s);
      double bestC=0; SonarEngine.Mic bestM=same; for(int d=-45; d<=10; d++){ SonarEngine.Mic q=e.analyzeMic(Re[1],Im[1],nn,fs,m0.bo+d); double c=corr(m0.s,q.s); if(Math.abs(c)>Math.abs(bestC)){ bestC=c; bestM=q; } }
      double r0=SonarEngine.b2bRate(SonarEngine.peaks(m0.s,fs,m0.sdRaw),fs), rF=SonarEngine.b2bRate(SonarEngine.peaks(m1.s,fs,m1.sdRaw),fs), rN=SonarEngine.b2bRate(SonarEngine.peaks(bestM.s,fs,bestM.sdRaw),fs);
      tot++; if(Math.abs(m0.rhythm-m1.rhythm)<=0.25*m0.rhythm) agreeFree++; if(Math.abs(m0.rhythm-bestM.rhythm)<=0.25*m0.rhythm) agreeNear++;
      cFree.add(Math.abs(free)); cSame.add(Math.abs(cs)); cNear.add(Math.abs(bestC));
      System.out.printf(Locale.US,"  t=%4.0fs  dist mic0 %3.0f / mic1-own %3.0f cm | corr own-spot %+.2f  same-spot %+.2f  best within ±3cm %+.2f | rhythm mic0 %2.0f mic1-own %2.0f mic1-near %2.0f%n",t,(m0.bo-20)/2.8,(m1.bo-20)/2.8,free,cs,bestC,m0.rhythm,m1.rhythm,bestM.rhythm);
    }
    Collections.sort(cFree); Collections.sort(cSame); Collections.sort(cNear); int k=cFree.size();
    System.out.printf(Locale.US,"  median |corr|: own-spot %.2f, same-spot %.2f, best within ±3cm %.2f  | windows with |corr|>=0.5: %d / %d / %d of %d | rhythm agrees: own-spot %d, near-spot %d of %d%n",
      cFree.get(k/2),cSame.get(k/2),cNear.get(k/2),count(cFree),count(cSame),count(cNear),k,agreeFree,agreeNear,tot);
  }
  static int count(List<Double> l){ int c=0; for(double x:l) if(x>=0.5) c++; return c; }
}
