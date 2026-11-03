package com.fifthtide.render.vulkan;

import com.badlogic.gdx.math.Matrix4;
import java.util.List;

/** CPU-only stable-instance motion history; reordered/retired objects must never borrow another pose. */
public final class VulkanObjectHistoryChecks {
    public static void main(String[] args){verify();}
    public static void verify() {
        var history=new VulkanObjectHistory();
        var a=new Matrix4().translate(1,0,0);var b=new Matrix4().translate(2,0,0);
        var first=history.prepare(1,true,List.of(new VulkanObjectHistory.Input("fish:1",a,false),new VulkanObjectHistory.Input("fish:2",b,false)));
        if(!first.motion("fish:1").reset())throw new AssertionError("New object reuses history");history.submitted(first);
        a.translate(4,0,0);b.translate(7,0,0);
        var second=history.prepare(2,false,List.of(new VulkanObjectHistory.Input("fish:2",b,false),new VulkanObjectHistory.Input("fish:1",a,false)));
        near(second.motion("fish:1").previous().val[12],1);near(second.motion("fish:2").previous().val[12],2);
        var m=second.motion("fish:1").current();m.idt();near(second.motion("fish:1").current().val[12],5);
        var dropped=history.prepare(3,false,List.of(new VulkanObjectHistory.Input("fish:1",new Matrix4().translate(99,0,0),false)));
        var next=history.prepare(4,false,List.of(new VulkanObjectHistory.Input("fish:1",a,false)));
        near(next.motion("fish:1").previous().val[12],1);
        try{history.submitted(dropped);throw new AssertionError("Dropped object poses published");}catch(IllegalStateException expected){}
        history.submitted(next);
        var retired=history.prepare(5,false,List.of());history.submitted(retired);
        var respawn=history.prepare(6,false,List.of(new VulkanObjectHistory.Input("fish:1",a,false)));
        if(!respawn.motion("fish:1").reset())throw new AssertionError("Retired instance retains pose");history.submitted(respawn);
        var layer=history.prepare(7,false,List.of(new VulkanObjectHistory.Input("fish:1",a,true)));
        if(!layer.motion("fish:1").reset())throw new AssertionError("World/held layer switch retains pose");history.submitted(layer);
        if(history.submitted(layer))throw new AssertionError("Frozen pose advanced");
        try{history.prepare(8,false,List.of(new VulkanObjectHistory.Input("same",a,false),new VulkanObjectHistory.Input("same",b,false)));throw new AssertionError("Duplicate instance keys accepted");}catch(IllegalArgumentException expected){}
        System.out.println("PASS CPU stable instance motion: reorder, immutable snapshots, dropped/frozen submission, retirement and foreground transitions");
    }
    private static void near(float actual,float expected){if(Math.abs(actual-expected)>.00001f)throw new AssertionError(actual+" != "+expected);}
}
