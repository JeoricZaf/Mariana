package com.fifthtide.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.*;
import com.fifthtide.model.*;

/** CPU-only boat/camera/aim math. Surface providers must supply the actual rendered sea. */
public final class BoatPresentation {
    @FunctionalInterface public interface Surface {float height(float x,float z,float time);}
    @FunctionalInterface public interface Obstruction {boolean blocked(Vector3 from,Vector3 to);}
    public final Matrix4 boatTransform=new Matrix4();
    public final PerspectiveCamera camera=new PerspectiveCamera();
    private boolean steadyView;
    public void update(PerspectiveCamera source,SceneState state,float left,float right,float stern,float bow,float heel){
        float heave=(left+right+stern+bow)*.25f+.13f;
        float roll=MathUtils.clamp(MathUtils.atan2(right-left,8)*MathUtils.radiansToDegrees,-10,10);
        float pitch=MathUtils.clamp(-MathUtils.atan2(stern-bow,13)*MathUtils.radiansToDegrees,-6,6);
        float motion=state.steadyCamera&&!state.cinematic?0:1;
        boatTransform.idt().translate(0,BoatDeck.DRAFT+heave*motion,0)
            .rotate(Vector3.Z,MathUtils.clamp(roll*motion*(state.balanceSide!=0?0:1-Math.abs(state.boatTilt))+heel,-WaveHazard.CAPSIZE_DEGREES,WaveHazard.CAPSIZE_DEGREES)).rotate(Vector3.X,pitch*motion);
        updateCamera(source,state);
    }
    /** Authored-draft preview, explicitly without a sea provider; not a water approximation. */
    public void atDraft(PerspectiveCamera source,SceneState state){boatTransform.idt().translate(0,BoatDeck.DRAFT,0);updateCamera(source,state);}
    private void updateCamera(PerspectiveCamera source,SceneState state){
        camera.fieldOfView=source.fieldOfView;camera.viewportWidth=source.viewportWidth;camera.viewportHeight=source.viewportHeight;camera.near=source.near;camera.far=source.far;
        camera.position.set(source.position);camera.direction.set(source.direction);camera.up.set(source.up);steadyView=state.steadyCamera;
        if(!state.cinematic){worldEye(source,camera.position);worldViewDirection(source,camera.direction);if(!steadyView)camera.up.rot(boatTransform).nor();}camera.update();
    }
    public Vector3 worldEye(PerspectiveCamera source,Vector3 out){if(!steadyView)return out.set(source.position).mul(boatTransform);out.set(source.position.x,BoatDeck.FLOOR_Y,source.position.z).mul(boatTransform);return out.add(0,source.position.y-BoatDeck.FLOOR_Y,0);}
    public Vector3 worldViewDirection(PerspectiveCamera source,Vector3 out){out.set(source.direction);return steadyView?out:out.rot(boatTransform).nor();}
    public void aimAtWater(PerspectiveCamera source,float x,float z,float above,float time,Surface surface,Vector3 out){worldEye(source,out);out.scl(-1).add(x,surface.height(x,z,time)+above,z).nor();}
    public Vector3 castEnd(PerspectiveCamera source,float time,Surface surface){Vector3 eye=worldEye(source,new Vector3()),view=worldViewDirection(source,new Vector3());if(view.y>=-.035f)return null;Vector3 end=new Vector3();for(float t=.2f;t<=65;t+=.2f){end.set(eye).mulAdd(view,t);if(end.y<=surface.height(end.x,end.z,time))return end;}return null;}
}
