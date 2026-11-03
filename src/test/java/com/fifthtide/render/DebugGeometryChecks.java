package com.fifthtide.render;

import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.fifthtide.model.BoatDeck;
import java.util.ArrayList;
import java.util.List;

/** Retains the original overlay geometry assertions without a graphics context. */
public final class DebugGeometryChecks {
    public static void verify() {
        var transform=new Matrix4().translate(2,-.53f,3).rotate(Vector3.Z,12);
        var matrix=new ArrayList<Float>();for(float value:transform.val)matrix.add(value);
        var samples=new ArrayList<WorldView.WaterSample>();
        for(int i=0;i<5;i++)samples.add(new WorldView.WaterSample("sample"+i,i,0,.2f));
        var data=new WorldView.Diagnostics(7,1,matrix,samples,List.of(0f,2f,0f),List.of(1f,0f,0f),true,List.of(0f,2f,0f),List.of(1f,-1f,0f),List.of(2f,0f,0f));
        matrix.clear();samples.clear();
        if(data.matrix().size()!=16||data.samples().size()!=5)throw new AssertionError("Snapshot aliases caller");
        try{data.matrix().set(0,99f);throw new AssertionError("Mutable diagnostics");}catch(UnsupportedOperationException expected){}
        var scene=new SceneState();
        if(!DebugWorldOverlay.geometry(transform,scene,data,false,false,false).isEmpty())throw new AssertionError("Disabled geometry");
        var spatial=DebugWorldOverlay.geometry(transform,scene,data,true,false,false);
        if(spatial.size()!=42||!spatial.get(0).family().equals("deck")||!spatial.get(4).family().equals("crate exclusion"))throw new AssertionError("Deck geometry");
        var corner=new Vector3(BoatDeck.MIN_X,BoatDeck.FLOOR_Y,BoatDeck.MIN_Z).mul(transform);
        var edge=spatial.get(0);near(corner,new Vector3(edge.ax(),edge.ay(),edge.az()));
        var reach=new Vector3(BoatDeck.GEAR_X+BoatDeck.GEAR_REACH,BoatDeck.FLOOR_Y,BoatDeck.GEAR_Z).mul(transform);
        var ring=spatial.get(10);near(reach,new Vector3(ring.ax(),ring.ay(),ring.az()));
        if(DebugWorldOverlay.geometry(transform,scene,data,false,true,false).size()!=13)throw new AssertionError("Water geometry");
        var fishing=DebugWorldOverlay.geometry(transform,scene,data,false,false,true);
        if(fishing.size()!=3||!fishing.get(0).family().equals("cast clear"))throw new AssertionError("Cast geometry");
        if(DebugWorldOverlay.color("cast rejected")!=0xff0000ff||DebugWorldOverlay.color("deck")!=0x00ff00ff)throw new AssertionError("Overlay colors");
    }
    private static void near(Vector3 a,Vector3 b){if(!a.epsilonEquals(b,.000001f))throw new AssertionError("Overlay transform");}
}
