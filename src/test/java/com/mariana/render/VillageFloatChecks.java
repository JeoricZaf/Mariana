package com.mariana.render;

import com.badlogic.gdx.math.Matrix4;

/** Moored village boats: a calm sea leaves them put, a raised sea lifts them without tilt. */
public final class VillageFloatChecks {
    public static void verify() {
        Matrix4 base=new Matrix4().setToTranslation(20,-.3f,-6).rotate(0,1,0,37);
        Matrix4 out=VillageScene.afloat(base,21,-5,3,2,(x,z)->0,new Matrix4());
        same(base,out,"flat sea");
        out=VillageScene.afloat(base,21,-5,3,2,(x,z)->.4f,new Matrix4());
        same(new Matrix4().setToTranslation(0,.4f,0).mul(base),out,"raised sea");
        out=VillageScene.afloat(base,21,-5,3,2,(x,z)->x*.5f,new Matrix4());
        if(out.val[Matrix4.M10]<=base.val[Matrix4.M10])throw new AssertionError("east-high sea must tilt +X upward");
    }
    private static void same(Matrix4 a,Matrix4 b,String what) {
        for(int i=0;i<16;i++)if(Math.abs(a.val[i]-b.val[i])>1e-5f)throw new AssertionError(what+" moved boat at "+i);
    }
}
