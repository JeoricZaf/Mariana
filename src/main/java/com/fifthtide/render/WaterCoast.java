package com.fifthtide.render;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import com.fifthtide.model.VillageLayout;
import java.util.ArrayList;
import static org.lwjgl.opengl.GL43.*;

/** Inferred bathymetry off the authored Malitbog shore. Tidewater provides the shoaling profile. */
final class WaterCoast implements Disposable {
    private static final int N=1024;
    private static final float[] FLOOR={0,.05f,.25f,.5f};
    private final float[] data=new float[N*N*4];
    private static final float EXTENT=1400;
    // Depth past the waterline is SHALLOW+SLOPE*n+CURVE*n*n; DEEP_N is where it reaches the 26 m shoaling limit.
    private static final float SHALLOW=.08f,SLOPE=.06f,CURVE=.006f;
    private static final float DEEP_N=(float)((-SLOPE+Math.sqrt(SLOPE*SLOPE+4*CURVE*(26-SHALLOW)))/(2*CURVE));
    final int texture=glGenTextures();
    private final int deepTexture=glGenTextures();
    boolean nearShore=true;
    final float[] stations;
    float dx,dy,dz;
    private float directionX,directionZ,travel;
    WaterCoast() {
        var shore=VillageLayout.SHORE;
        var stationList=new ArrayList<Float>();
        for(int j=1;j<shore.size();j++) {
            var a=shore.get(j-1);
            var b=shore.get(j);
            float ex=b.x()-a.x(), ez=b.z()-a.z(), length=(float)Math.hypot(ex,ez);
            int count=Math.max(1,(int)Math.ceil(length/1.5f));
            for(int i=0;i<count;i++) {
                float t=i/(float)count;
                // Shore vertices run toward +Z, so (ez,-ex) points seaward (+X).
                stationList.add(a.x()+ex*t+VillageLayout.FORESHORE_WIDTH*ez/length);
                stationList.add(a.z()+ez*t-VillageLayout.FORESHORE_WIDTH*ex/length);
                stationList.add(ez/length);
                stationList.add(-ex/length);
            }
        }
        stations=new float[stationList.size()];
        for(int i=0;i<stations.length;i++)stations[i]=stationList.get(i);
        float minZ=shore.get(0).z(), maxZ=shore.get(shore.size()-1).z();
        for(int z=0;z<N;z++) {
            float pz=((z+.5f)/N-.5f)*EXTENT;
            float edge=VillageLayout.shoreX(pz);
            float endFade=smooth(0,30,Math.max(minZ-pz,pz-maxZ));
            for(int x=0;x<N;x++) {
                float px=((x+.5f)/N-.5f)*EXTENT;
                float nearest=1000,nx=0,nz=0;
                if(endFade<1) {
                    for(int j=1;j<shore.size();j++) {
                        var a=shore.get(j-1);
                        var b=shore.get(j);
                        float ex=b.x()-a.x(), ez=b.z()-a.z();
                        float t=Math.max(0,Math.min(1,((px-a.x())*ex+(pz-a.z())*ez)/(ex*ex+ez*ez)));
                        float qx=a.x()+t*ex-px,qz=a.z()+t*ez-pz,d=(float)Math.hypot(qx,qz);
                        if(d<nearest) {
                            nearest=d;
                            nx=qx/Math.max(d,.001f);
                            nz=qz/Math.max(d,.001f);
                        }
                    }
                }
                // Keep the foreshore shallow, with valid wave directions all the way to the lip.
                boolean inland=px<=edge;
                float n=Math.max(0,nearest-VillageLayout.FORESHORE_WIDTH);
                float depth=inland?SHALLOW:Math.min(500,SHALLOW+n*SLOPE+n*n*CURVE);
                depth+=(500-depth)*endFade;
                int p=(z*N+x)*4;
                data[p]=depth;
                data[p+1]=inland?0:nx;
                data[p+2]=inland?0:nz;
                data[p+3]=depth>=26?0:arrival(DEEP_N)-arrival(inland?0:n);
            }
        }
        upload(texture,N,data);
        upload(deepTexture,1,new float[]{500,0,0,0});
    }
    /** Antiderivative of 1/sqrt(g*depth(n)), so phase speed matches the wavelength coastProfile assumes. */
    private static float arrival(float n) {
        return (float)(Math.log(2*Math.sqrt(CURVE*(SHALLOW+n*SLOPE+n*n*CURVE))+2*CURVE*n+SLOPE)/Math.sqrt(9.81*CURVE));
    }
    private static void upload(int texture,int size,float[] field) {
        glBindTexture(GL_TEXTURE_2D,texture);
        glTexStorage2D(GL_TEXTURE_2D,1,GL_RGBA32F,size,size);
        glTexSubImage2D(GL_TEXTURE_2D,0,0,0,size,size,GL_RGBA,GL_FLOAT,field);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        glBindTexture(GL_TEXTURE_2D,0);
    }
    float depth(float x,float z) {
        if(!nearShore){directionX=directionZ=travel=0;return 500;}
        float u=Math.max(0,Math.min(N-1.001f,(x/EXTENT+.5f)*N-.5f));
        float v=Math.max(0,Math.min(N-1.001f,(z/EXTENT+.5f)*N-.5f));
        int a=(int)u,b=(int)v;
        float fx=u-a,fz=v-b;
        float depth=interpolate(a,b,fx,fz,0);
        directionX=interpolate(a,b,fx,fz,1);
        directionZ=interpolate(a,b,fx,fz,2);
        travel=interpolate(a,b,fx,fz,3);
        return depth;
    }
    private float interpolate(int a,int b,float x,float z,int c) { int i=(b*N+a)*4+c;return (data[i]*(1-x)+data[i+4]*x)*(1-z)+(data[i+N*4]*(1-x)+data[i+N*4+4]*x)*z; }
    static float attenuation(int c,float depth) { float a=smooth(0,Math.min(40,OceanSpectrum.SIZES[c]*.08f),depth);return FLOOR[c]*smooth(0,.6f,depth)*(1-a)+a; }
    void sample(float x,float z,float time,float roughness) {
        float d=depth(x,z);dx=dy=dz=0;if(d>=26)return;
        float norm=(float)Math.hypot(directionX,directionZ),nx=directionX/Math.max(norm,.001f),nz=directionZ/Math.max(norm,.001f);
        float along=-x*nz+z*nx,s=(time-travel)/9+(float)Math.sin(along*.029+.7)*.07f+(float)Math.sin(along*.083+2.1)*.035f;
        float m=(float)Math.floor(s+.5),u=s-m;
        float blend=smooth(.32f,.5f,Math.abs(u))*.5f;
        float A=amplitude(m,along,roughness)*(1-blend)+amplitude(m+Math.signum(u),along,roughness)*blend;
        float db=(float)Math.pow(A*3.556/.78,.8),b=(db-d)/(db*.5f),ash=A*(float)Math.pow(10/Math.max(.35f,Math.min(10,d)),.25);
        float power=1+2*smooth(-2.5f,0,b),mean=1/(float)Math.sqrt((power+.25)*Math.PI),peak=1+smooth(-1,.3f,b)*.22f;
        float yc=ash*2*(1-mean)*peak,yt=-ash*2*mean*peak,H=yc-yt,bore=smooth(.85f,1.35f,b);
        float setDown=Math.max(yt*.6f,-Math.max(d,0)*.5f),Hb=Math.min(H*.6f,Math.max(d,0)*.75f)*(smooth(0,.3f,d)*.7f+.3f),ycB=yc*(1-bore)+(setDown+Hb)*bore,ytB=yt*(1-bore)+setDown*bore;
        float Xi=H*.8f,Xc=(Xi-Hb*.55f)*bore*smooth(.03f,.3f,Hb),Wt=H*(.25f+.30f*smooth(.1f,.9f,b))*(1-bore)+(Hb*.6f+.08f)*bore;
        float lam=(float)Math.sqrt(Math.max(.3f,Math.min(25,d))*9.81)*9,phi=u-smooth(-3,0,b)*.55f*(1-(float)Math.cos(u*Math.PI*2))/(float)(Math.PI*2);
        float yPre=ash*2*((float)Math.pow(Math.max(((float)Math.cos(phi*Math.PI*2)+1)*.5f,0),power)-mean)*peak;
        float xPre=(float)Math.sin(u*Math.PI*2)*ash*(smooth(-3,0,b)*.25f+.1f);
        float th=Math.max(0,Math.min(1,-u/.09f))*(float)Math.PI/2,fx=(1-(float)Math.cos(th))*(1-bore)+(float)Math.sin(th)*bore,fy=(1-(float)Math.sin(th))*(1-bore)+(float)Math.cos(th)*bore;
        float frontX=u>-.09f?Xc+Wt*fx:Xc+Wt+(lam*.5f-Xc-Wt)*Math.max(0,Math.min(1,(-u-.09f)/.41f));
        float frontY=u>-.09f?ytB+(ycB-ytB)*fy:ytB;
        float cb=(float)Math.pow(Math.max(((float)Math.cos(u*Math.PI*2*.85)+1)*.5f,0),power);
        float backY=ytB+(ycB-ytB)*(cb*(1-bore)+(float)Math.exp(-u*7)*bore);
        float backX=Xc*(float)Math.exp(-u*6)*(1-smooth(.35f,.5f,u))+xPre*(1-bore);
        float weight=smooth(-.35f,.25f,b),env=(1-smooth(13,26,d))*Math.max(.15f,-nx*.9063f+nz*.4226f);
        float dispX=(xPre*(1-weight)+(u<0?frontX+u*lam:backX)*weight)*env;
        dx=nx*dispX;dz=nz*dispX;dy=(yPre*(1-weight)+(u<0?frontY:backY)*weight)*env;
    }
    private static float amplitude(float m,float along,float roughness) {
        float set=Math.abs((float)Math.sin(m*Math.PI/7))*.6f+.55f,warp=(float)Math.sin(along*.016+m*.9)*1.6f;
        float alongV=(float)(Math.sin(along*.062+m*1.7+warp)*.6+Math.sin(along*.13+m*4.1+1.3-warp*.7)*.4);
        return (.35f+roughness*.35f)*set*(1+alongV*.35f);
    }
    private static float smooth(float a,float b,float x){float t=Math.max(0,Math.min(1,(x-a)/(b-a)));return t*t*(3-2*t);}
    void bind(ShaderProgram shader){glActiveTexture(GL_TEXTURE0+11);glBindTexture(GL_TEXTURE_2D,nearShore?texture:deepTexture);shader.setUniformi("u_coast",11);glActiveTexture(GL_TEXTURE0);}
    @Override public void dispose(){glDeleteTextures(texture);glDeleteTextures(deepTexture);}
}
