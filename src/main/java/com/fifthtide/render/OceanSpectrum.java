package com.fifthtide.render;

/** Tidewater's Horvath/JONSWAP spectrum, PCG seed and finite-depth dispersion.
 * Adapted from OceanFFT.js, MIT © 2026 DRG Software Solutions LLC; see third-party-licenses. */
final class OceanSpectrum {
    static final int N=256, CASCADES=4;
    static final float[] SIZES={733,157,33.3f,7.1f};
    static final double G=9.81, TWO_PI=Math.PI*2;
    final float[] initial=new float[N*N*CASCADES*4], waves=new float[initial.length];
    OceanSpectrum() { this(7,120,.48); }
    OceanSpectrum(double windSpeed,double fetch,double swellScale) {
        for(int c=0;c<CASCADES;c++) {
            double dk=TWO_PI/SIZES[c],low=c==0?.0001:TWO_PI/SIZES[c]*6;
            double high=c==3?9999:TWO_PI/SIZES[c+1]*6;
            for(int z=0;z<N;z++) for(int x=0;x<N;x++) {
                int i=c*N*N+z*N+x,p=i*4;
                double kx=(x-N/2)*dk,kz=(z-N/2)*dk,k=Math.hypot(kx,kz);
                waves[p]=(float)kx; waves[p+1]=(float)kz;
                if(k<low||k>high)continue;
                double w=Math.sqrt(k*G*Math.tanh(Math.min(k*500,20)));
                double kd=Math.min(k*500,20),ch=Math.cosh(kd);
                double dw=G*(500*k/(ch*ch)+Math.tanh(kd))/w*.5;
                double theta=Math.atan2(kz,kx);
                double energy=system(k,w,theta,1,windSpeed,25,fetch,.85,.05,.01)
                    +system(k,w,theta,swellScale,6,5,1200,1,.9,.1);
                double amp=Math.sqrt(Math.max(energy,0)*Math.abs(dw)/k*dk*dk)*.5;
                int seed=i*4+1337*7919;
                double u1=unit(pcg(seed)),u2=unit(pcg(seed+1)),r=Math.sqrt(-2*Math.log(u1));
                initial[p]=(float)(r*Math.cos(u2*TWO_PI)*amp);
                initial[p+1]=(float)(r*Math.sin(u2*TWO_PI)*amp);
                waves[p+2]=(float)(1/k); waves[p+3]=(float)w;
            }
            for(int z=0;z<N;z++) for(int x=0;x<N;x++) {
                int p=(c*N*N+z*N+x)*4,m=(c*N*N+((N-z)%N)*N+(N-x)%N)*4;
                initial[p+2]=initial[m];initial[p+3]=-initial[m+1];
            }
        }
    }
    double rms() { double e=0;for(int i=0;i<initial.length;i+=4)e+=2*(initial[i]*(double)initial[i]+initial[i+1]*(double)initial[i+1]);return Math.sqrt(e); }
    static float wind(float roughness) {
        float r=Math.max(0,Math.min(3,roughness*3));int a=Math.min(2,(int)r);
        float[] speeds={3.5f,7,12,20};return speeds[a]+(speeds[a+1]-speeds[a])*(r-a);
    }
    private static double system(double k,double w,double theta,double scale,double wind,double angle,
                                  double fetch,double blend,double swell,double fade) {
        double alpha=.076*Math.pow(G*fetch*1000/(wind*wind),-.22);
        double peak=22*Math.pow(wind*fetch*1000/(G*G),-.33),sigma=w<=peak?.07:.09;
        double d=w-peak,r=Math.exp(-d*d/(2*sigma*sigma*peak*peak));
        double wh=w*Math.sqrt(500/G),tma=wh<=1?wh*wh*.5:wh<2?1-(2-wh)*(2-wh)*.5:1;
        double j=scale*tma*alpha*G*G*Math.pow(w,-5)*Math.exp(-1.25*Math.pow(peak/w,4))*Math.pow(3.3,r);
        double ratio=w/peak,sp=w>peak?Math.pow(ratio,-2.5)*9.77:Math.pow(ratio,5)*6.97;
        double s=sp+Math.tanh(Math.min(ratio,20))*16*swell*swell,s2=s*s,s3=s2*s,s4=s3*s;
        double norm=s<5?s4*-.000564+s3*.00776-s2*.044+s*.192+.163:
            s4*-4.80e-8+s3*1.07e-5-s2*9.53e-4+s*.059+.393;
        double a=theta-Math.toRadians(angle),ct=Math.cos(a);
        double base=ct>0?ct*ct*2/Math.PI:0;
        double directional=base*(1-blend)+norm*Math.pow(Math.abs(Math.cos(a*.5)),s*2)*blend;
        return j*directional*Math.exp(-fade*fade*k*k);
    }
    static int pcg(int v) {
        int state=v*747796405+(int)2891336453L;
        int word=((state>>>((state>>>28)+4))^state)*277803737;
        return (word>>>22)^word;
    }
    private static double unit(int h) { return (h>>>8)/16777216.0+.5/16777216; }
}
