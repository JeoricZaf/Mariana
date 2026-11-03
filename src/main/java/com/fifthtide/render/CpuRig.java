package com.fifthtide.render;

import com.badlogic.gdx.graphics.g3d.*;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.*;
import com.badlogic.gdx.utils.JsonReader;
import com.fifthtide.render.vulkan.VulkanModel;

/** LibGDX's node/animation implementation with no GPU meshes, materials or textures. */
public final class CpuRig {
    private CpuRig(){}
    public static ModelInstance load(String path){return from(new G3dModelLoader(new JsonReader()).loadModelData(VulkanModel.resource(path)));}
    public static ModelInstance from(ModelData source) {
        ModelData data=new ModelData();data.id=source.id;
        for(var node:source.nodes)data.nodes.add(copy(node));data.animations.addAll(source.animations);
        return new ModelInstance(new Model(data));
    }
    private static ModelNode copy(ModelNode source) {
        var node=new ModelNode();node.id=source.id;node.translation=source.translation;node.rotation=source.rotation;node.scale=source.scale;
        if(source.children!=null){node.children=new ModelNode[source.children.length];for(int i=0;i<node.children.length;i++)node.children[i]=copy(source.children[i]);}
        return node;
    }
}
