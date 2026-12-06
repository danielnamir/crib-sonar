import java.nio.*; import java.nio.file.*;
public class Diag {
  public static void main(String[] a) throws Exception {
    byte[] b=Files.readAllBytes(Paths.get(a[0])); int n=b.length/2; short[] x=new short[n];
    ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(x);
    int SR=48000,P=480,k0=180,k1=210,K=k1-k0+1; int F=n/P;
    // raw per-frame spectrum (no template division needed for change detection)
    double[][][] X=new double[F][K][2];
    for(int fr=0;fr<F;fr++) for(int k=0;k<K;k++){int bin=k0+k;double re=0,im=0;for(int i=0;i<P;i++){double ph=-2*Math.PI*((bin*i)%P)/P;double v=x[fr*P+i];re+=v*Math.cos(ph);im+=v*Math.sin(ph);}X[fr][k][0]=re;X[fr][k][1]=im;}
    // per second: relative change of band spectrum vs median spectrum -> robust to strong static path
    int per=100; int S=F/per;
    double[][] mr=new double[K][2]; for(int fr=0;fr<F;fr++)for(int k=0;k<K;k++){mr[k][0]+=X[fr][k][0]/F;mr[k][1]+=X[fr][k][1]/F;}
    double ref=0; for(int k=0;k<K;k++) ref+=mr[k][0]*mr[k][0]+mr[k][1]*mr[k][1];
    System.out.println("per second: dynamic/static power (dB)  [frame-to-frame jitter (dB)]");
    for(int s=0;s<S;s++){ double dyn=0,jit=0; double[][] m=new double[K][2];
      for(int fr=s*per;fr<(s+1)*per;fr++)for(int k=0;k<K;k++){m[k][0]+=X[fr][k][0]/per;m[k][1]+=X[fr][k][1]/per;}
      for(int fr=s*per;fr<(s+1)*per;fr++)for(int k=0;k<K;k++){double dr=X[fr][k][0]-m[k][0],di=X[fr][k][1]-m[k][1];dyn+=dr*dr+di*di; if(fr>s*per){double jr=X[fr][k][0]-X[fr-1][k][0],ji=X[fr][k][1]-X[fr-1][k][1];jit+=jr*jr+ji*ji;}}
      dyn/=per; jit/=(per-1);
      double d=10*Math.log10(dyn/ref); StringBuilder bar=new StringBuilder(); for(int i=0;i<Math.max(0,(int)Math.round((d+60)));i++)bar.append('#');
      System.out.printf("  t=%2ds %6.1f dB [%6.1f] %s%n",s,d,10*Math.log10(jit/ref),bar);
    }
  }
}
