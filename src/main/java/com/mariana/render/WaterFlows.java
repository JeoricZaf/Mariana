package com.mariana.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Disposable;
import java.util.List;

/** Volume-fed ballistic particles, reconstructed liquid surfaces and fine impact spray. Presentation only. */
final class WaterFlows implements Disposable {
    interface Surface { float height(float x,float z); }
    private static final int STRIDE=12, CAPACITY=32000, HISTORY=512, IMPACTS=8;
    private final float[] vertices=new float[CAPACITY*STRIDE],hullImpacts=new float[IMPACTS*4],seaImpacts=new float[IMPACTS*4];
    private final Mesh mesh=new Mesh(false,CAPACITY,0,
        VertexAttribute.Position(),VertexAttribute.Normal(),VertexAttribute.TexCoords(0),
        new VertexAttribute(VertexAttributes.Usage.Generic,4,"a_water"));
    private final ShaderProgram shader=new ShaderProgram(Gdx.files.internal("shaders/flow.vert"),Gdx.files.internal("shaders/flow.frag"));
    private final Parcel[] parcels=new Parcel[HISTORY];
    private final ScreenSpaceFluid fluid=new ScreenSpaceFluid();
    private final BucketWater bucketWater=new BucketWater();
    private HullRipples ripples;
    private float simulationDt;
    private int effects=2;
    void configure(com.mariana.model.GameSettings s){effects=s.get(com.mariana.model.GameSettings.Key.EFFECTS);fluid.configure(s);}
    private final Vector3 gravity=new Vector3(0,-WaterFlowMath.GRAVITY,0);
    private final Vector3 from=new Vector3(),to=new Vector3(),normal=new Vector3(),previousMouth=new Vector3(),mouth=new Vector3();
    private final Vector3 velocity=new Vector3(),a=new Vector3(),b=new Vector3(),c=new Vector3(),d=new Vector3();
    private final Vector3 axis=new Vector3(),side=new Vector3(),up=new Vector3(),center=new Vector3();
    private final Vector3 rimSide=new Vector3();
    private final Vector3 solidPoint=new Vector3(),solidNormal=new Vector3();
    private final Matrix4 inverseBoat=new Matrix4(),body=new Matrix4();
    private int used,hullCount,seaCount,nextParcel,bucketStart;
    private float lastTime=Float.NaN,nextEmission,lastBucketImpact=-100,lastSolidSplash=-100;
    private boolean hadMouth,waterContact;

    private static final class Parcel {
        final Vector3 start=new Vector3(),velocity=new Vector3(),position=new Vector3();
        float birth=-100,segmentTime,flow,radius;
        int lane;
        boolean hit;
    }
    WaterFlows() {
        if(!shader.isCompiled())throw new IllegalStateException(shader.getLog());
        for(int i=0;i<HISTORY;i++)parcels[i]=new Parcel();
    }

    void prepare(SceneState s,float dt,float phase,boolean bucketVisible,ModelInstance bucket,Matrix4 boat,
                 HullWaterMotion slosh,HullRipples ripples,List<WeatherSurfaces.Placed> obstacles,Surface sea,WaterWake wake,PerspectiveCamera camera) {
        // A paused frame retains contact results instead of rebuilding them against newer GPU readbacks.
        if(s.time==lastTime)return;
        used=0;hullCount=0;seaCount=0;fluid.clear();inverseBoat.set(boat).inv();
        this.ripples=ripples;simulationDt=dt;
        WeatherSurfaces.Index collisions=new WeatherSurfaces.Index(obstacles);
        if(s.leaks!=null)for(SceneState.LeakVisual leak:s.leaks)leak(s,leak,boat,slosh,collisions,sea,camera);
        // The breaking crest stays in the sea frame as the bangka turns through it.
        boolean endingWave = s.endingBeat == com.mariana.model.EndingDirector.Beat.CAPSIZE
            || s.endingBeat == com.mariana.model.EndingDirector.Beat.QUIET_PAUSE;
        Matrix4 wave = endingWave ? new Matrix4().translate(s.boatX,-.45f,s.boatZ).rotate(Vector3.Y,s.boatYaw).translate(1.85f,0,0)
            : boat;
        waveSheet(s,wave,endingWave);
        boolean advancing=!Float.isFinite(lastTime)||s.time>lastTime;
        if(Float.isFinite(lastTime)&&s.time<lastTime) {
            for(Parcel p:parcels)p.birth=-100;
            hadMouth=false;nextEmission=s.time;
        }
        if(bucketVisible) {
            body.set(bucket.transform).mul(bucket.getNode("body").globalTransform);
            bucketWater.advance(dt,phase,s.bucketCycling,body);
            if(s.bucketCycling&&s.flood>0&&phase>.08f&&phase<.26f) {
                body.getTranslation(a).mul(inverseBoat);ripples.disturb(a.x,a.z,.20f,-dt*.20f);
            }
            BucketWater.mouth(mouth,body);
            BucketWater.launchVelocity(velocity,body);
            rimSide.set(1,0,0).rot(body).nor();
            if(hadMouth&&dt>0)velocity.mulAdd(a.set(mouth).sub(previousMouth).scl(1/dt).limit(3),1);
            if(advancing&&bucketWater.discharge>.00005f) {
                if(nextEmission<s.time-Math.min(dt,.1f))nextEmission=s.time-Math.min(dt,.1f);
                while(nextEmission<=s.time) {
                    float t=dt>0?MathUtils.clamp((s.time-nextEmission)/dt,0,1):0;
                    for(int lane=0;lane<3;lane++) {
                        Parcel p=parcels[nextParcel++%HISTORY];
                        p.start.set(mouth);if(hadMouth)p.start.lerp(previousMouth,t);
                        p.start.mulAdd(rimSide,(lane-1)*.035f);
                        p.velocity.set(velocity);p.birth=nextEmission;p.segmentTime=p.birth;p.hit=false;p.lane=lane;
                        p.flow=bucketWater.discharge/3;
                    }
                    nextEmission+=1/120f;
                }
            } else if(advancing)nextEmission=s.time;
            if(advancing){previousMouth.set(mouth);hadMouth=true;}
        } else {hadMouth=false;bucketWater.advance(dt,phase,false,body);}

        Parcel[] previousLane=new Parcel[3];
        for(int k=0;k<HISTORY;k++) {
            Parcel p=parcels[(nextParcel+k)%HISTORY];float age=s.time-p.segmentTime;
            if(s.time-p.birth<0||s.time-p.birth>1.3f||p.hit){previousLane[p.lane]=null;continue;}
            WaterFlowMath.position(p.position,p.start,p.velocity,gravity,age);
            if(advancing) {
                WaterFlowMath.position(from,p.start,p.velocity,gravity,Math.max(0,age-dt));
                float hit=contact(from,p.position,s,boat,slosh,collisions,sea,normal);
                if(hit>=0) {
                    to.set(p.position);p.position.set(from).lerp(to,hit);p.hit=waterContact;
                    if(waterContact&&s.time-lastBucketImpact>.10f) {
                        a.set(p.position).mul(inverseBoat);
                        if(Math.abs(a.x)>FloodSurface.halfWidth(a.z,s.flood)
                                &&Math.abs(p.position.y-sea.height(p.position.x,p.position.z))<.025f)
                            wake.bucketImpact(p.position.x,p.position.z);
                        else ripples.disturb(a.x,a.z,.13f,-.04f);
                        lastBucketImpact=s.time;
                    }
                    if(!waterContact) {
                        // An intercepted pour runs along the rail/platform before falling off its edge.
                        p.velocity.mulAdd(gravity,age);
                        if(normal.dot(p.velocity)>0)normal.scl(-1);
                        WaterFlowMath.slide(p.velocity,normal);
                        p.start.set(p.position).mulAdd(normal,.005f);p.segmentTime=s.time;
                        if(s.time-lastSolidSplash>.08f) {
                            solidPoint.set(p.position);solidNormal.set(normal);lastSolidSplash=s.time;
                        }
                    }
                    previousLane[p.lane]=null;continue;
                }
            }
            float r=WaterFlowMath.radius(p.flow,a.set(p.velocity).mulAdd(gravity,age).len());
            p.radius=r;
            Parcel previous=previousLane[p.lane];
            if(previous!=null&&p.birth>=previous.birth&&p.birth-previous.birth<.025f&&previous.position.dst2(p.position)<.10f) {
                fluid.segment(previous.position,p.position,previous.radius,r);
            } else if(r>.001f)droplet(p.position,r*.8f,camera,.75f,p.birth);
            previousLane[p.lane]=p;
        }

        float solidAge=s.time-lastSolidSplash;
        if(solidAge>=0&&solidAge<.25f)splash(solidPoint,solidNormal,.35f,solidAge,camera,s.time);
        for(int i=0;i<8;i++) {
            float age=s.time-wake.splashes[i*3+2];if(age<0||age>.8f)continue;
            center.set(wake.splashes[i*3],0,wake.splashes[i*3+1]);center.y=sea.height(center.x,center.z);
            impact(seaImpacts,seaCount++,center.x,center.z,(float)Math.exp(-age*4),age);
            splash(center,Vector3.Y,1,age,camera,s.time);
        }
        lastTime=s.time;
        bucketStart=used/STRIDE;
        if(bucketVisible&&s.bucketCycling)bucketSurface(bucket);
        if(used>0)mesh.setVertices(vertices,0,used);
    }

    private void bucketSurface(ModelInstance bucket) {
        if(bucketWater.volume<.00001f)return;
        Matrix4 frame=new Matrix4(bucket.transform).mul(bucket.getNode("body").globalTransform);
        java.util.ArrayList<Vector3> contour=new java.util.ArrayList<>();
        for(int i=0;i<64;i++) {
            float t=i*MathUtils.PI2/64,t2=(i+1)*MathUtils.PI2/64;
            a.set(BucketWater.BASE_RADIUS*MathUtils.cos(t),BucketWater.BOTTOM,BucketWater.BASE_RADIUS*MathUtils.sin(t)).mul(frame);
            b.set(BucketWater.RIM_RADIUS*MathUtils.cos(t),BucketWater.RIM,BucketWater.RIM_RADIUS*MathUtils.sin(t)).mul(frame);
            c.set(BucketWater.BASE_RADIUS*MathUtils.cos(t2),BucketWater.BOTTOM,BucketWater.BASE_RADIUS*MathUtils.sin(t2)).mul(frame);
            d.set(BucketWater.RIM_RADIUS*MathUtils.cos(t2),BucketWater.RIM,BucketWater.RIM_RADIUS*MathUtils.sin(t2)).mul(frame);
            surfaceCrossing(contour,a,b);surfaceCrossing(contour,a,c);surfaceCrossing(contour,b,d);
        }
        if(contour.size()<3)return;
        Vector3 origin=new Vector3();for(Vector3 p:contour)origin.add(p);origin.scl(1f/contour.size());
        contour.sort(java.util.Comparator.comparingDouble(p->Math.atan2(p.z-origin.z,p.x-origin.x)));
        for(int i=0;i<contour.size();i++) {
            a.set(origin);b.set(contour.get(i));c.set(contour.get((i+1)%contour.size()));
            normal.set(Vector3.Y);
            vertex(a,.5f,.5f,-1,.95f,0,.16f);
            vertex(b,0,0,-1,.95f,0,.16f);vertex(c,1,0,-1,.95f,0,.16f);
        }
    }
    private void surfaceCrossing(java.util.List<Vector3> out,Vector3 p,Vector3 q) {
        float h=bucketWater.height;
        if((p.y<h&&q.y>=h)||(q.y<h&&p.y>=h))out.add(new Vector3(p).lerp(q,(h-p.y)/(q.y-p.y)));
    }

    private void leak(SceneState s,SceneState.LeakVisual leak,Matrix4 boat,HullWaterMotion slosh,
                      WeatherSurfaces.Index collisions,Surface sea,PerspectiveCamera camera) {
        float severity=MathUtils.clamp(leak.severity,0,1),inward=leak.x>0?-1:1;
        // shortcut: elevated gameplay seams have no hydrostatic head; visual pressure stays authored until the hull layout changes.
        float speed=WaterFlowMath.speed(.08f+severity*.16f),flow=.00065f+severity*.0009f;
        from.set(0,1.08f,leak.z).mul(boat);to.set(leak.x-inward*.4f,1.08f,leak.z).mul(boat);
        float shell=collisions.hit(from,to,0,null);
        if(shell>=0)from.lerp(to,shell).mulAdd(a.set(inward,0,0).rot(boat),.008f);
        else from.set(leak.x+inward*.025f,1.08f,leak.z).mul(boat);
        velocity.set(inward*speed,0,0).rot(boat);
        Vector3 origin=new Vector3(from),launch=new Vector3(velocity),last=new Vector3(from);
        a.set(origin).mul(inverseBoat);
        if(poolHeight(s,slosh,a.x,a.z)>=a.y) {
            impact(hullImpacts,hullCount++,a.x,a.z,severity*.12f,0);
            ripples.disturb(a.x,a.z,.11f,-severity*simulationDt*.45f);return;
        }
        float age=0,film=1;boolean splashedWood=false;
        for(int j=1;j<=72;j++) {
            age+=1/90f;
            WaterFlowMath.position(to,origin,launch,gravity,age);
            float hit=contact(last,to,s,boat,slosh,collisions,sea,normal);
            Vector3 hitNormal=hit>=0?new Vector3(normal):null;
            if(hit>=0)to.lerp(last,1-hit);
            float radius=WaterFlowMath.radius(flow,a.set(launch).mulAdd(gravity,age).len());
            float rough=film*(1+.10f*MathUtils.sin(age*44-s.time*29+leak.z*3));
            float previousRough=film*(1+.10f*MathUtils.sin(Math.max(0,age-1/90f)*44-s.time*29+leak.z*3));
            float previousRadius=WaterFlowMath.radius(flow,a.set(launch).mulAdd(gravity,Math.max(0,age-1/90f)).len());
            // A coherent jet leaves the seam before capillary necking separates its falling tail.
            if(age>.18f&&film<1.3f&&fract((s.time-age)*14+leak.z)<.20f)
                droplet(to,radius*.7f,camera,.8f,s.time-age);
            else fluid.segment(last,to,previousRadius*(1+(previousRough/film-1)*.5f),radius*(1+(rough/film-1)*.5f));
            if(hit>=0) {
                center.set(to);a.set(center).mul(inverseBoat);
                if(waterContact||a.y<=poolHeight(s,slosh,a.x,a.z)+.008f) {
                    impact(hullImpacts,hullCount++,a.x,a.z,.16f+severity*.24f,0);
                    ripples.disturb(a.x,a.z,.10f,-severity*simulationDt*.65f);
                    splash(center,hitNormal,severity,-1,camera,s.time+leak.z);return;
                }
                if(!splashedWood){splash(center,hitNormal,severity*.35f,-1,camera,s.time+leak.z);splashedWood=true;}
                launch.mulAdd(gravity,age);
                if(hitNormal.dot(launch)>0)hitNormal.scl(-1);
                WaterFlowMath.slide(launch,hitNormal);
                origin.set(to).mulAdd(hitNormal,.004f);last.set(origin);age=0;film=2.5f;
                continue;
            }
            film=MathUtils.lerp(film,1,.16f);
            last.set(to);
        }
    }

    /** Earliest hull-triangle or receiving-water crossing; not a target chosen by the animation. */
    private float contact(Vector3 start,Vector3 end,SceneState s,Matrix4 boat,HullWaterMotion slosh,
                          WeatherSurfaces.Index collisions,Surface sea,Vector3 n) {
        waterContact=false;
        float hit=collisions.hit(start,end,.0015f,n);
        a.set(start).mul(inverseBoat);b.set(end).mul(inverseBoat);
        float pool=poolHeight(s,slosh,b.x,b.z);
        float startHeight,endHeight;
        boolean inside=Math.abs(b.x)<FloodSurface.halfWidth(b.z,s.flood)&&b.z>=FloodSurface.MIN_Z&&b.z<=FloodSurface.MAX_Z;
        if(inside) {startHeight=a.y-pool;endHeight=b.y-pool;}
        else {startHeight=start.y-sea.height(start.x,start.z);endHeight=end.y-sea.height(end.x,end.z);}
        if(startHeight>=0&&endHeight<=0) {
            float water=startHeight/Math.max(.000001f,startHeight-endHeight);
            if(hit<0||water<hit){hit=water;waterContact=true;n.set(0,1,0);if(inside)n.rot(boat).nor();}
        }
        return hit;
    }

    private float poolHeight(SceneState s,HullWaterMotion slosh,float x,float z) {
        float radius=FloodSurface.poolRadius(s.flood);
        float along=1.4f+(z-1.4f)/Math.max(.001f,radius);
        if(s.flood<=0||along<FloodSurface.MIN_Z||along>FloodSurface.MAX_Z
                ||Math.abs(x)>FloodSurface.halfWidth(z,s.flood)*radius)return com.mariana.model.BoatDeck.FLOOR_Y;
        return FloodSurface.height(s.flood,s.time,0,x,z)
            +MathUtils.clamp(slosh.slopeX()*x+slosh.slopeZ()*(z-1.4f),-.025f,.025f)*Math.min(1,s.flood*12)+ripples.height(x,z);
    }

    private static void impact(float[] out,int index,float x,float z,float strength,float age) {
        if(index>=IMPACTS)return;int i=index*4;out[i]=x;out[i+1]=z;out[i+2]=strength;out[i+3]=age;
    }
    void bindImpacts(ShaderProgram target,boolean hull) {
        target.setUniformi("u_flowCount",Math.min(IMPACTS,hull?hullCount:seaCount));
        target.setUniform4fv("u_flowImpacts",hull?hullImpacts:seaImpacts,0,IMPACTS*4);
    }

    private void splash(Vector3 point,Vector3 n,float strength,float eventAge,PerspectiveCamera camera,float time) {
        Vector3 hit=new Vector3(point),surfaceNormal=new Vector3(n);
        side.set(n).crs(Math.abs(n.y)<.95f?Vector3.Y:Vector3.X).nor();up.set(n).crs(side).nor();
        Vector3 tangent=new Vector3(side),bitangent=new Vector3(up);
        float radius=.045f+strength*.065f;
        for(int i=0;i<24;i++) {
            if(i%3!=0)continue;
            float angle=(i+.2f*MathUtils.sin(time*17+i))*MathUtils.PI2/24,next=angle+MathUtils.PI2/32;
            a.set(hit).mulAdd(tangent,MathUtils.cos(angle)*radius*.22f).mulAdd(bitangent,MathUtils.sin(angle)*radius*.22f).mulAdd(surfaceNormal,.003f);
            b.set(hit).mulAdd(tangent,MathUtils.cos(angle)*radius).mulAdd(bitangent,MathUtils.sin(angle)*radius)
                .mulAdd(surfaceNormal,.008f+.018f*MathUtils.sin(angle*5-time*24));
            c.set(hit).mulAdd(tangent,MathUtils.cos(next)*radius).mulAdd(bitangent,MathUtils.sin(next)*radius)
                .mulAdd(surfaceNormal,.008f+.018f*MathUtils.sin(next*5-time*24));
            d.set(hit).mulAdd(tangent,MathUtils.cos(next)*radius*.22f).mulAdd(bitangent,MathUtils.sin(next)*radius*.22f).mulAdd(surfaceNormal,.003f);
            quad(a,b,c,d,3,i/24f,0,(i+1)/24f,1,strength*.55f,time,.004f);
        }
        for(int i=0;i<(effects==2?28:effects==1?12:4);i++) {
            float seed=fract(i*.618034f),age=eventAge<0?fract(time*2.3f+seed)*.28f:eventAge;
            float angle=i*2.399963f,speed=.25f+.8f*fract(i*.754877f);
            velocity.set(tangent).scl(MathUtils.cos(angle)*speed).mulAdd(bitangent,MathUtils.sin(angle)*speed)
                .mulAdd(surfaceNormal,.45f+.65f*seed);
            WaterFlowMath.position(center,hit,velocity,gravity,age);
            if(center.dot(surfaceNormal)<hit.dot(surfaceNormal)+.003f)continue;
            float size=(.0015f+.003f*seed)*(1-age/1.1f);
            side.set(camera.direction).crs(camera.up).nor().scl(size);up.set(camera.up).scl(size*(1+age*3));
            a.set(center).sub(side).sub(up);b.set(center).add(side).sub(up);
            c.set(center).add(side).add(up);d.set(center).sub(side).add(up);
            quad(a,b,c,d,2,0,0,1,1,(1-age)*strength,time,size);
        }
    }
    private void droplet(Vector3 point,float radius,PerspectiveCamera camera,float alpha,float phase) {
        fluid.particle(point,radius,.65f);
    }    private static float fract(float x) {return x-(float)Math.floor(x);}

    private void waveSheet(SceneState s,Matrix4 boat,boolean endingWave) {
        float strength=MathUtils.clamp(s.waveImpact,0,1);if(strength<.01f)return;
        float side=s.waveImpactSide;
        float height = endingWave ? .65f+.88f*strength : 1.28f+.25f*strength;
        for(int z=0;z<36;z++)for(int x=0;x<12;x++) {
            float u=x/12f,v=z/36f;
            wavePoint(a,u,v,height,side,s.time,boat);wavePoint(b,u+1/12f,v,height,side,s.time,boat);
            wavePoint(c,u+1/12f,v+1/36f,height,side,s.time,boat);wavePoint(d,u,v+1/36f,height,side,s.time,boat);
            quad(a,b,c,d,1,v,u,v+1/36f,u+1/12f,strength*.65f,s.time,.012f);
        }
    }
    private void wavePoint(Vector3 out,float u,float v,float height,float side,float time,Matrix4 boat) {
        float z=-3+v*7.5f;
        float y=height+.14f*MathUtils.sin(u*MathUtils.PI)-u*u*.65f
            +.025f*MathUtils.sin(z*9-time*16)*u;
        out.set(side*(1.05f-u*.85f),y,z).mul(boat);
    }
    private void quad(Vector3 p,Vector3 q,Vector3 r,Vector3 t,float type,float u,float v,float u2,float v2,float alpha,float phase,float width) {
        normal.set(q).sub(p).crs(axis.set(r).sub(p)).nor();
        vertex(p,u,v,type,alpha,phase,width);vertex(q,u,v2,type,alpha,phase,width);vertex(r,u2,v2,type,alpha,phase,width);
        vertex(r,u2,v2,type,alpha,phase,width);vertex(t,u2,v,type,alpha,phase,width);vertex(p,u,v,type,alpha,phase,width);
    }
    private void vertex(Vector3 p,float u,float v,float type,float alpha,float phase,float width) {
        if(used+STRIDE>vertices.length)throw new IllegalStateException("Water flow vertex budget exceeded");
        vertices[used++]=p.x;vertices[used++]=p.y;vertices[used++]=p.z;
        vertices[used++]=normal.x;vertices[used++]=normal.y;vertices[used++]=normal.z;
        vertices[used++]=u;vertices[used++]=v;vertices[used++]=type;vertices[used++]=alpha;vertices[used++]=phase;vertices[used++]=width;
    }

    void draw(PerspectiveCamera camera,SceneState scene,Vector3 sun,OceanMaterial material) {
        drawRange(camera,scene,sun,material,0,bucketStart);
        fluid.draw(camera,scene,sun,material);
    }
    void drawBucket(ShaderProgram surfaceShader) {
        int count=used/STRIDE-bucketStart;if(count==0)return;
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true);
        Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        mesh.render(surfaceShader,GL20.GL_TRIANGLES,bucketStart,count);
    }
    private void drawRange(PerspectiveCamera camera,SceneState scene,Vector3 sun,OceanMaterial material,int first,int count) {
        if(count==0)return;
        shader.bind();material.capture(shader);
        shader.setUniformMatrix("u_projectionView",camera.combined);shader.setUniformMatrix("u_invProjectionView",camera.invProjectionView);
        shader.setUniformf("u_cameraPosition",camera.position);shader.setUniformf("u_sunDirection",sun);
        shader.setUniformf("u_time",scene.time);shader.setUniformf("u_storm",scene.storm);
        shader.setUniformf("u_lightning",scene.lightning);shader.setUniformf("u_dayProgress",scene.dayProgress);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        Gdx.gl.glEnable(GL20.GL_BLEND);Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA);
        mesh.render(shader,GL20.GL_TRIANGLES,first,count);
        Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDepthMask(true);
    }
    @Override public void dispose(){mesh.dispose();shader.dispose();fluid.dispose();}
}



