import java.nio.*; import java.nio.file.*; import java.util.*;
public class LiveBreath {
  // args: pcmfile outjson windowSec status
  public static void main(String[] a) throws Exception {
    String in=a[0], out=a[1]; double W=Double.parseDouble(a[2]); String status=a.length>3?a[3]:"running";
    double rmin=Double.parseDouble(System.getProperty("rmin","15")), rmax=Double.parseDouble(System.getProperty("rmax","70"));
    double bmin=Double.parseDouble(System.getProperty("bmin","15")), bmax=Double.parseDouble(System.getProperty("bmax","80"));
    int SR=48000,P=2048,D=2; byte[] all=Files.readAllBytes(Paths.get(in)); long nTot=all.length/2; double runSec=nTot/(double)SR;
    double endS=Double.parseDouble(System.getProperty("end","-1")); if(endS>0) nTot=Math.min(nTot,(long)(endS*SR)); runSec=nTot/(double)SR; int frames=(int)(nTot/P); double fr=SR/(double)P, fs=fr/D;
    int nf=(int)Math.min(frames,Math.round(W*fr)); nf-=nf%D; int F0=frames-nf, G=nf/D;
    if(G<40){ write(out,String.format(Locale.US,"{\"status\":\"collecting data\",\"run_s\":%.1f}",runSec)); return; }
    ShortBuffer sb=ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
    double bw=SR/(double)P; int k0=(int)Math.ceil(18000/bw), k1=(int)Math.floor(21000/bw), K=k1-k0+1;
    double[] cs=new double[P], sn=new double[P]; for(int i=0;i<P;i++){cs[i]=Math.cos(2*Math.PI*i/P); sn[i]=-Math.sin(2*Math.PI*i/P);}
    double T=P/(double)SR; int e=P/20; double[] c=new double[P];
    for(int i=0;i<P;i++){double t=i/(double)SR; double w=1; if(i<e)w=0.5-0.5*Math.cos(Math.PI*i/e); else if(i>P-1-e)w=0.5-0.5*Math.cos(Math.PI*(P-1-i)/e); c[i]=w*Math.sin(2*Math.PI*(18000*t+3000/(2*T)*t*t));}
    double[][] C=new double[K][2]; for(int k=0;k<K;k++){double r=0,q=0;int bin=k0+k;for(int i=0;i<P;i++){int m=(int)(((long)bin*i)%P); r+=c[i]*cs[m]; q+=c[i]*sn[m];} C[k][0]=r;C[k][1]=q;}
    double[][][] H=new double[G][K][2];
    for(int f=F0;f<F0+G*D;f++){int g=(f-F0)/D; int base=f*P; for(int k=0;k<K;k++){int bin=k0+k; double r=0,q=0; for(int i=0;i<P;i++){int m=(int)(((long)bin*i)%P); double v=sb.get(base+i); r+=v*cs[m]; q+=v*sn[m];}
      double m2=C[k][0]*C[k][0]+C[k][1]*C[k][1]; H[g][k][0]+=(r*C[k][0]+q*C[k][1])/m2/D; H[g][k][1]+=(q*C[k][0]-r*C[k][1])/m2/D; }}
    double[] wk=new double[K]; for(int k=0;k<K;k++) wk[k]=0.5-0.5*Math.cos(2*Math.PI*(k+0.5)/K);
    double[][] Hm=new double[K][2]; for(int g=0;g<G;g++)for(int k=0;k<K;k++){Hm[k][0]+=H[g][k][0]/G;Hm[k][1]+=H[g][k][1]/G;}
    int dp=0; double best=0; for(int t=0;t<P;t++){double r=0,q=0; for(int k=0;k<K;k++){int m=(int)(((long)(k0+k)*t)%P); double co=cs[m], si=-sn[m]; r+=wk[k]*(Hm[k][0]*co-Hm[k][1]*si); q+=wk[k]*(Hm[k][0]*si+Hm[k][1]*co);} double mm=r*r+q*q; if(mm>best){best=mm;dp=t;}}
    int maxcm=150, nT=(int)(maxcm*2.8)+40; double[][][] h=new double[G][nT][2];
    for(int g=0;g<G;g++) for(int o=0;o<nT;o++){int t=(dp-20+o+P)%P; double r=0,q=0; for(int k=0;k<K;k++){int m=(int)(((long)(k0+k)*t)%P); double co=cs[m], si=-sn[m]; r+=wk[k]*(H[g][k][0]*co-H[g][k][1]*si); q+=wk[k]*(H[g][k][0]*si+H[g][k][1]*co);} h[g][o][0]=r;h[g][o][1]=q;}
    double[] brP=new double[nT], bpm=new double[nT], dyn=new double[nT];
    for(int o=0;o<nT;o++){ double mr=0,mi=0; for(int g=0;g<G;g++){mr+=h[g][o][0];mi+=h[g][o][1];} mr/=G;mi/=G;
      double[] u=new double[G], v=new double[G]; for(int g=0;g<G;g++){u[g]=h[g][o][0]-mr; v[g]=h[g][o][1]-mi; dyn[o]+=u[g]*u[g]+v[g]*v[g];} dyn[o]/=G;
      double pk=0,pf=0; for(double f=bmin/60.0; f<=bmax/60.0; f+=0.5/60){ double p=0; for(int sg=-1;sg<=1;sg+=2){double r=0,q=0; for(int g=0;g<G;g++){double w=0.5-0.5*Math.cos(2*Math.PI*g/(G-1)); double ph=sg*2*Math.PI*f*g/fs; r+=w*(u[g]*Math.cos(ph)+v[g]*Math.sin(ph)); q+=w*(v[g]*Math.cos(ph)-u[g]*Math.sin(ph));} p+=r*r+q*q;} if(p>pk){pk=p;pf=f;} }
      brP[o]=pk/((double)G*G); bpm[o]=pf*60; }
    int bo=-1; double bv=0; for(int o=20+(int)(rmin*2.8); o<Math.min(nT,20+(int)(rmax*2.8)); o++) if(brP[o]>bv){bv=brP[o];bo=o;}
    double lam=34300.0/19500; double[] ph=new double[G]; double prev=0, acc=0;
    for(int g=0;g<G;g++){ double p0=Math.atan2(h[g][bo][1],h[g][bo][0]); if(g>0){double d=p0-prev; while(d>Math.PI)d-=2*Math.PI; while(d<-Math.PI)d+=2*Math.PI; acc+=d;} prev=p0; ph[g]=acc*lam/(4*Math.PI)*10; }
    int hw=(int)Math.round(1.5*fs); double[] s1=new double[G]; for(int g=0;g<G;g++){double m=0;int cc=0; for(int j=-hw;j<=hw;j++){int q=g+j; if(q>=0&&q<G){m+=ph[q];cc++;}} s1[g]=ph[g]-m/cc;}
    double[] s=new double[G]; for(int g=0;g<G;g++){double m=0;int cc=0; for(int j=-1;j<=1;j++){int q=g+j; if(q>=0&&q<G){m+=s1[q];cc++;}} s[g]=m/cc;}
    double[] ab=new double[G]; for(int g=0;g<G;g++) ab[g]=Math.abs(s[g]); double[] abs=ab.clone(); Arrays.sort(abs); double sd=1.4826*abs[G/2]+1e-9;
    int kk=Math.max(1,(int)Math.floor(0.25*fs)); int minGap=(int)Math.round(0.6*fs); List<Integer> pks=new ArrayList<>();
    for(int g=kk; g<G-kk; g++){ boolean mx=true; for(int j=-kk;j<=kk;j++) if(s[g+j]>s[g]){mx=false;break;} if(!mx||s[g]<0.3*sd) continue;
      if(!pks.isEmpty()){ int last=pks.get(pks.size()-1); double tr=Double.MAX_VALUE; for(int q=last;q<=g;q++) tr=Math.min(tr,s[q]);
        if(g-last<minGap || Math.min(s[g],s[last])-tr<0.8*sd){ if(s[g]>s[last]&&g-last<minGap) pks.set(pks.size()-1,g); continue; } }
      pks.add(g); }
    double tStart=(F0*(double)P)/SR; StringBuilder br=new StringBuilder(); for(int i=0;i<pks.size();i++){ if(i>0)br.append(','); br.append(String.format(Locale.US,"%.2f",tStart+(pks.get(i)+0.5)*D*P/(double)SR)); }
    double rateB=Double.NaN; if(pks.size()>=3){ double[] iv=new double[pks.size()-1]; for(int i=1;i<pks.size();i++) iv[i-1]=(pks.get(i)-pks.get(i-1))/fs; Arrays.sort(iv); rateB=60/iv[iv.length/2]; }
    double lastAgo = pks.isEmpty()? W : runSec-(tStart+(pks.get(pks.size()-1)+0.5)*D*P/(double)SR);
    int rec=(int)Math.round(4*fs); double recent=0; for(int g=G-rec; g<G; g++) recent+=s1[g]*s1[g]; recent/=rec;
    double md=0; for(int o=Math.max(0,bo-14);o<Math.min(nT,bo+14);o++) md=Math.max(md,dyn[o]);
    StringBuilder wv=new StringBuilder(); for(int g=0;g<G;g++){ if(g>0)wv.append(','); wv.append(String.format(Locale.US,"%.4f",s[g])); }
    StringBuilder pr=new StringBuilder(); for(int cm=0; cm<maxcm; cm+=5){ int a0=20+(int)(cm*2.8), a1=Math.min(nT,20+(int)((cm+5)*2.8)); double m=0; int mo=a0; for(int o=a0;o<a1;o++) if(brP[o]>m){m=brP[o];mo=o;} if(cm>0)pr.append(','); pr.append(String.format(Locale.US,"[%d,%.1f,%.1f]",cm,10*Math.log10(m/best+1e-30),bpm[mo])); }
    String js=String.format(Locale.US,"{\"computed_at\":%d,\"status\":\"%s\",\"run_s\":%.1f,\"win_t0\":%.2f,\"fs\":%.4f,\"range_cm\":%.0f,\"rate_spectral\":%.1f,\"rate_breaths\":%s,\"breath_db\":%.1f,\"motion_db\":%.1f,\"recent_mm_rms\":%.4f,\"wave_sd_mm\":%.4f,\"last_breath_ago\":%.1f,\"breaths\":[%s],\"wave\":[%s],\"profile\":[%s]}",
      System.currentTimeMillis(),status,runSec,tStart+0.5*D*P/(double)SR,fs,(bo-20)/2.8,bpm[bo],Double.isNaN(rateB)?"null":String.format(Locale.US,"%.1f",rateB),10*Math.log10(bv/best),10*Math.log10(md/best),Math.sqrt(recent),sd,lastAgo,br,wv,pr);
    write(out,js);
  }
  static void write(String out,String js) throws Exception { Path tmp=Paths.get(out+".tmp"); Files.write(tmp,js.getBytes("UTF-8")); Files.move(tmp,Paths.get(out),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
}
