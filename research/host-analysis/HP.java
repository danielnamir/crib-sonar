import java.nio.*; import java.nio.file.*;
public class HP { public static void main(String[] a) throws Exception {
  byte[] b=Files.readAllBytes(Paths.get(a[0])); int n=b.length/2; short[] x=new short[n]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(x);
  int L=401, M=L/2; double fc=16000.0/48000; double[] h=new double[L];
  for(int i=0;i<L;i++){int k=i-M; double lp=(k==0)?2*fc:Math.sin(2*Math.PI*fc*k)/(Math.PI*k); double w=0.42-0.5*Math.cos(2*Math.PI*i/(L-1))+0.08*Math.cos(4*Math.PI*i/(L-1)); h[i]=((k==0)?1:0)-lp*w;}
  short[] y=new short[n]; for(int i=0;i<n;i++){double s=0; for(int j=0;j<L;j++){int q=i-j+M; if(q>=0&&q<n) s+=h[j]*x[q];} y[i]=(short)Math.max(-32767,Math.min(32767,Math.round(s)));}
  ByteBuffer o=ByteBuffer.allocate(n*2).order(ByteOrder.LITTLE_ENDIAN); o.asShortBuffer().put(y); Files.write(Paths.get(a[1]),o.array());
  int pk=0; for(short v:y) pk=Math.max(pk,Math.abs(v)); System.out.println("filtered peak "+pk);
}}
