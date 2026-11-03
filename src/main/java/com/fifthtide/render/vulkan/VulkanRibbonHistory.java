package com.fifthtide.render.vulkan;

import java.util.*;

/** Immutable submission-owned positions for CPU-generated six-vertex transparent ribbons.
 * Stable keys include a particle lifetime; compacted draw slots are never identities.
 * The prepared interleaved stream is copied into fence-owned native vertex storage.
 */
public final class VulkanRibbonHistory {
    public static final class Frame {
        private final long revision;
        private final Map<Object,float[]> positions;
        private final float[] packed;
        private Frame(long revision,Map<Object,float[]> positions,float[] packed){this.revision=revision;this.positions=positions;this.packed=packed;}
        public float[] packed(){return packed.clone();}
        public int ribbons(){return positions.size();}
    }
    private Frame prepared,committed;
    public Frame prepare(long revision,boolean reset,long[] identities,float[] vertices,int ribbons) {
        Object[] keys=new Object[identities.length];for(int i=0;i<keys.length;i++)keys[i]=identities[i];
        return prepare(revision,reset,keys,vertices,ribbons);
    }
    public Frame prepare(long revision,boolean reset,Object[] identities,float[] vertices,int ribbons) {
        if(revision<0||ribbons<0||ribbons>identities.length||ribbons>vertices.length/42)throw new IllegalArgumentException("Invalid ribbon input");
        if(prepared!=null&&revision==prepared.revision)return prepared;
        if(prepared!=null&&revision<prepared.revision||committed!=null&&revision<=committed.revision)throw new IllegalArgumentException("Cannot revive old ribbon history");
        var positions=new HashMap<Object,float[]>();float[] stream=new float[Math.multiplyExact(ribbons,72)];
        for(int r=0;r<ribbons;r++) {
            float[] current=Arrays.copyOfRange(vertices,r*42,(r+1)*42);
            for(float f:current)if(!Float.isFinite(f))throw new IllegalArgumentException("Non-finite ribbon vertex");
            if(identities[r]==null||positions.put(identities[r],current)!=null)throw new IllegalArgumentException("Missing/duplicate ribbon lifetime");
            float[] old=reset||committed==null?null:committed.positions.get(identities[r]);
            for(int v=0;v<6;v++) {
                int src=v*7,dst=(r*6+v)*12;
                for(int axis=0;axis<3;axis++){stream[dst+axis]=current[src+axis];stream[dst+3+axis]=old==null?current[src+axis]:old[src+axis];}
                stream[dst+8]=old==null?0:1;stream[dst+11]=Math.max(0,Math.min(1,current[src+6]));
            }
        }
        prepared=new Frame(revision,positions,stream);return prepared;
    }
    public boolean submitted(Frame frame) {
        if(frame!=null&&frame==committed)return false;
        if(frame==null||frame!=prepared)throw new IllegalStateException("Only latest ribbon preparation can publish");
        committed=frame;return true;
    }
}
