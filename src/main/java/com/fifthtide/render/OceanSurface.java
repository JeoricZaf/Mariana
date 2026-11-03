package com.fifthtide.render;

/** Inverts horizontal displacement before sampling the same bilinear GPU cascade data. */
final class OceanSurface {
    private final float[] cpuSurface;
    private final CoastField coast;
    private float dx,dy,dz;
    OceanSurface(float[] fields,CoastField coast){this.cpuSurface=fields;this.coast=coast;}
    float maximumHeight() {
        float result=-.13f;
        for(int c=0;c<4;c++) {
            float max=0;for(int i=c*256*256*4+1;i<(c+1)*256*256*4;i+=4)max=Math.max(max,cpuSurface[i]);
            result+=max;
        }
        return result;
    }
    float height(float x,float z,float time,float roughness) {
        float a=x,b=z;
        for(int i=0;i<2;i++) { sampleDisplacement(a,b);if(coast!=null){coast.sample(a,b,time,roughness);dx+=coast.dx;dz+=coast.dz;}a=x-dx;b=z-dz; }
        sampleDisplacement(a,b);
        if(coast!=null){coast.sample(a,b,time,roughness);dy+=coast.dy;}
        return -.13f+dy;
    }
    private void sampleDisplacement(float x,float z) {
        dx=dy=dz=0;
        float depth=coast==null?500:coast.depth(x,z);
        for(int c=0;c<4;c++) {
            float u=x/OceanSpectrum.SIZES[c]*256-.5f,v=z/OceanSpectrum.SIZES[c]*256-.5f;
            int ix=(int)Math.floor(u),iz=(int)Math.floor(v);float fx=u-ix,fz=v-iz;
            int a=((c*256+(iz&255))*256+(ix&255))*4,b=((c*256+(iz&255))*256+((ix+1)&255))*4;
            int d=((c*256+((iz+1)&255))*256+(ix&255))*4,e=((c*256+((iz+1)&255))*256+((ix+1)&255))*4;
            float aa=(1-fx)*(1-fz),bb=fx*(1-fz),dd=(1-fx)*fz,ee=fx*fz;
            float att=depth>=40?1:CoastField.attenuation(c,depth);aa*=att;bb*=att;dd*=att;ee*=att;
            dx+=cpuSurface[a]*aa+cpuSurface[b]*bb+cpuSurface[d]*dd+cpuSurface[e]*ee;
            dy+=cpuSurface[a+1]*aa+cpuSurface[b+1]*bb+cpuSurface[d+1]*dd+cpuSurface[e+1]*ee;
            dz+=cpuSurface[a+2]*aa+cpuSurface[b+2]*bb+cpuSurface[d+2]*dd+cpuSurface[e+2]*ee;
        }
    }
}
