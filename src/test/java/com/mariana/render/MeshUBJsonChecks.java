package com.mariana.render;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelData;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.UBJsonReader;
import java.io.*;
import java.nio.file.Files;
import java.util.Arrays;

/** Stock-reader equivalence and malformed-buffer regressions without an OpenGL context. */
public final class MeshUBJsonChecks {
    public static void verify() throws Exception {
        for(char countType:new char[]{'i','I','l','L'}) {
            byte[] bytes=object("vertices", typed('d', countType, new float[]{-0f,Float.NaN,1.25f}));
            JsonValue stock=read(new UBJsonReader(),bytes).get("vertices");
            JsonValue packed=read(new MeshUBJsonReader(),bytes).get("vertices");
            require(Arrays.equals(stock.asFloatArray(),packed.asFloatArray()),"float bits");
            require(packed.size==3 && packed.child==null,"packed vertices");
        }
        byte[] indices=object("indices",typed('i','l',new short[]{0,32767,-32768,-1}));
        require(Arrays.equals(read(new UBJsonReader(),indices).get("indices").asShortArray(),
            read(new MeshUBJsonReader(),indices).get("indices").asShortArray()),"index bit patterns");
        require(read(new MeshUBJsonReader(),object("vertices",typed('d','l',new float[0])))
            .get("vertices").asFloatArray().length==0,"empty buffer");
        byte[] transform=object("translation",typed('d','l',new float[]{1,2,3}));
        JsonValue tree=read(new MeshUBJsonReader(),transform).get("translation");
        require(tree.child!=null && tree.getFloat(1)==2 && tree.child.next.asFloat()==2,"transform children");
        byte[] plain=object("vertices",new byte[]{'[','d',0x3f,(byte)0x80,0,0,']'});
        require(read(new MeshUBJsonReader(),plain).get("vertices").getFloat(0)==1,"untyped fallback");
        byte[] wrongType=object("vertices",typed('i','l',new short[]{4,5}));
        require(read(new MeshUBJsonReader(),wrongType).get("vertices").getFloat(1)==5,"other type fallback");
        byte[] nested=object("vertices",new byte[]{'[','[',']',']'});
        require(read(new MeshUBJsonReader(),nested).get("vertices").child.isArray(),"key does not leak into nested arrays");
        byte[] scalar=object("vertices",new byte[]{'S','i',7,'i','n','d','i','c','e','s'});
        require(read(new MeshUBJsonReader(),scalar).getString("vertices").equals("indices"),"string key isolation");
        byte[] nestedMember=object("vertices",object("translation",typed('d','l',new float[]{8,9})));
        require(read(new MeshUBJsonReader(),nestedMember).get("vertices").get("translation").getFloat(1)==9,
            "object member does not leak into child");
        byte[] uncounted=object("vertices",new byte[]{'[','$','d',0x3f,(byte)0x80,0,0,']'});
        require(failure(new UBJsonReader(),uncounted)==failure(new MeshUBJsonReader(),uncounted),
            "uncounted fallback preserves stock rejection");
        UBJsonReader modern=new MeshUBJsonReader(); modern.oldFormat=false;
        require(read(modern,object("indices",new byte[]{'[','$','i','#','i',2,-1,3}))
            .get("indices").getShort(0)==-1,"modern int8 fallback");
        UBJsonReader modernShort=new MeshUBJsonReader();modernShort.oldFormat=false;
        require(read(modernShort,object("indices",typed('I','l',new short[]{-1,300})))
            .get("indices").getShort(1)==300,"modern int16 fallback");
        byte[] complete=object("vertices",typed('d','l',new float[]{1,2}));
        fails(Arrays.copyOf(complete,complete.length-3));
        fails(object("vertices",new byte[]{'[','$','d','#','L',0,0,0,0,(byte)0x80,0,0,0}));
        fails(object("vertices",new byte[]{'[','$','d','#','L',-1,-1,-1,-1,-1,-1,-1,-1}));
        fails(object("vertices",new byte[]{'[','$','d','#','Z'}));
        byte[] noMark=object("vertices",typed('d','l',new float[]{2,3}));
        InputStream stream=new FilterInputStream(new ByteArrayInputStream(noMark)) {
            @Override public boolean markSupported() { return false; }
        };
        require(new MeshUBJsonReader().parse(stream).get("vertices").getFloat(1)==3,"unmarkable fallback");
        fixtureModel();
    }

    private static void fixtureModel() throws Exception {
        JsonValue json=new JsonReader().parse("{version:[0,1],id:fixture,meshes:[{id:mesh,attributes:[POSITION],vertices:[0,0,0,1,0,0,0,1,0],parts:[{id:part,type:TRIANGLES,indices:[0,1,2]}]}],materials:[{id:mat,diffuse:[1,0.5,0.25]}],nodes:[{id:node,translation:[1,2,3],parts:[{meshpartid:part,materialid:mat}]}]}");
        var bytes=new ByteArrayOutputStream();write(new DataOutputStream(bytes),json);
        var path=Files.createTempFile("mesh-reader-", ".g3db");
        try {
            Files.write(path,bytes.toByteArray());
            compare(new G3dModelLoader(new UBJsonReader()).loadModelData(new FileHandle(path.toFile())),
                new G3dModelLoader(new MeshUBJsonReader()).loadModelData(new FileHandle(path.toFile())));
        } finally { Files.delete(path); }
    }

    private static void write(DataOutputStream out,JsonValue value) throws Exception {
        if(value.isObject()) {
            out.writeByte('{');
            for(JsonValue child=value.child;child!=null;child=child.next) { name(out,child.name);write(out,child); }
            out.writeByte('}');
        } else if(value.isArray()) {
            if("vertices".equals(value.name))out.write(typed('d','l',value.asFloatArray()));
            else if("indices".equals(value.name))out.write(typed('i','l',value.asShortArray()));
            else { out.writeByte('[');for(JsonValue child=value.child;child!=null;child=child.next)write(out,child);out.writeByte(']'); }
        } else if(value.isString()) { out.writeByte('S');name(out,value.asString()); }
        else { out.writeByte('D');out.writeDouble(value.asDouble()); }
    }

    static void compare(ModelData stock,ModelData packed) {
        require(stock.meshes.size==packed.meshes.size,"mesh count");
        for(int i=0;i<stock.meshes.size;i++) {
            var a=stock.meshes.get(i);var b=packed.meshes.get(i);
            require(a.id.equals(b.id) && Arrays.equals(a.attributes,b.attributes),"mesh metadata");
            require(Arrays.equals(a.vertices,b.vertices),"model vertices "+i);
            require(a.parts.length==b.parts.length,"part count");
            for(int j=0;j<a.parts.length;j++)require(a.parts[j].id.equals(b.parts[j].id)
                && a.parts[j].primitiveType==b.parts[j].primitiveType
                && Arrays.equals(a.parts[j].indices,b.parts[j].indices),"model indices "+i+":"+j);
        }
        require(stock.nodes.size==packed.nodes.size && stock.materials.size==packed.materials.size,"structure counts");
        require(java.util.Objects.equals(stock.nodes.get(0).translation,packed.nodes.get(0).translation),"node translation");
        require(java.util.Objects.equals(stock.materials.get(0).diffuse,packed.materials.get(0).diffuse),"material color");
    }

    /** Optional full packaged-map comparison; deliberately separate from the low-memory normal suite. */
    public static void main(String[] args) throws Exception {
        verify();
        if(args.length>0) {
            var file=new FileHandle(args[0]);
            ModelData stock=new G3dModelLoader(new UBJsonReader()).loadModelData(file);
            ModelData packed=new G3dModelLoader(new MeshUBJsonReader()).loadModelData(file);
            compare(stock,packed);
            System.out.println("Exact map buffers match: "+packed.meshes.size+" meshes");
        }
    }
    private static JsonValue read(UBJsonReader reader,byte[] bytes) { return reader.parse(new ByteArrayInputStream(bytes)); }
    private static void require(boolean value,String message) { if(!value)throw new AssertionError(message); }
    private static Class<?> failure(UBJsonReader reader,byte[] bytes) {
        try { read(reader,bytes);throw new AssertionError("Expected stock rejection"); }
        catch(RuntimeException expected) { return expected.getClass(); }
    }
    private static void fails(byte[] bytes) {
        try { read(new MeshUBJsonReader(),bytes);throw new AssertionError("Malformed buffer accepted"); }
        catch(com.badlogic.gdx.utils.SerializationException expected) { }
    }
    private static void name(DataOutputStream out,String value) throws IOException {
        byte[] bytes=value.getBytes(java.nio.charset.StandardCharsets.UTF_8);out.writeByte('l');out.writeInt(bytes.length);out.write(bytes);
    }
    private static byte[] object(String key,byte[] value) throws IOException {
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);
        out.writeByte('{');name(out,key);out.write(value);out.writeByte('}');return bytes.toByteArray();
    }
    private static byte[] typed(char type,char countType,Object values) throws IOException {
        var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);
        int length=values instanceof float[] a?a.length:((short[])values).length;
        out.writeBytes("[$"+type+"#"+countType);
        switch(countType) { case 'i' -> out.writeByte(length);case 'I' -> out.writeShort(length);case 'l' -> out.writeInt(length);case 'L' -> out.writeLong(length); }
        if(values instanceof float[] a)for(float value:a)out.writeFloat(value);
        else for(short value:(short[])values)out.writeShort(value);
        return bytes.toByteArray();
    }
}
