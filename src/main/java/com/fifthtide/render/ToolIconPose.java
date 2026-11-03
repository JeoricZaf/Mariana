package com.fifthtide.render;

import com.badlogic.gdx.math.*;
import com.badlogic.gdx.math.collision.BoundingBox;

/** Shared framing and clothing exclusion for the original one-time tool photographs. */
public final class ToolIconPose {
    private ToolIconPose(){}
    public static boolean visible(String material) {
        return !(material.contains("sleeve")||material.contains("hand")||material.contains("glove")||material.contains("jacket"));
    }
    public static Matrix4 rotation(int index) {
        return index<3||index==5?new Matrix4().rotate(Vector3.Z,-32).rotate(Vector3.X,70)
            :new Matrix4().rotate(Vector3.Z,-18).rotate(Vector3.X,15).rotate(Vector3.Y,-25);
    }
    public static Matrix4 transform(Matrix4 rotation,BoundingBox bounds) {
        Vector3 center=bounds.getCenter(new Vector3()),dimensions=bounds.getDimensions(new Vector3());
        float extent=Math.max(dimensions.x,Math.max(dimensions.y,dimensions.z));
        if(!Float.isFinite(extent)||extent<=0)throw new IllegalStateException("Empty tool thumbnail");
        float scale=2/extent;
        return new Matrix4().setToScaling(scale,scale,scale).mul(rotation).trn(center.scl(-scale));
    }
    public static int index(int tool,int rodLevel){return tool==0?Math.max(0,Math.min(2,rodLevel)):tool+2;}
}
