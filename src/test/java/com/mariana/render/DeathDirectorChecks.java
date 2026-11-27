package com.mariana.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.GdxNativesLoader;
import com.mariana.model.BoatDeck;
import com.mariana.model.GameSession.FailureCause;

public final class DeathDirectorChecks {
    private static void check(boolean value,String message) {if(!value)throw new AssertionError(message);}
    public static void verify() {
        GdxNativesLoader.load();
        for(FailureCause cause:FailureCause.values()) {
            PerspectiveCamera camera=new PerspectiveCamera(75,960,540);
            camera.position.set(0,BoatDeck.EYE_Y,.4f);camera.lookAt(0,1,-5);camera.update();
            DeathDirector director=new DeathDirector();SceneState scene=new SceneState();
            director.start(cause,camera,new Vector3(0,1.6f,.4f),.25f);
            check(director.active(),"Death sequence owns the failure until complete");
            director.advance(1f);director.frame(camera,scene);
            check(Float.isFinite(camera.combined.det()),"Death camera matrix stays finite");
            if(cause==FailureCause.SHARK)check(director.blackout()==1&&director.blood()>.99f,"Shark cuts to black then a red splatter");
            director.advance(10f);director.frame(camera,scene);
            check(!director.active()&&scene.deathPose&&!scene.rodVisible,"Sequence finishes with a held pose and hidden tools");
            switch(cause) {
                case FLOODING,HULL -> check(scene.deathSink>3f&&camera.position.y>6,"Sinking pulls the camera outside and lowers the hull underwater");
                case WAVE -> check(Math.abs(scene.deathRoll)==90&&scene.deathSink==0,"Capsize leaves the hull on its side at the surface");
                case HEATSTROKE -> check(!scene.cinematic&&camera.position.y<BoatDeck.FLOOR_Y+.25f
                    &&camera.direction.y>.98f&&director.blackout()==1,"Heatstroke collapses on the deck facing upward before blackout");
                case SHARK -> check(director.blackout()==1,"Shark blackout holds until the failure menu");
            }
            director.reset();check(!director.started()&&!director.active(),"Retry resets death animation");
        }
    }
}
