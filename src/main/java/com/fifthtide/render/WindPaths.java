package com.fifthtide.render;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import java.util.List;
import java.util.ArrayList;
import java.util.function.ToDoubleFunction;

/** Streamlines rebuilt against this frame's submitted geometry; no stale tails inside moving props. */
final class WindPaths {
    static final float RADIUS=.11f, STEP=.6f;
    final Vector3[] curve=new Vector3[128];
    private final Vector3[] scratch=new Vector3[128];
    WindPaths() { for(int i=0;i<curve.length;i++){curve[i]=new Vector3();scratch[i]=new Vector3();} }
    private final List<WeatherSurfaces.Placed> nearby=new ArrayList<>();
    private final Vector3 direction=new Vector3(), desired=new Vector3(), target=new Vector3();
    private final Vector3 avoidance=new Vector3();
    private final Vector3 normal=new Vector3(), tangent=new Vector3(), bias=new Vector3(), flow=new Vector3();

    int build(Vector3[] points, List<WeatherSurfaces.Placed> obstacles, BoundingBox boat,
              Vector3 source, float distance, float time, float seed, ToDoubleFunction<Vector3> sea) {
        return build(points,new WeatherSurfaces.Index(obstacles),boat,source,distance,time,seed,sea);
    }

    int build(Vector3[] points, WeatherSurfaces.Index obstacles, BoundingBox boat,
              Vector3 source, float distance, float time, float seed, ToDoubleFunction<Vector3> sea) {
        points[0].set(source);
        direction.set(1,0,0);
        bias.set(0,.6f+seed,MathUtils.sin(seed*37f)).nor();
        int count=1;
        avoidance.setZero();
        for (float travelled=0;travelled<distance && count<points.length;travelled+=STEP) {
            Vector3 point=points[count-1];
            flow.set(1,MathUtils.sin(point.x*.23f+time*.35f+seed*17)*.07f,
                    MathUtils.sin(point.x*.17f+point.z*.09f+time*.28f+seed*29)*.16f).nor();
            desired.set(flow);
            // Sample the slowly varying field every 1.2 m; every actual step still has an exact sphere sweep.
            if ((count-1)%2==0) {
                avoidance.setZero();
                nearby.clear();obstacles.nearby(point,2.6f,nearby);
                for (WeatherSurfaces.Placed obstacle:nearby) {
                    float distanceToSurface=obstacle.nearest(point,2.6f,normal);
                    if (distanceToSurface>=2.6f) continue;
                    float weight=1-distanceToSurface/2.6f; weight*=weight;
                    tangent.set(bias).mulAdd(normal,-bias.dot(normal)).nor();
                    float approaching=Math.max(.15f,-flow.dot(normal));
                    avoidance.mulAdd(normal,weight*3.8f*approaching).mulAdd(tangent,weight*1.4f*approaching);
                }
            }
            desired.add(avoidance);
            desired.nor();
            boundary(point,boat,sea,normal);
            if (!normal.isZero()) desired.mulAdd(normal,2).nor();
            direction.lerp(desired,.34f).nor();
            float step=Math.min(STEP,distance-travelled);
            target.set(point).mulAdd(direction,step);
            // A swept final check prevents a sharp corner or thin fitting defeating the look-ahead.
            for (int attempt=0;attempt<8;attempt++) {
                float contact=obstacles.hit(point,target,RADIUS,normal);
                if (contact<0) break;
                tangent.set(direction).mulAdd(normal,-direction.dot(normal));
                if (tangent.len2()<.01f) tangent.set(bias).mulAdd(normal,-bias.dot(normal));
                direction.set(tangent.nor()).mulAdd(normal,.7f).nor();
                target.set(point).mulAdd(direction,step);
            }
            if (obstacles.hit(point,target,RADIUS,null)>=0) {
                assert false : "Wind contour failed to route past a physical surface";
                break;
            }
            if (!inside(target,boat,sea)) break;
            points[count++].set(target);
        }
        return count;
    }

    /** Round only the visible stroke, then recheck every curved segment at the full rendered width. */
    int curve(Vector3[] path,int points,float head,float length,WeatherSurfaces.Index obstacles) {
        for(float amount=.25f;amount>=.03125f;amount*=.5f) {
            int count=slice(path,points,head,length);
            if(count<2)return count;
            for(int pass=0;pass<2;pass++) {
                Vector3[] from=pass==0?curve:scratch,to=pass==0?scratch:curve;
                to[0].set(from[0]);int out=1;
                for(int i=1;i<count;i++) {
                    to[out++].set(from[i-1]).lerp(from[i],amount);
                    to[out++].set(from[i-1]).lerp(from[i],1-amount);
                }
                to[out++].set(from[count-1]);count=out;
            }
            boolean clear=true;
            for(int i=1;i<count;i++)if(obstacles.hit(curve[i-1],curve[i],.095f,null)>=0){clear=false;break;}
            if(clear)return count;
        }
        assert false : "Wind curve could not retain surface clearance";
        return slice(path,points,head,length);
    }

    private int slice(Vector3[] path,int points,float head,float length) {
        int count=0;
        for(int j=1;j<points;j++) {
            float from=Math.max(head,(j-1)*STEP),to=Math.min(head+length,j*STEP);
            if(to<=from)continue;
            if(count==0)curve[count++].set(path[j-1]).lerp(path[j],(from-(j-1)*STEP)/STEP);
            curve[count++].set(path[j-1]).lerp(path[j],(to-(j-1)*STEP)/STEP);
        }
        return count;
    }

    private void boundary(Vector3 point, BoundingBox boat, ToDoubleFunction<Vector3> sea, Vector3 result) {
        result.setZero();
        float x=MathUtils.clamp(point.x,boat.min.x,boat.max.x);
        float y=MathUtils.clamp(point.y,boat.min.y,boat.max.y);
        float z=MathUtils.clamp(point.z,boat.min.z,boat.max.z);
        target.set(x,y,z).sub(point);
        if (target.len2()>13.8f*13.8f) result.add(target.nor());
        if (point.y<sea.applyAsDouble(point)+.65f) result.y+=1;
    }

    static boolean inside(Vector3 point, BoundingBox boat, ToDoubleFunction<Vector3> sea) {
        float dx=point.x-MathUtils.clamp(point.x,boat.min.x,boat.max.x);
        float dy=point.y-MathUtils.clamp(point.y,boat.min.y,boat.max.y);
        float dz=point.z-MathUtils.clamp(point.z,boat.min.z,boat.max.z);
        return dx*dx+dy*dy+dz*dz<=(15-RADIUS)*(15-RADIUS)
                && point.y>=boat.min.y+RADIUS && point.y>=sea.applyAsDouble(point)+.25f;
    }
}
