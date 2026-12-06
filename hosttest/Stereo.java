import dev.cribsonar.*; import java.nio.*; import java.nio.file.*; import java.util.*;
public class Stereo { public static void main(String[] a) throws Exception {
  byte[] b=Files.readAllBytes(Paths.get(a[0])); ShortBuffer sb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); int n=b.length/4; String mode=a[1]; // both | m0 | m1
  SonarEngine e=new SonarEngine(null); if(mode.equals("both")) e.setMics(2);
  java.lang.reflect.Method pf=SonarEngine.class.getDeclaredMethod("processFrame",short[][].class); pf.setAccessible(true);
  java.lang.reflect.Method an=SonarEngine.class.getDeclaredMethod("analyze"); an.setAccessible(true);
  int P=2048; short[] il=new short[2*P]; int next=30; int[] cnt=new int[3]; List<Double> ratio=new ArrayList<>(), iv=new ArrayList<>(); double lastB=-1; List<Double> rB=new ArrayList<>(), rS=new ArrayList<>();
  for(int off=0; off+P<=n; off+=P){ sb.position(2*off); sb.get(il); short[] c0=new short[P], c1=new short[P]; for(int i=0;i<P;i++){ c0[i]=il[2*i]; c1[i]=il[2*i+1]; }
    short[][] fr= mode.equals("both")? new short[][]{c0,c1} : mode.equals("m0")? new short[][]{c0} : new short[][]{c1}; pf.invoke(e,(Object)fr);
    double t=(off+P)/48000.0; if(t>=next){ next+=10; Result r=(Result)an.invoke(e); if(r==null) continue; cnt[r.state]++;
      if(r.state>0 && !Double.isNaN(r.rateBreaths)){ ratio.add(r.rateBreaths/r.rateRhythm); rB.add(r.rateBreaths); rS.add(r.rateRhythm); }
      if(a.length>2) System.out.printf(Locale.US,"  t=%4.0f state=%d b2b=%5.1f rhythm=%5.1f dist=%3.0f sd=%.3f mics=%d corr=%.2f %s%n",t,r.state,r.rateBreaths,r.rateRhythm,r.rangeCm,r.waveSd,r.micsUsed,r.micCorr,r.reason);
      for(double bt:r.breaths){ if(bt>lastB+1e-6){ if(lastB>0 && bt-lastB<5) iv.add(bt-lastB); lastB=bt; } } } }
  Collections.sort(ratio); Collections.sort(rB); Collections.sort(rS); int m=ratio.size();
  System.out.printf(Locale.US,"%-5s windows=%d steady=%d irregular=%d none=%d | b2b median %.0f, rhythm median %.0f, ratio b2b/rhythm p25/p50/p75 = %.2f/%.2f/%.2f%n",mode,cnt[0]+cnt[1]+cnt[2],cnt[1],cnt[2],cnt[0],rB.get(m/2),rS.get(m/2),ratio.get(m/4),ratio.get(m/2),ratio.get(3*m/4));
  int[] hist=new int[10]; for(double x:iv){ int k=(int)Math.min(9,x/0.25); hist[k]++; } StringBuilder sbh=new StringBuilder("      gaps between detected breaths (s): "); for(int k=0;k<10;k++) sbh.append(String.format(Locale.US,"%.2f-%.2f:%d  ",k*0.25,(k+1)*0.25,hist[k])); System.out.println(sbh);
} }
