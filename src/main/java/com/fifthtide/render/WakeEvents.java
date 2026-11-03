package com.fifthtide.render;

/** Shared hull/fishing wake impulses and splash timing for both graphics backends. */
class WakeEvents {
    protected final float[] impulses=new float[32];
    protected boolean fishing,fishOnLine;
    protected float castFlight,spearKick,catchAmount,lastTime=Float.NaN;
    protected int impulseCount;
    final float[] splashes=new float[24];
    protected int splashCount;
    protected boolean pendingBucket;
    protected float bucketX,bucketZ;
    void bucketImpact(float x,float z) { pendingBucket=true;bucketX=x;bucketZ=z; }
    WakeEvents(){for(int i=2;i<splashes.length;i+=3)splashes[i]=-100;}
    private void impulse(float x,float z,float strength,float radius) {
        if(impulseCount==8)return;int i=impulseCount++*4;impulses[i]=x;impulses[i+1]=z;impulses[i+2]=strength;impulses[i+3]=radius;
    }
    boolean updateEvents(SceneState scene) {
        if(scene.time==lastTime)return false;lastTime=scene.time;
        java.util.Arrays.fill(impulses,0);impulseCount=0;
        if(pendingBucket) {impulse(bucketX,bucketZ,1.2f,.35f);pendingBucket=false;}
        if(scene.fishing) {
            if(scene.castFlight>=1&&(!fishing||castFlight<1))impulse(scene.baitX,scene.baitZ,3,.45f);
            if(scene.fishOnLine&&!fishOnLine)impulse(scene.baitX,scene.baitZ,4,.7f);
        }
        if(scene.spearKick>spearKick+.05f&&scene.sharks!=null&&!scene.sharks.isEmpty()) {
            SceneState.SharkVisual shark=scene.sharks.get(0);impulse(shark.x,shark.z,5,.8f);
        }
        if(scene.catchAmount>catchAmount+.05f)impulse(scene.baitX,scene.baitZ,4,.6f);
        for(int i=0;i<impulseCount;i++) {
            int s=(splashCount++%8)*3;splashes[s]=impulses[i*4];splashes[s+1]=impulses[i*4+1];splashes[s+2]=scene.time;
        }
        fishing=scene.fishing;fishOnLine=scene.fishOnLine;castFlight=scene.castFlight;spearKick=scene.spearKick;catchAmount=scene.catchAmount;
        return true;
    }
}
