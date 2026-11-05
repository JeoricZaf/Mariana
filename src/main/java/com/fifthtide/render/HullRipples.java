package com.fifthtide.render;

/** Evan Wallace's MIT WebGL Water height/velocity stencil, in metres with closed hull boundaries. */
final class HullRipples {
    private static final float CELL=.0625f, LEFT=-.875f, STEP=1/240f;
    private static final int NX=29, NZ=137;
    private final float[] height=new float[NX*NZ], velocity=new float[NX*NZ], next=new float[NX*NZ];
    private final boolean[] wet=new boolean[NX*NZ];
    private float remainder, flood;

    void advance(float dt,float amount) {
        if(!Float.isFinite(dt)||!Float.isFinite(amount)||dt<=0)return;
        flood=Math.max(0,Math.min(1,amount));
        float radius=FloodSurface.poolRadius(flood);
        for(int z=0;z<NZ;z++)for(int x=0;x<NX;x++) {
            int i=z*NX+x;float wx=LEFT+x*CELL,wz=FloodSurface.MIN_Z+z*CELL;
            float along=1.4f+(wz-1.4f)/Math.max(.001f,radius);
            wet[i]=flood>0&&along>=FloodSurface.MIN_Z&&along<=FloodSurface.MAX_Z
                &&Math.abs(wx)<FloodSurface.halfWidth(wz,flood)*radius;
            if(!wet[i])height[i]=velocity[i]=0;
        }
        if(flood<=0){remainder=0;return;}
        remainder+=Math.min(dt,.1f);
        float c2=Math.min(2.25f,9.81f*.46f*flood),k=c2/(CELL*CELL),damping=(float)Math.exp(-STEP*2.8f);
        while(remainder>=STEP) {
            float sum=0;int count=0;
            for(int z=0;z<NZ;z++)for(int x=0;x<NX;x++) {
                int i=z*NX+x;if(!wet[i])continue;
                float h=height[i],lap=neighbor(x-1,z,h)+neighbor(x+1,z,h)+neighbor(x,z-1,h)+neighbor(x,z+1,h)-4*h;
                velocity[i]=(velocity[i]+lap*k*STEP)*damping;
                next[i]=h+velocity[i]*STEP;sum+=next[i];count++;
            }
            float mean=count==0?0:sum/count,limit=Math.min(.025f,.46f*flood*.4f);
            for(int i=0;i<height.length;i++)height[i]=wet[i]?Math.max(-limit,Math.min(limit,next[i]-mean)):0;
            remainder-=STEP;
        }
    }
    private float neighbor(int x,int z,float edge) {
        return x<0||x>=NX||z<0||z>=NZ||!wet[z*NX+x]?edge:height[z*NX+x];
    }
    void disturb(float x,float z,float radius,float impulse) {
        if(!Float.isFinite(x)||!Float.isFinite(z)||!Float.isFinite(impulse)||radius<=0||!Float.isFinite(radius))return;
        float total=0;int count=0;
        for(int iz=0;iz<NZ;iz++)for(int ix=0;ix<NX;ix++) {
            int i=iz*NX+ix;if(!wet[i])continue;
            float dx=LEFT+ix*CELL-x,dz=FloodSurface.MIN_Z+iz*CELL-z,r2=(dx*dx+dz*dz)/(radius*radius);
            float push=impulse*(1-r2)*(float)Math.exp(-r2);
            velocity[i]+=push;total+=push;count++;
        }
        // Impacts displace existing water; only the model owns the flood volume.
        if(count>0)for(int i=0;i<velocity.length;i++)if(wet[i])velocity[i]-=total/count;
    }
    float height(float x,float z) {
        if(!Float.isFinite(x)||!Float.isFinite(z))return 0;
        float fx=(x-LEFT)/CELL,fz=(z-FloodSurface.MIN_Z)/CELL;
        if(fx<0||fz<0||fx>=NX-1||fz>=NZ-1)return 0;
        int ix=(int)fx,iz=(int)fz;float tx=fx-ix,tz=fz-iz;
        int i=iz*NX+ix;
        return (height[i]*(1-tx)+height[i+1]*tx)*(1-tz)+(height[i+NX]*(1-tx)+height[i+NX+1]*tx)*tz;
    }
    float energy() {float e=0;for(int i=0;i<height.length;i++)e+=height[i]*height[i]+velocity[i]*velocity[i]*.001f;return e;}
    float mean() {float sum=0;int n=0;for(int i=0;i<height.length;i++)if(wet[i]){sum+=height[i];n++;}return n==0?0:sum/n;}
}
