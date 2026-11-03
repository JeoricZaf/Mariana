package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;
import java.util.Random;

/** Original rain ribbons, clipped against the whole sky trajectory and the sampled sea. */
public final class RainGeometry {
    public static final int LIMIT=850;
    public final float[] vertices=new float[LIMIT*6*7];
    /** One key per emitted ribbon: original seed plus fall-cycle incarnation, not compacted slot. */
    public final long[] identities=new long[LIMIT];
    private final float[] seeds=new float[LIMIT*4];
    @FunctionalInterface public interface Sea {float height(float x,float z);}
    public RainGeometry(){Random random=new Random(41873);for(int i=0;i<seeds.length;i++)seeds[i]=random.nextFloat();}
    int build(PerspectiveCamera camera,float time,float intensity,int quality,WeatherSurfaces.Index obstacles,float maximumHeight,Sea sea) {
        int offset=0;
        Vector3 start=new Vector3(),end=new Vector3(),upstream=new Vector3(),sample=new Vector3(),fall=new Vector3(-intensity*.58f,-1,.12f);
        int count=Math.min(LIMIT,(int)(intensity*LIMIT))*(quality+1)/3;
        for(int i=0;i<count;i++) {
            int seed=i*4;float phase=seeds[seed+2]-time*(9f+intensity*15f)/24f;
            float y=.3f+(phase-(float)Math.floor(phase))*24f,length=.40f+seeds[seed+3]*.85f+intensity*.45f;
            upstream.set((seeds[seed]-.5f)*48f,35,(seeds[seed+1]-.5f)*48f);
            start.set(upstream).mulAdd(fall,35-y);end.set(start).mulAdd(fall,length);
            float contact=obstacles.hit(upstream,end,.04f,null),visible=(35-y)/(35-y+length);
            if(contact>=0&&contact<=visible)continue;
            if(contact>=0)end.set(upstream).lerp(end,Math.max(visible,contact-.0001f));
            if(start.y<maximumHeight+3.5f&&start.y<sea.height(start.x,start.z)+.08f)continue;
            int samples=end.y>maximumHeight+3.5f?0:Math.max(1,(int)Math.ceil(start.dst(end)/.05f));
            for(int j=1;j<=samples;j++) {
                sample.set(start).lerp(end,j/(float)samples);
                if(sample.y<sea.height(sample.x,sample.z)+.08f){end.set(start).lerp(end,(j-1)/(float)samples);break;}
            }
            identities[offset/42]=((long)(int)Math.floor(phase)<<32)|(i&0xffffffffL);
            Vector3 side=new Vector3(end).sub(start).crs(sample.set(camera.position).sub(start)).nor().scl(.025f);
            offset=vertex(offset,start,-1,side,.08f*intensity);offset=vertex(offset,start,1,side,.08f*intensity);
            offset=vertex(offset,end,1,side,.22f*intensity);offset=vertex(offset,start,-1,side,.08f*intensity);
            offset=vertex(offset,end,1,side,.22f*intensity);offset=vertex(offset,end,-1,side,.22f*intensity);
        }
        return offset;
    }
    private int vertex(int offset,Vector3 p,int sign,Vector3 side,float alpha) {
        vertices[offset++]=p.x+sign*side.x;vertices[offset++]=p.y+sign*side.y;vertices[offset++]=p.z+sign*side.z;
        vertices[offset++]=.73f;vertices[offset++]=.84f;vertices[offset++]=.86f;vertices[offset++]=alpha;return offset;
    }
}
