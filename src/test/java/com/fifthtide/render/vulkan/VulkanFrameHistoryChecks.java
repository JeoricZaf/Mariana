package com.fifthtide.render.vulkan;

import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.utils.GdxNativesLoader;
import java.util.Arrays;

/** CPU-only temporal ownership. No Vulkan instance, window, provider or graphics workload. */
public final class VulkanFrameHistoryChecks {
    public static void main(String[] args){verify();}
    public static void verify() {
        GdxNativesLoader.load();
        var camera=new PerspectiveCamera(67,256,192);camera.near=.08f;camera.far=600;camera.position.set(0,2,4);camera.lookAt(0,1,0);camera.update();
        var history=new VulkanFrameHistory();
        var first=history.prepare(1,0,2,1/60f,camera,256,192,384,288,1);
        if(!first.reset()||first.index()!=0)throw new AssertionError("First frame must reset");
        history.submitted(first);
        var frozen=history.prepare(1,0,2,1/60f,camera,256,192,384,288,1);
        if(first!=frozen||history.submitted(first))throw new AssertionError("Repeated capture advanced temporal ownership");
        Matrix4 original=new Matrix4(camera.combined);
        camera.position.x+=.1f;camera.update();
        var dropped=history.prepare(2,0,2.016f,1/60f,camera,256,192,384,288,1);
        camera.position.x+=.1f;camera.update();
        var next=history.prepare(3,0,2.032f,1/60f,camera,256,192,384,288,1);
        equal(next.previousViewProjection(),original,"Dropped frame became history");
        if(next.reset()||next.index()!=1)throw new AssertionError("Continuous frame unexpectedly reset");
        try{history.submitted(dropped);throw new AssertionError("Superseded preparation published");}catch(IllegalStateException expected){}
        Matrix4 copy=next.viewProjection();copy.idt();equal(next.viewProjection(),camera.combined,"Mutable camera snapshot");
        Matrix4 before=new Matrix4(camera.combined),jittered=next.jittered(.25f,-.375f);
        equal(camera.combined,before,"Gameplay camera jittered");
        Vector3 p=new Vector3(0,1,-3),a=new Vector3(p).prj(before),b=new Vector3(p).prj(jittered);
        near((b.x-a.x)*256/2,.25f,"Jitter X pixels");near(-(b.y-a.y)*192/2,-.375f,"Jitter Y pixels");
        history.submitted(next);
        if(!history.prepare(4,1,2.048f,1/60f,camera,256,192,384,288,1).reset())throw new AssertionError("Load/retry epoch retained history");
        history.submitted(history.prepare(4,1,2.048f,1/60f,camera,256,192,384,288,1));
        if(!history.prepare(5,1,2.064f,1/60f,camera,192,144,384,288,1).reset())throw new AssertionError("Scale retained history");
        history.submitted(history.prepare(5,1,2.064f,1/60f,camera,192,144,384,288,1));
        if(!history.prepare(6,1,2.08f,1/60f,camera,192,144,384,288,2).reset())throw new AssertionError("Recreated targets retained history");
        history.submitted(history.prepare(6,1,2.08f,1/60f,camera,192,144,384,288,2));
        if(!history.prepare(7,1,1,1/60f,camera,192,144,384,288,2).reset())throw new AssertionError("Time rewind retained history");
        history.submitted(history.prepare(7,1,1,1/60f,camera,192,144,384,288,2));
        if(!history.prepare(8,1,2,.05f,camera,192,144,384,288,2).reset())throw new AssertionError("Time jump retained history");
        history.submitted(history.prepare(8,1,2,.05f,camera,192,144,384,288,2));
        camera.position.add(30,0,0);camera.update();
        var cut=history.prepare(9,1,2.016f,1/60f,camera,192,144,384,288,2);
        if(!cut.reset())throw new AssertionError("Camera cut retained history");
        equal(cut.previousViewProjection(),cut.viewProjection(),"Camera-cut previous projection");history.submitted(cut);
        history.invalidate();var pendingReset=history.prepare(10,1,2.032f,1/60f,camera,192,144,384,288,2);if(!pendingReset.reset())throw new AssertionError("Explicit invalidation ignored");
        // HUD actions can request load/retry AFTER world preparation but BEFORE platform.present.
        history.invalidate();history.submitted(pendingReset);
        if(!history.prepare(11,1,2.048f,1/60f,camera,192,144,384,288,2).reset())throw new AssertionError("Mid-frame reset request was consumed by old submission");
        for(float bad:new float[]{Float.NaN,Float.POSITIVE_INFINITY,-1})try{history.prepare(12,1,2,bad,camera,192,144,384,288,2);throw new AssertionError("Bad temporal delta accepted");}catch(IllegalArgumentException expected){}
        System.out.println("PASS CPU temporal submission ownership, dropped/frozen frames, immutable cameras, pixel jitter, epoch/scale/target/time/camera-cut resets");
    }
    private static void equal(Matrix4 a,Matrix4 b,String message){if(!Arrays.equals(a.val,b.val))throw new AssertionError(message);}
    private static void near(float a,float b,String message){if(Math.abs(a-b)>.0001f)throw new AssertionError(message+": "+a+" != "+b);}
}
