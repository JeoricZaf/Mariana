package com.fifthtide.render;

import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.utils.MeshBuilder;
import com.badlogic.gdx.math.*;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.GdxNativesLoader;

/** CPU contracts for the small visible fishing/warning details and thumbnail framing. */
public final class SceneGeometryChecks {
    public static void verify() {
        GdxNativesLoader.load();
        for(var part:SceneGeometry.Part.values()) {
            var builder=new MeshBuilder();builder.begin(Usage.Position|Usage.Normal|Usage.TextureCoordinates,4);SceneGeometry.build(part,builder);
            if(builder.getNumIndices()<3)throw new AssertionError("Empty "+part);
            float[] vertices=new float[builder.getNumVertices()*8];builder.getVertices(vertices,0);
            short[] indices=new short[builder.getNumIndices()];builder.getIndices(indices,0);
            for(short index:indices)if(Short.toUnsignedInt(index)>=builder.getNumVertices())throw new AssertionError("Invalid "+part+" index");
            BoundingBox bounds=new BoundingBox().inf();
            for(int i=0;i<vertices.length;i+=8){for(int j=0;j<8;j++)if(!Float.isFinite(vertices[i+j]))throw new AssertionError("Nonfinite "+part);bounds.ext(vertices[i],vertices[i+1],vertices[i+2]);}
            switch(part) {
                case LINE -> {near(bounds.min.y,-.5f);near(bounds.max.y,.5f);near(bounds.max.x,.008f);}
                case FLOAT_BODY -> {near(bounds.min.y,-.035f);near(bounds.max.y,.095f);near(bounds.max.x,.05f);}
                case FLOAT_STEM -> {near(bounds.min.y,.08f);near(bounds.max.y,.31f);near(bounds.max.x,.014f);}
                case BAIT -> {near(bounds.min.y,-.013f);near(bounds.max.y,.013f);near(bounds.max.z,.021f*MathUtils.sinDeg(60));}
                case HOOK -> {if(bounds.min.y>-.028f||bounds.max.y<.025f||bounds.max.x<.024f)throw new AssertionError("Hook bend missing");}
                case RING -> {near(bounds.min.x,-.91f);near(bounds.max.x,.91f);near(bounds.getHeight(),0);}
                case ALERT -> {near(bounds.max.y,.33f);near(bounds.min.y,.006f);}
            }
        }
        for(String material:new String[]{"real-hand","sleeve","glove","jacket"})if(ToolIconPose.visible(material))throw new AssertionError("Clothing in thumbnail");
        if(!ToolIconPose.visible("real-rod-blank"))throw new AssertionError("Tool excluded");
        BoundingBox bounds=new BoundingBox(new Vector3(-2,-3,-1),new Vector3(4,1,2));
        Matrix4 transform=ToolIconPose.transform(new Matrix4(),bounds);
        near(bounds.getCenter(new Vector3()).mul(transform).len(),0);
        near(new Vector3(bounds.max).mul(transform).x,1);near(new Vector3(bounds.min).mul(transform).x,-1);
        if(ToolIconPose.index(0,-1)!=0||ToolIconPose.index(0,7)!=2||ToolIconPose.index(3,0)!=5)throw new AssertionError("Icon selection");
        boolean rejected=false;try{ToolIconPose.transform(new Matrix4(),new BoundingBox().inf());}catch(IllegalStateException expected){rejected=true;}
        if(!rejected)throw new AssertionError("Empty tool framing accepted");
        // Bounds must use the transformed triangle vertices, not a rotated enclosing box.
        var surface=WeatherSurfaces.from(new float[]{0,0,0,0,1,0,0,0, 2,0,0,0,1,0,0,0, 0,2,0,0,1,0,0,0},new int[]{0,1,2});
        var rotated=new BoundingBox().inf();surface.extendBounds(rotated,new Matrix4().rotate(Vector3.Z,45));near(rotated.max.y,(float)Math.sqrt(2));
    }
    private static void near(float actual,float expected){if(Math.abs(actual-expected)>.00001f)throw new AssertionError(actual+" != "+expected);}
}
