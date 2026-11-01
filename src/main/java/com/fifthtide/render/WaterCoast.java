package com.fifthtide.render;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import java.util.Random;
import static org.lwjgl.opengl.GL43.*;

/** Bathymetry immediately below the existing rocky silhouettes; no new beach or gameplay terrain.
 * Shore profile uses Tidewater's Green-law shoaling, gamma=.78, plunging face and bore equations. */
final class WaterCoast implements Disposable {
    private static final int N=1024;
    private static final float[] FLOOR={0,.05f,.25f,.5f};
    private final float[] data=new float[N*N*4];
    final int texture=glGenTextures();
    final float[] stations;
    float dx,dy,dz;
    private float directionX,directionZ,travel;
    WaterCoast() {
        float[][] islands={{-122,-184,70,24},{146,-237,94,32},{-255,43,88,29},{229,132,62,22},{-44,330,132,38}};
        float[][][] edges=new float[5][12][2];Random r=new Random(2705);
        for(int c=0;c<5;c++) {
            for(int i=0;i<12;i++){double a=i*Math.PI*2/12;float radius=islands[c][2]*(.68f+r.nextFloat()*.32f);edges[c][i][0]=islands[c][0]+(float)Math.cos(a)*radius;edges[c][i][1]=islands[c][1]+(float)Math.sin(a)*radius*.42f;}
            for(int i=0;i<8;i++)r.nextFloat(); // same cone draws as buildIslands
        }
        java.util.ArrayList<Float> stationList=new java.util.ArrayList<>();
        for(float[][] edge:edges)for(int j=0;j<12;j++) {
            float[] a=edge[j],b=edge[(j+1)%12];float ex=b[0]-a[0],ez=b[1]-a[1],len=(float)Math.hypot(ex,ez);
            int n=Math.max(1,(int)Math.ceil(len/2));
            for(int i=0;i<=n;i++){float t=i/(float)n;stationList.add(a[0]+ex*t);stationList.add(a[1]+ez*t);stationList.add(ez/len);stationList.add(-ex/len);}
            // Duplicate the endpoint: it prevents a ribbon spanning across separate island edges.
        }
        stations=new float[stationList.size()];for(int i=0;i<stations.length;i++)stations[i]=stationList.get(i);
        for(int z=0;z<N;z++)for(int x=0;x<N;x++) {
            float px=((x+.5f)/N-.5f)*1400,pz=((z+.5f)/N-.5f)*1400,min=1000,nx=0,nz=0;
            boolean inside=false;
            for(float[][] edge:edges) {
                boolean in=false;
                for(int i=0,j=11;i<12;j=i++) {
                    float ax=edge[j][0],az=edge[j][1],bx=edge[i][0],bz=edge[i][1];
                    if((az>pz)!=(bz>pz)&&px<(bx-ax)*(pz-az)/(bz-az)+ax)in=!in;
                    float ex=bx-ax,ez=bz-az,t=Math.max(0,Math.min(1,((px-ax)*ex+(pz-az)*ez)/(ex*ex+ez*ez)));
                    float qx=ax+t*ex-px,qz=az+t*ez-pz,d=(float)Math.hypot(qx,qz);
                    if(d<min){min=d;nx=qx/Math.max(d,.001f);nz=qz/Math.max(d,.001f);}
                }
                inside|=in;
            }
            float depth=inside?.32f:Math.min(500,.32f+min*1.5f);int p=(z*N+x)*4;
            data[p]=depth;data[p+1]=nx;data[p+2]=nz;
            data[p+3]=(float)(2*(Math.sqrt(26/9.81)-Math.sqrt(Math.min(depth,26)/9.81))/1.5);
        }
        glBindTexture(GL_TEXTURE_2D,texture);glTexStorage2D(GL_TEXTURE_2D,1,GL_RGBA32F,N,N);glTexSubImage2D(GL_TEXTURE_2D,0,0,0,N,N,GL_RGBA,GL_FLOAT,data);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);glBindTexture(GL_TEXTURE_2D,0);
    }
    float depth(float x,float z) {
        if(Math.abs(x)<60&&Math.abs(z)<60){directionX=directionZ=travel=0;return 500;}
        float u=Math.max(0,Math.min(N-1.001f,(x/1400+.5f)*N-.5f)),v=Math.max(0,Math.min(N-1.001f,(z/1400+.5f)*N-.5f));
        int a=(int)u,b=(int)v;float fx=u-a,fz=v-b;
        float dep=interpolate(a,b,fx,fz,0);directionX=interpolate(a,b,fx,fz,1);directionZ=interpolate(a,b,fx,fz,2);travel=interpolate(a,b,fx,fz,3);return dep;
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
        float Hb=Math.min(H*.6f,Math.max(d,0)*.75f)*(smooth(0,.3f,d)*.7f+.3f),ycB=yc*(1-bore)+(yt*.6f+Hb)*bore,ytB=yt*(1-bore)+yt*.6f*bore;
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
        float weight=smooth(-.35f,.25f,b),env=(1-smooth(13,26,d))*Math.max(.15f,nx*.9063f+nz*.4226f);
        float dispX=(xPre*(1-weight)+(u<0?frontX+u*lam:backX)*weight)*env;
        dx=nx*dispX;dz=nz*dispX;dy=(yPre*(1-weight)+(u<0?frontY:backY)*weight)*env;
    }
    private static float amplitude(float m,float along,float roughness) {
        float set=Math.abs((float)Math.sin(m*Math.PI/7))*.6f+.55f,warp=(float)Math.sin(along*.016+m*.9)*1.6f;
        float alongV=(float)(Math.sin(along*.062+m*1.7+warp)*.6+Math.sin(along*.13+m*4.1+1.3-warp*.7)*.4);
        return (.35f+roughness*.35f)*set*(1+alongV*.35f);
    }
    private static float smooth(float a,float b,float x){float t=Math.max(0,Math.min(1,(x-a)/(b-a)));return t*t*(3-2*t);}
    void bind(ShaderProgram shader){glActiveTexture(GL_TEXTURE0+11);glBindTexture(GL_TEXTURE_2D,texture);shader.setUniformi("u_coast",11);glActiveTexture(GL_TEXTURE0);}
    @Override public void dispose(){glDeleteTextures(texture);}
}
