package com.mariana.render;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.utils.AnimationController;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

final class Viewmodel {
    private final ModelInstance motion;
    private final AnimationController animation;
    private final Matrix4 cameraFrame=new Matrix4();
    private final Vector3 target=new Vector3();
    private final Vector3 repairTarget=new Vector3(),contactPoint=new Vector3(),reach=new Vector3();
    private final Matrix4 inverseGrip=new Matrix4();
    private final Vector3 gravity=new Vector3();
    private String tool="ROD",pending="ROD",clip="";
    private float lower,castTime=10,lastCast,phase,bucketAngle,bucketSpeed,step,obstruction;
    private boolean switching;
    private boolean repairing;

    Viewmodel(ModelInstance motion) {this.motion=motion;animation=new AnimationController(motion);}
    String tool() {return tool;}
    float phase() {return phase;}

    void update(PerspectiveCamera camera,SceneState state,float dt,float bucketPhase,Matrix4 boat) {
        dt=MathUtils.clamp(dt,0,.1f);
        step=dt;
        pending=state.equippedTool;
        if(!pending.equals(tool))switching=true;
        else if(switching)switching=false;
        if(switching) {
            lower=Math.min(1,lower+dt/.12f);
            if(lower==1){tool=pending;switching=false;clip="";castTime=10;}
        } else lower=Math.max(0,lower-dt/.18f);
        if(state.castKick>lastCast+.2f)castTime=0;
        lastCast=state.castKick;castTime+=dt;
        String action="idle";
        if(tool.equals("ROD"))action=state.charging?"charge":castTime<.55f?"cast":state.reeling?"reel":"idle";
        else if(tool.equals("HAMMER")&&(state.workAmount>0||state.swingKick>0))action="work";
        else if(tool.equals("BUCKET")&&(state.bailing&&state.flood>0||state.swingKick>0))action="bail";
        else if(tool.equals("SPEAR")&&state.spearKick>0)action="thrust";
        String next=tool.toLowerCase()+"-"+action;
        if(!next.equals(clip)) {
            animation.animate(next,-1,1,null,.12f);clip=next;
        }
        animation.update(dt);
        if(action.equals("bail"))animation.current.time=(state.bailing&&state.flood>0?bucketPhase:1-state.swingKick)*animation.current.duration;
        if(action.equals("work")&&state.workAmount==0)animation.current.time=(1-state.swingKick)*animation.current.duration;
        if(action.equals("charge"))animation.current.time=MathUtils.clamp(state.castCharge,0,.999f)*animation.current.duration;
        if(action.equals("thrust"))animation.current.time=(1-MathUtils.clamp(state.spearKick,0,1))*animation.current.duration;
        animation.update(0);
        phase=animation.current.time/animation.current.duration;
        cameraFrame.set(camera.view).inv();
        cameraFrame.translate(0,-lower*.85f+state.cameraBob*.3f,lower*.12f);
        if(tool.equals("ROD"))cameraFrame.rotate(Vector3.X,state.lineTension*8f);
        if(tool.equals("HAMMER")&&state.workAmount>0&&state.toolTarget) {
            target.set(state.toolTargetX,state.toolTargetY,state.toolTargetZ).mul(boat).mul(camera.view);
            // Aim the striking face at the repair region; keep the item within reach.
            float contact=Math.max(0,1-Math.abs(phase-.54f)/.12f);
            cameraFrame.rotate(Vector3.Y,MathUtils.clamp(-target.x*12,-18,18)*contact);
            cameraFrame.translate(0,-Math.min(.25f,Math.max(0,-target.y-.35f))*contact,-.12f*contact);
        }
        motion.transform.set(cameraFrame);
        repairing=tool.equals("HAMMER")&&state.workAmount>0&&state.toolTarget;
        if(repairing)repairTarget.set(state.toolTargetX,state.toolTargetY,state.toolTargetZ).mul(boat);
    }

    void obstruction(float hit) {
        float target=hit>=0?1:0;
        obstruction=MathUtils.lerp(obstruction,target,1-(float)Math.exp(-step*14));
        motion.transform.translate(0,-obstruction*.14f,obstruction*.08f).rotate(Vector3.X,-obstruction*18);
    }

    void place(ModelInstance object) {
        object.transform.set(motion.transform).mul(motion.getNode("tool-anchor").globalTransform)
                .mul(inverseGrip.set(object.getNode("grip").globalTransform).inv());
        var impact=object.getNode("impact");
        if(impact!=null&&repairing) {
            contactPoint.setZero().mul(impact.globalTransform).mul(object.transform);
            float contact=MathUtils.clamp(Math.min((phase-.38f)/.14f,(.73f-phase)/.15f),0,1);
            reach.set(repairTarget).sub(contactPoint).limit(1.1f).scl(contact);
            motion.transform.trn(reach);object.transform.trn(reach);
        }
        var body=object.getNode("body");
        if(body!=null) {
            float pour=clip.equals("bucket-bail")?MathUtils.sin(MathUtils.clamp((phase-.48f)/.38f,0,1)*MathUtils.PI):0;
            gravity.set(0,-1,0).rot(inverseGrip.set(object.transform).inv());
            float hang=MathUtils.clamp(MathUtils.atan2(-gravity.z,-gravity.y)*MathUtils.radiansToDegrees,-60,60);
            float desired=hang*(1-pour)-68*pour;
            // Damped suspension at the bail ears, independent of camera motion.
            int steps=Math.max(1,(int)Math.ceil(step/.01f));float h=step/steps;
            for(int i=0;i<steps;i++){bucketSpeed+=((desired-bucketAngle)*100-bucketSpeed*16)*h;bucketAngle+=bucketSpeed*h;}
            body.rotation.set(Vector3.X,bucketAngle);body.isAnimated=false;
        }
        var crank=object.getNode("crank");
        if(crank!=null) {crank.rotation.set(Vector3.X,clip.equals("rod-reel")?phase*360:0);crank.isAnimated=false;}
        object.calculateTransforms();
    }
}
