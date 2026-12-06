import dev.cribsonar.*; import java.nio.*; import java.nio.file.*; import java.util.*;
public class HostTest { public static void main(String[] a) throws Exception {
  byte[] b=Files.readAllBytes(Paths.get(a[0])); ShortBuffer sb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer(); int n=b.length/2; double maxS=Double.parseDouble(a[1]); boolean verbose=a.length>2;
  SonarEngine.DETREND=false; SonarEngine.RHYTHM_GAP=!"0".equals(System.getProperty("gap","1")); SonarEngine e=new SonarEngine(null);
  java.lang.reflect.Method pf=SonarEngine.class.getDeclaredMethod("processFrame",short[][].class); pf.setAccessible(true);
  java.lang.reflect.Method an=SonarEngine.class.getDeclaredMethod("analyze"); an.setAccessible(true);
  short[] f=new short[2048]; int P=2048; int next=30; int[] cnt=new int[3]; List<Double> sds=new ArrayList<>(), spk=new ArrayList<>(), hf=new ArrayList<>(); int agree=0, tot=0; Map<String,Integer> why=new TreeMap<>();
  for(int off=0; off+P<=n && off<maxS*48000; off+=P){ sb.position(off); sb.get(f); pf.invoke(e,(Object)new short[][]{f.clone()});
    double t=(off+P)/48000.0; if(t>=next){ next+=10; Result r=(Result)an.invoke(e); if(r==null) continue; cnt[r.state]++; sds.add(r.waveSd); spk.add(r.spikeRatio); if(r.state>0){ hf.add(r.hfRatio); tot++; if(!Double.isNaN(r.rateBreaths)&&Math.abs(r.rateBreaths-r.rateRhythm)<=0.25*r.rateBreaths) agree++; } for(String w:r.reason.split(", ")) why.merge(w.replaceAll(" \\(.*\\)",""),1,Integer::sum);
      if(verbose) System.out.printf(Locale.US,"  t=%4.0fs state=%d sd=%.3f spike=%.1f b2b=%5.1f rhythm=%5.1f dist=%3.0f  %s%n",t,r.state,r.waveSd,r.spikeRatio,r.rateBreaths,r.rateRhythm,r.rangeCm,r.reason); } }
  Collections.sort(sds); Collections.sort(spk); Collections.sort(hf); int m=sds.size(); int h=hf.size();
  if(h>0) System.out.printf(Locale.US,"   HF-ratio p10/p25/p50/p75/p90 = %.2f/%.2f/%.2f/%.2f/%.2f   rate-agree %d/%d%n",hf.get(h/10),hf.get(h/4),hf.get(h/2),hf.get(3*h/4),hf.get(h*9/10),agree,tot);
  System.out.printf(Locale.US,"%-28s windows=%3d  no-signal=%3d  breathing=%3d  moving/irregular=%3d | sd p10/p50/p90 = %.3f/%.3f/%.3f mm | spike p50/p90 = %.1f/%.1f%n   reasons: %s%n",
    Paths.get(a[0]).getFileName(),m,cnt[0],cnt[1],cnt[2],sds.get(m/10),sds.get(m/2),sds.get(m*9/10),spk.get(m/2),spk.get(m*9/10),why); } }
