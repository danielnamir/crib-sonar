import java.nio.*; import java.nio.file.*;
public class RangeProfile { public static void main(String[] a) throws Exception {
  byte[] b=Files.readAllBytes(Paths.get(a[0])); int n=b.length/2; short[] x=new short[n]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(x);
  double t0=Double.parseDouble(a[1]), t1=Double.parseDouble(a[2]);
  int P=480,k0=180,K=31,D=10; int f0=(int)(t0*100); int G=((int)(t1*100)-f0)/D;
  double[][][] H=new double[G][K][2];
  for(int fr=f0;fr<f0+G*D;fr++){int g=(fr-f0)/D; for(int k=0;k<K;k++){int bin=k0+k;double r=0,q=0;for(int i=0;i<P;i++){double ph=-2*Math.PI*((bin*i)%P)/P;double v=x[fr*P+i];r+=v*Math.cos(ph);q+=v*Math.sin(ph);} H[g][k][0]+=r/D;H[g][k][1]+=q/D;}}
  // CIR per group (Hann-windowed across band to cut sidelobes)
  double[][][] h=new double[G][P][2];
  for(int g=0;g<G;g++) for(int t=0;t<P;t++){double r=0,q=0; for(int k=0;k<K;k++){double w=0.5-0.5*Math.cos(2*Math.PI*(k+0.5)/K); double ph=2*Math.PI*(((k0+k)*t)%P)/P; r+=w*(H[g][k][0]*Math.cos(ph)-H[g][k][1]*Math.sin(ph)); q+=w*(H[g][k][0]*Math.sin(ph)+H[g][k][1]*Math.cos(ph));} h[g][t][0]=r;h[g][t][1]=q;}
  double[] st=new double[P], dy=new double[P]; int dp=0;
  for(int t=0;t<P;t++){double mr=0,mi=0; for(int g=0;g<G;g++){mr+=h[g][t][0];mi+=h[g][t][1];} mr/=G;mi/=G; st[t]=mr*mr+mi*mi;
    // slow dynamic: variance of 1-s means (breathing/body sway band), relative
    int per=10; int S=G/per; double[] mR=new double[S],mI=new double[S]; for(int s=0;s<S;s++){for(int g=s*per;g<(s+1)*per;g++){mR[s]+=h[g][t][0]/per;mI[s]+=h[g][t][1]/per;}}
    double v=0; for(int s=0;s<S;s++){double dr=mR[s]-mr,di=mI[s]-mi; v+=dr*dr+di*di;} dy[t]=v/S; }
  for(int t=0;t<P;t++) if(st[t]>st[dp]) dp=t;
  double ref=st[dp];
  System.out.printf("%s %.0f-%.0f s   (round-trip range; 2.8 samples per cm, wraps at ~171 cm)%n",a[0],t0,t1);
  for(int cm=0; cm<170; cm+=5){ double m=0; for(int o=(int)(cm*2.8); o<(int)((cm+5)*2.8); o++) m=Math.max(m,dy[(dp+o)%P]); double d=10*Math.log10(m/ref);
    StringBuilder bar=new StringBuilder(); for(int i=0;i<Math.max(0,(int)Math.round(d+75));i++) bar.append('#'); System.out.printf("  %3d-%3d cm %6.1f dB %s%n",cm,cm+5,d,bar); }
}}
