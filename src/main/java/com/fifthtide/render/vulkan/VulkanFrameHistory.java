package com.fifthtide.render.vulkan;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;

/** CPU-only ownership of prepared versus successfully submitted temporal frames.
 * Preparing, skipping acquire/resize, or taking a second capture never publishes history.
 * The renderer calls submitted ONLY after vkQueueSubmit succeeds, not after presentation.
 */
public final class VulkanFrameHistory {
    private Frame prepared,committed;
    private long invalidation;
    /** Invalidation can be requested by HUD actions after preparation; retain that in-flight
     * candidate while ensuring the NEXT preparation resets, even if the old candidate submits. */
    public void invalidate(){invalidation++;}
    public Frame prepare(long revision,long epoch,float time,float delta,PerspectiveCamera camera,int rw,int rh,int ow,int oh,long generation) {
        if(revision<0||!Float.isFinite(time)||!Float.isFinite(delta)||delta<0||camera==null||rw<=0||rh<=0||ow<rw||oh<rh||!Float.isFinite(camera.near)||camera.near<=0||!Float.isFinite(camera.far)||camera.far<=camera.near||!Float.isFinite(camera.fieldOfView)||camera.fieldOfView<=0||camera.fieldOfView>=180)throw new IllegalArgumentException("Invalid temporal frame");
        for(float value:camera.combined.val)if(!Float.isFinite(value))throw new IllegalArgumentException("Non-finite temporal camera");
        for(float value:new float[]{camera.position.x,camera.position.y,camera.position.z,camera.direction.x,camera.direction.y,camera.direction.z})if(!Float.isFinite(value))throw new IllegalArgumentException("Non-finite temporal camera pose");
        if(prepared!=null&&revision==prepared.revision)return prepared;
        if(committed!=null&&revision<=committed.revision)throw new IllegalArgumentException("Temporal revisions must advance");
        if(prepared!=null&&revision<prepared.revision)throw new IllegalArgumentException("Cannot revive a dropped preparation");
        Frame p=committed;
        boolean reset=p==null||p.invalidation!=invalidation||p.epoch!=epoch||p.rw!=rw||p.rh!=rh||p.ow!=ow||p.oh!=oh||p.generation!=generation
            ||time<p.time||time-p.time>.25f||p.near!=camera.near||p.far!=camera.far||p.fov!=camera.fieldOfView||p.aspect!=camera.viewportWidth/camera.viewportHeight
            ||p.position.dst2(camera.position)>25||p.direction.dot(camera.direction)<.5f;
        prepared=new Frame(revision,epoch,time,reset||p==null?delta:Math.max(delta,time-p.time),camera,rw,rh,ow,oh,generation,invalidation,reset?0:p.index+1,reset,p);
        return prepared;
    }
    /** False means a repeated capture of an already submitted frame, not another history advance. */
    public boolean submitted(Frame frame) {
        if(frame!=null&&frame==committed)return false;
        if(frame==null||frame!=prepared)throw new IllegalStateException("Only the latest prepared frame can be submitted");
        committed=frame;return true;
    }
    public Frame committed(){return committed;}
    public static final class Frame {
        private final long revision,epoch,generation,invalidation;
        private final int rw,rh,ow,oh,index;
        private final float time,delta,near,far,fov,aspect;
        private final boolean reset;
        private final Matrix4 viewProjection,previousViewProjection;
        private final Vector3 position,direction;
        private Frame(long revision,long epoch,float time,float delta,PerspectiveCamera camera,int rw,int rh,int ow,int oh,long generation,long invalidation,int index,boolean reset,Frame previous) {
            this.revision=revision;this.epoch=epoch;this.time=time;this.delta=delta;this.rw=rw;this.rh=rh;this.ow=ow;this.oh=oh;this.generation=generation;this.invalidation=invalidation;this.index=index;this.reset=reset;
            near=camera.near;far=camera.far;fov=camera.fieldOfView;aspect=camera.viewportWidth/camera.viewportHeight;
            viewProjection=new Matrix4(camera.combined);previousViewProjection=new Matrix4(reset?viewProjection:previous.viewProjection);
            position=new Vector3(camera.position);direction=new Vector3(camera.direction);
        }
        public long revision(){return revision;}public int index(){return index;}public boolean reset(){return reset;}
        public float time(){return time;}public float delta(){return delta;}public float near(){return near;}public float far(){return far;}public float fovRadians(){return fov*((float)Math.PI/180);}
        public int renderWidth(){return rw;}public int renderHeight(){return rh;}public int outputWidth(){return ow;}public int outputHeight(){return oh;}
        public Matrix4 viewProjection(){return new Matrix4(viewProjection);}
        public Matrix4 previousViewProjection(){return new Matrix4(previousViewProjection);}
        public Vector3 position(){return new Vector3(position);}
        /** Jitter in render pixels, positive Y down. GL clip Y is flipped by the Vulkan shaders.
         * Never mutate the camera used for aiming, physics, visibility or developer diagnostics. */
        public Matrix4 jittered(float x,float y) {
            if(!Float.isFinite(x)||!Float.isFinite(y))throw new IllegalArgumentException("Non-finite jitter");
            var result=new Matrix4(viewProjection);float dx=2*x/rw,dy=-2*y/rh;
            for(int col=0;col<4;col++){int o=col*4;result.val[o]+=dx*viewProjection.val[o+3];result.val[o+1]+=dy*viewProjection.val[o+3];}
            return result;
        }
    }
}
