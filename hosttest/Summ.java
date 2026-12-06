import dev.cribsonar.*; import java.nio.*; import java.nio.file.*; import java.util.*;
public class Summ { public static void main(String[] a) throws Exception {
  byte[] b=Files.readAllBytes(Paths.get(a[0])); int C=Integer.parseInt(a[1]); ShortBuffer sb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); int n=b.length/(2*C),P=2048;
  SonarEngine e=new SonarEngine(null); if(C==2) e.setMics(2);
  java.lang.reflect.Method pf=SonarEngine.class.getDeclaredMethod("processFrame",short[][].class); pf.setAccessible(true); java.lang.reflect.Method an=SonarEngine.class.getDeclaredMethod("analyze"); an.setAccessible(true);
  short[] il=new short[C*P]; int next=30; int[] st=new int[3]; List<Double> rates=new ArrayList<>(), steadyRates=new ArrayList<>(); int strong=0;
  for(int off=0; off+P<=n; off+=P){ sb.position(C*off); sb.get(il); short[][] fr=new short[C][P]; for(int i=0;i<P;i++) for(int c=0;c<C;c++) fr[c][i]=il[i*C+c]; pf.invoke(e,(Object)fr);
    double t=(off+P)/48000.0; if(t<next) continue; next+=10; Result r=(Result)an.invoke(e); if(r==null) continue; st[r.state]++; if(r.rhythmStrong) strong++; if(r.state>0&&!Double.isNaN(r.rateBreaths)) rates.add(r.rateBreaths); if(r.state==1) steadyRates.add(r.rateBreaths); }
  Collections.sort(rates); Collections.sort(steadyRates); int k=rates.size(), m=steadyRates.size();
  System.out.printf(Locale.US,"%-24s windows=%d steady=%d irregular=%d none=%d strong-rhythm=%d | rate median %s (IQR %s-%s) | steady-window rate median %s%n",Paths.get(a[0]).getFileName(),st[0]+st[1]+st[2],st[1],st[2],st[0],strong,
    k>0?String.format(Locale.US,"%.0f",rates.get(k/2)):"-",k>0?String.format(Locale.US,"%.0f",rates.get(k/4)):"-",k>0?String.format(Locale.US,"%.0f",rates.get(3*k/4)):"-",m>0?String.format(Locale.US,"%.0f",steadyRates.get(m/2)):"-"); } }
