package com.fifthtide.render.vulkan;

import java.lang.reflect.*;
import java.util.Arrays;

/** CPU-only behavior checks; no native device or window. Reflection makes missing feature RED explicit. */
public final class VulkanRibbonHistoryChecks {
    public static void main(String[] args)throws Exception {verify();}
    public static void verify()throws Exception {
        Class<?> type;
        try{type=Class.forName("com.fifthtide.render.vulkan.VulkanRibbonHistory");}
        catch(ClassNotFoundException e){throw new AssertionError("Transparent ribbons have no submission-owned deformation history",e);}
        Object history=type.getConstructor().newInstance();
        Method prepare=type.getMethod("prepare",long.class,boolean.class,long[].class,float[].class,int.class);
        Class<?> frame=Class.forName(type.getName()+"$Frame");Method publish=type.getMethod("submitted",frame),packed=frame.getMethod("packed");
        float[] input=geometry(1,2);
        Object a=prepare.invoke(history,1L,true,new long[]{11,22},input,2);
        float[] first=(float[])packed.invoke(a);near(first[3],1);near(first[8],0);near(first[11],.2f);
        input[0]=99;first[0]=99;near(((float[])packed.invoke(a))[0],1);
        if(!(boolean)publish.invoke(history,a)||(boolean)publish.invoke(history,a))throw new AssertionError("Repeated submission advanced ribbon history");
        Object dropped=prepare.invoke(history,2L,false,new long[]{11,22},geometry(50,60),2);
        Object b=prepare.invoke(history,3L,false,new long[]{22,11},geometry(4,3),2);
        float[] next=(float[])packed.invoke(b);near(next[3],2);near(next[6*12+3],1);near(next[8],1);
        if(prepare.invoke(history,3L,false,new long[]{99},geometry(90),1)!=b)throw new AssertionError("Frozen preparation was replaced");
        try{publish.invoke(history,dropped);throw new AssertionError("Dropped ribbon preparation published");}catch(InvocationTargetException e){if(!(e.getCause() instanceof IllegalStateException))throw e;}
        publish.invoke(history,b);
        Object retired=prepare.invoke(history,4L,false,new long[]{11},geometry(5),1);publish.invoke(history,retired);
        Object respawn=prepare.invoke(history,5L,false,new long[]{22,11},geometry(8,7),2);
        float[] born=(float[])packed.invoke(respawn);near(born[3],8);near(born[8],0);near(born[6*12+3],5);near(born[6*12+8],1);publish.invoke(history,respawn);
        Object reset=prepare.invoke(history,6L,true,new long[]{22,11},geometry(9,10),2);
        float[] cut=(float[])packed.invoke(reset);near(cut[3],9);near(cut[8],0);publish.invoke(history,reset);
        Object dry=prepare.invoke(history,7L,false,new long[0],new float[0],0);publish.invoke(history,dry);
        Object wet=prepare.invoke(history,8L,false,new long[]{22},geometry(11),1);near(((float[])packed.invoke(wet))[8],0);
        try{prepare.invoke(history,9L,false,new long[]{22,22},geometry(1,2),2);throw new AssertionError("Duplicate ribbon IDs accepted");}catch(InvocationTargetException e){if(!(e.getCause() instanceof IllegalArgumentException))throw e;}
        float[] nan=geometry(1);nan[0]=Float.NaN;
        try{prepare.invoke(history,9L,false,new long[]{33},nan,1);throw new AssertionError("Non-finite temporal vertex accepted");}catch(InvocationTargetException e){if(!(e.getCause() instanceof IllegalArgumentException))throw e;}
        System.out.println("PASS CPU transparent ribbon identity reorder, immutable positions/opacity, dropped/frozen submission, spawn/retirement/reset/dry-weather history");
    }
    private static float[] geometry(float... x) {
        float[] values=new float[x.length*42];for(int r=0;r<x.length;r++)for(int v=0;v<6;v++){int o=r*42+v*7;values[o]=x[r];values[o+1]=v;values[o+6]=.2f;}return values;
    }
    private static void near(float actual,float expected){if(Math.abs(actual-expected)>.000001f)throw new AssertionError(actual+" != "+expected);}
}
