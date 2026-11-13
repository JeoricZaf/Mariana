import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.ModelData;
import com.badlogic.gdx.graphics.g3d.model.data.ModelMaterial;
import com.badlogic.gdx.graphics.g3d.model.data.ModelMesh;
import com.badlogic.gdx.graphics.g3d.model.data.ModelMeshPart;
import com.badlogic.gdx.graphics.g3d.model.data.ModelNode;
import com.badlogic.gdx.graphics.g3d.model.data.ModelNodePart;
import com.badlogic.gdx.graphics.g3d.model.data.ModelTexture;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.UBJsonReader;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;

/** A real LibGDX CPU parser/PNG decode check, deliberately not a GPU/runtime integration test. */
public final class G3djProbe {
    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    public static void main(String[] args) throws Exception {
        check(args.length == 1, "Expected one G3DJ path");
        Path modelPath = Path.of(args[0]).toAbsolutePath().normalize();
        ModelData data = (modelPath.toString().endsWith(".g3db")
            ? new G3dModelLoader(new UBJsonReader()) : new G3dModelLoader(new JsonReader()))
            .loadModelData(new FileHandle(modelPath.toFile()));
        check(data != null && data.meshes.size > 0 && data.nodes.size > 0, "Empty parsed model");
        Map<String, ModelMesh> meshes = new HashMap<>();
        Map<String, String> parts = new HashMap<>();
        Set<String> materials = new HashSet<>();
        Set<String> textures = new HashSet<>();
        int vertices = 0, triangles = 0;
        for (ModelMesh mesh : data.meshes) {
            check(meshes.put(mesh.id, mesh) == null, "Duplicate mesh");
            int stride = 0;
            for (VertexAttribute attribute : mesh.attributes) stride += attribute.numComponents;
            check(stride == 8 || stride == 16, "Wrong vertex layout");
            int count = mesh.vertices.length / stride;
            check(count > 0 && count <= 65535, "16-bit mesh overflow");
            vertices += count;
            for (float value : mesh.vertices) check(Float.isFinite(value), "Non-finite vertex");
            for (ModelMeshPart part : mesh.parts) {
                check(parts.put(part.id, mesh.id) == null, "Duplicate mesh part");
                check(part.indices.length % 3 == 0, "Non-triangle indices");
                for (short index : part.indices) check(Short.toUnsignedInt(index) < count, "Invalid parsed index");
                triangles += part.indices.length / 3;
            }
        }
        for (ModelMaterial material : data.materials) {
            check(materials.add(material.id), "Duplicate material");
            if (material.textures == null) continue;
            for (ModelTexture texture : material.textures) {
                Path image = Path.of(texture.fileName).toAbsolutePath().normalize();
                check(image.startsWith(modelPath.getParent()), "Escaping texture");
                BufferedImage decoded = ImageIO.read(image.toFile());
                check(decoded != null && decoded.getWidth() > 0 && decoded.getHeight() > 0, "PNG decode failed");
                textures.add(image.toString());
            }
        }
        Set<String> nodes=new HashSet<>();
        for(ModelNode node:data.nodes)validateNode(node,meshes,parts,materials,nodes);
        for(ModelNode node:data.nodes)validateBones(node,nodes);
        System.out.printf("{\"meshes\":%d,\"nodes\":%d,\"materials\":%d,\"vertices\":%d,\"triangles\":%d,\"textures\":%d,"
            + "\"scope\":\"ModelData and PNG decode only; no OpenGL or game integration\"}%n",
            data.meshes.size, data.nodes.size, data.materials.size, vertices, triangles, textures.size());
    }

    private static void validateNode(ModelNode node,Map<String,ModelMesh> meshes,Map<String,String> parts,Set<String> materials,Set<String> nodes) {
        check(nodes.add(node.id),"Duplicate node");
        if(node.meshId!=null)check(meshes.containsKey(node.meshId),"Unknown parsed node mesh");
        if(node.parts!=null)for(ModelNodePart part:node.parts) {
            check(node.meshId!=null&&node.meshId.equals(parts.get(part.meshPartId)),"Unknown parsed mesh part");
            check(materials.contains(part.materialId),"Unknown parsed material");
        }
        if(node.children!=null)for(ModelNode child:node.children)validateNode(child,meshes,parts,materials,nodes);
    }
    private static void validateBones(ModelNode node,Set<String> nodes) {
        if(node.parts!=null)for(ModelNodePart part:node.parts)if(part.bones!=null)
            for(String bone:part.bones.keys())check(nodes.contains(bone),"Unknown bone");
        if(node.children!=null)for(ModelNode child:node.children)validateBones(child,nodes);
    }
}
