package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.BufferUtils;
import com.badlogic.gdx.utils.Disposable;
import com.fifthtide.model.BoatDeck;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/** Debug geometry in presentation world coordinates; water markers are CPU approximations. */
public final class DebugWorldOverlay implements Disposable {
    public record Segment(String family, float ax, float ay, float az, float bx, float by, float bz) { }
    private final ShapeRenderer shapes=new ShapeRenderer();

    private static void line(List<Segment> out,String family,Vector3 a,Vector3 b) {
        out.add(new Segment(family,a.x,a.y,a.z,b.x,b.y,b.z));
    }
    private static Vector3 point(Matrix4 transform,float x,float y,float z) {
        return new Vector3(x,y,z).mul(transform);
    }
    private static void rectangle(List<Segment> out,String family,Matrix4 transform,float x1,float z1,float x2,float z2) {
        Vector3 a=point(transform,x1,BoatDeck.FLOOR_Y,z1), b=point(transform,x2,BoatDeck.FLOOR_Y,z1);
        Vector3 c=point(transform,x2,BoatDeck.FLOOR_Y,z2), d=point(transform,x1,BoatDeck.FLOOR_Y,z2);
        line(out,family,a,b);line(out,family,b,c);line(out,family,c,d);line(out,family,d,a);
    }
    private static Vector3 vec(List<Float> values) { return new Vector3(values.get(0),values.get(1),values.get(2)); }
    private static void reach(List<Segment> out,Matrix4 transform,float x,float z,float radius) {
        for(int i=0;i<16;i++) {
            double a=i*Math.PI/8,b=(i+1)*Math.PI/8;
            line(out,"horizontal reach",point(transform,x+radius*(float)Math.cos(a),BoatDeck.FLOOR_Y,z+radius*(float)Math.sin(a)),
                    point(transform,x+radius*(float)Math.cos(b),BoatDeck.FLOOR_Y,z+radius*(float)Math.sin(b)));
        }
    }
    public static List<Segment> geometry(Matrix4 transform,SceneState state,WorldRenderer.Diagnostics data,
                                         boolean spatial,boolean water,boolean fishing) {
        List<Segment> out=new ArrayList<>();
        if(spatial) {
            rectangle(out,"deck",transform,BoatDeck.MIN_X,BoatDeck.MIN_Z,BoatDeck.MAX_X,BoatDeck.MAX_Z);
            rectangle(out,"crate exclusion",transform,BoatDeck.CRATE_X-BoatDeck.CRATE_HALF_X,BoatDeck.CRATE_Z-BoatDeck.CRATE_HALF_Z,
                    BoatDeck.CRATE_X+BoatDeck.CRATE_HALF_X,BoatDeck.CRATE_Z+BoatDeck.CRATE_HALF_Z);
            Vector3 player=point(transform,state.playerX,BoatDeck.FLOOR_Y,state.playerZ);
            line(out,"player",player,new Vector3(player).add(0,.5f,0));
            float gearX=state.gearLoose?state.gearX:BoatDeck.GEAR_X, gearZ=state.gearLoose?state.gearZ:BoatDeck.GEAR_Z;
            Vector3 gear=point(transform,gearX,BoatDeck.FLOOR_Y,gearZ);
            line(out,"gear",gear,new Vector3(gear).add(0,.5f,0));
            reach(out,transform,gearX,gearZ,BoatDeck.GEAR_REACH);
            reach(out,transform,BoatDeck.CRATE_X,BoatDeck.CRATE_Z,BoatDeck.CRATE_REACH);
            for(var leak:state.leaks)reach(out,transform,leak.x,leak.z,BoatDeck.REPAIR_REACH);
            for(var shark:state.sharks)reach(out,transform,shark.x,shark.z,com.fifthtide.model.GameSession.SPEAR_RANGE);
        }
        if(water) {
            for(WorldRenderer.WaterSample sample:data.samples()) {
                Vector3 p=new Vector3(sample.x(),sample.height(),sample.z());
                line(out,"CPU water",new Vector3(p).add(-.25f,0,0),new Vector3(p).add(.25f,0,0));
                line(out,"CPU water",new Vector3(p).add(0,0,-.25f),new Vector3(p).add(0,0,.25f));
            }
            Vector3 origin=point(transform,0,0,0);
            line(out,"axes",origin,point(transform,2,0,0));line(out,"axes",origin,point(transform,0,2,0));
            line(out,"axes",origin,point(transform,0,0,2));
        }
        if(fishing && data.castOrigin()!=null && data.castDirection()!=null) {
            Vector3 origin=vec(data.castOrigin());
            Vector3 end=data.castEnd()==null?new Vector3(origin).mulAdd(vec(data.castDirection()),65):vec(data.castEnd());
            String family=Boolean.TRUE.equals(data.castClear())?"cast clear":"cast rejected";
            line(out,family,origin,end);
            float size=Math.max(.25f,origin.dst(end)*.015f);
            line(out,family,new Vector3(end).add(-size,0,0),new Vector3(end).add(size,0,0));
            line(out,family,new Vector3(end).add(0,-size,0),new Vector3(end).add(0,size,0));
        }
        return List.copyOf(out);
    }
    public void draw(Camera camera,Matrix4 transform,SceneState state,WorldRenderer.Diagnostics data,
                     boolean spatial,boolean water,boolean fishing) {
        List<Segment> lines=geometry(transform,state,data,spatial,water,fishing);
        if(lines.isEmpty())return;
        boolean depth=Gdx.gl.glIsEnabled(GL20.GL_DEPTH_TEST), blend=Gdx.gl.glIsEnabled(GL20.GL_BLEND);
        boolean cull=Gdx.gl.glIsEnabled(GL20.GL_CULL_FACE);
        ByteBuffer mask=BufferUtils.newByteBuffer(1);Gdx.gl.glGetBooleanv(GL20.GL_DEPTH_WRITEMASK,mask);
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDisable(GL20.GL_CULL_FACE);
        Gdx.gl.glDepthMask(false);
        shapes.setProjectionMatrix(camera.combined);shapes.begin(ShapeRenderer.ShapeType.Line);
        for(Segment s:lines) {
            switch(s.family()) {
                case "deck" -> shapes.setColor(0,1,0,1);
                case "crate exclusion" -> shapes.setColor(1,.2f,.2f,1);
                case "CPU water", "axes" -> shapes.setColor(0,1,1,1);
                case "cast rejected" -> shapes.setColor(1,0,0,1);
                default -> shapes.setColor(1,1,0,1);
            }
            shapes.line(s.ax(),s.ay(),s.az(),s.bx(),s.by(),s.bz());
        }
        shapes.end();
        Gdx.gl.glDepthMask(mask.get(0)!=0);
        if(depth)Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);else Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        if(blend)Gdx.gl.glEnable(GL20.GL_BLEND);else Gdx.gl.glDisable(GL20.GL_BLEND);
        if(cull)Gdx.gl.glEnable(GL20.GL_CULL_FACE);else Gdx.gl.glDisable(GL20.GL_CULL_FACE);
    }
    @Override public void dispose(){shapes.dispose();}
}
