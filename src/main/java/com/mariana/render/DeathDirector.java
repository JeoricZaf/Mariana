package com.mariana.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.BoatDeck;
import com.mariana.model.GameSession.FailureCause;

/** Presentation of a completed failure. The campaign model has already stopped. */
public final class DeathDirector {
    private FailureCause cause;
    private float elapsed, initialRoll;
    private final Vector3 localEye=new Vector3(), localDirection=new Vector3(), localUp=new Vector3();
    private final Vector3 right=new Vector3(), target=new Vector3();

    public void reset() {cause=null;elapsed=0f;}
    public boolean started() {return cause!=null;}
    public FailureCause cause() {return cause;}
    public float elapsed() {return elapsed;}
    public float duration() {return cause==FailureCause.SHARK?3f:4.5f;}
    public boolean active() {return started()&&elapsed<duration();}
    public void advance(float dt) {if(dt>0f)elapsed=Math.min(duration(),elapsed+dt);}

    public void start(FailureCause cause,PerspectiveCamera camera,float tilt) {
        this.cause=cause;elapsed=0f;initialRoll=-tilt*90f;
        localEye.set(camera.position);localDirection.set(camera.direction);localUp.set(camera.up);
        right.set(camera.direction).crs(camera.up).nor();
    }

    public float blackout() {
        return switch(cause) {
            case SHARK -> ease(elapsed/.35f);
            case HEATSTROKE -> ease((elapsed-2f)/1.8f);
            default -> 0f;
        };
    }
    public float blood() {
        return cause==FailureCause.SHARK?ease((elapsed-.65f)/.35f)*(1f-ease((elapsed-2.2f)/.8f)):0f;
    }

    public void frame(PerspectiveCamera camera,SceneState scene) {
        scene.deathPose=true;scene.deathSink=0f;scene.deathRoll=initialRoll;
        scene.balanceSide=0;scene.counterbalanceLean=0;scene.braceAmount=0;scene.bailing=false;
        scene.waveImpact=0;scene.rodVisible=false;scene.fishing=false;scene.fishOnLine=false;
        scene.catchAmount=0;scene.workAmount=0;
        scene.cinematic=true;scene.deckCamera=true;
        camera.position.set(localEye);camera.direction.set(localDirection);camera.up.set(localUp);
        if(cause==FailureCause.HEATSTROKE) {
            float fall=ease((elapsed-.35f)/1.5f);
            camera.position.y=MathUtils.lerp(localEye.y,BoatDeck.FLOOR_Y+.20f,fall);
            target.set(localDirection.x*.1f,1f,localDirection.z*.1f).nor();
            camera.direction.set(localDirection).lerp(target,ease(elapsed/1.8f)).nor();
            camera.up.set(right).crs(camera.direction).nor();
            camera.up.rotate(camera.direction,MathUtils.sin(elapsed*8f)*12f*(1f-fall));
        } else {
            if(cause==FailureCause.WAVE) {
                scene.steadyCamera=false;
                float side=initialRoll==0f?-1f:Math.signum(initialRoll);
                scene.deathRoll=MathUtils.lerp(initialRoll,side*90f,ease(elapsed/2.8f));
            } else if(cause==FailureCause.FLOODING||cause==FailureCause.HULL) {
                scene.steadyCamera=false;
                scene.deathSink=3.6f*ease((elapsed-.6f)/3.5f);
                scene.deathRoll=MathUtils.lerp(initialRoll,-12f,ease(elapsed/2.5f));
            }
        }
        camera.update();
    }

    private static float ease(float value) {
        float t=MathUtils.clamp(value,0,1);return t*t*(3f-2*t);
    }
}
