package com.fifthtide.render;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.graphics.g3d.utils.DefaultShaderProvider;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Disposable;

/** One-time photographs of the held meshes, including all three rod finishes. */
final class ToolIcons implements Disposable {
    private static final int SIZE=128;
    private final FrameBuffer atlas;
    private final TextureRegion[] regions;

    ToolIcons(Model... models) {
        atlas=new FrameBuffer(Pixmap.Format.RGBA8888,SIZE*models.length,SIZE,true);
        regions=new TextureRegion[models.length];
        OrthographicCamera camera=new OrthographicCamera(2.4f,2.4f);
        camera.position.set(0,0,6);camera.lookAt(0,0,0);camera.near=.1f;camera.far=20;camera.update();
        Environment light=new Environment();
        light.set(ColorAttribute.createAmbientLight(.8f,.8f,.8f,1));
        light.add(new DirectionalLight().set(.9f,.85f,.75f,-1,-1,-2));
        ModelBatch batch=new ModelBatch(new DefaultShaderProvider(RealisticAssets.shaderConfig()));
        atlas.begin();
        try {
            Gdx.gl.glClearColor(0,0,0,0);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
            for(int i=0;i<models.length;i++) {
                ModelInstance icon=new ModelInstance(models[i]);
                Matrix4 rotation=new Matrix4();
                if(i<3||i==5)rotation.rotate(Vector3.Z,-32).rotate(Vector3.X,70);
                else rotation.rotate(Vector3.Z,-18).rotate(Vector3.X,15).rotate(Vector3.Y,-25);
                BoundingBox bounds=new BoundingBox();
                for(Node node:icon.nodes)measureTool(node,rotation,bounds);
                Vector3 center=bounds.getCenter(new Vector3()),dimensions=bounds.getDimensions(new Vector3());
                float extent=Math.max(dimensions.x,Math.max(dimensions.y,dimensions.z));
                if(!Float.isFinite(extent)||extent<=0)throw new IllegalStateException("Empty tool thumbnail: "+i);
                float scale=2/extent;
                icon.transform.setToScaling(scale,scale,scale).mul(rotation).trn(center.scl(-scale));
                Gdx.gl.glViewport(i*SIZE,0,SIZE,SIZE);
                batch.begin(camera);batch.render(icon,light);batch.end();
                regions[i]=new TextureRegion(atlas.getColorBufferTexture(),i*SIZE,0,SIZE,SIZE);
                regions[i].flip(false,true);
            }
        } finally {
            atlas.end();batch.dispose();
        }
        atlas.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);
    }

    private static void measureTool(Node node,Matrix4 rotation,BoundingBox bounds) {
        for(NodePart part:node.parts) {
            String id=part.material.id;
            part.enabled=!(id.contains("sleeve")||id.contains("hand")||id.contains("glove")||id.contains("jacket"));
            if(part.enabled)bounds.ext(part.meshPart.mesh.calculateBoundingBox(new BoundingBox(),
                    part.meshPart.offset,part.meshPart.size,new Matrix4(rotation).mul(node.globalTransform)));
        }
        for(Node child:node.getChildren())measureTool(child,rotation,bounds);
    }

    TextureRegion get(int tool,int rodLevel) { return regions[tool==0?Math.max(0,Math.min(2,rodLevel)):tool+2]; }
    @Override public void dispose() { atlas.dispose(); }
}
