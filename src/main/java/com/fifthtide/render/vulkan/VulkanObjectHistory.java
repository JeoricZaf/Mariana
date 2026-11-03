package com.fifthtide.render.vulkan;

import com.badlogic.gdx.math.Matrix4;
import java.util.*;

/** Stable-instance, submission-owned rigid pose history. Keys identify an instance AND its mesh part,
 * never a position in the draw list. Deformed vertex history is owned separately by the mesh. */
public final class VulkanObjectHistory {
    public record Input(Object key,Matrix4 current,boolean foreground) {
        public Input {Objects.requireNonNull(key,"Stable instance key");current=copy(current);}
        @Override public Matrix4 current(){return new Matrix4(current);}
    }
    public record Motion(Matrix4 current,Matrix4 previous,boolean foreground,boolean reset) {
        public Motion {current=copy(current);previous=copy(previous);}
        @Override public Matrix4 current(){return new Matrix4(current);}
        @Override public Matrix4 previous(){return new Matrix4(previous);}
    }
    public static final class Frame {
        private final long revision;
        private final Map<Object,Motion> motions;
        private Frame(long revision,Map<Object,Motion> motions){this.revision=revision;this.motions=Map.copyOf(motions);}
        public Motion motion(Object key){var result=motions.get(key);if(result==null)throw new IllegalArgumentException("Object not prepared: "+key);return result;}
        public int size(){return motions.size();}
    }
    private Frame prepared,committed;
    public Frame prepare(long revision,boolean reset,List<Input> inputs) {
        if(revision<0)throw new IllegalArgumentException("Invalid temporal revision");
        if(prepared!=null&&prepared.revision==revision)return prepared;
        if(committed!=null&&revision<=committed.revision||prepared!=null&&revision<prepared.revision)throw new IllegalArgumentException("Cannot revive old object history");
        Map<Object,Motion> result=new LinkedHashMap<>();
        for(var input:inputs) {
            Motion old=committed==null?null:committed.motions.get(input.key);
            boolean cut=reset||old==null||old.foreground!=input.foreground;
            if(result.put(input.key,new Motion(input.current,cut?input.current:old.current,input.foreground,cut))!=null)throw new IllegalArgumentException("Duplicate temporal instance key: "+input.key);
        }
        prepared=new Frame(revision,result);return prepared;
    }
    public boolean submitted(Frame frame) {
        if(frame!=null&&frame==committed)return false;
        if(frame==null||frame!=prepared)throw new IllegalStateException("Only latest object preparation can publish");
        committed=frame;return true;
    }
    private static Matrix4 copy(Matrix4 value) {
        Objects.requireNonNull(value,"Temporal transform");for(float component:value.val)if(!Float.isFinite(component))throw new IllegalArgumentException("Non-finite temporal transform");return new Matrix4(value);
    }
}
