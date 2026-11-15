import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.model.data.*;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.utils.UBJsonReader;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;

/** CPU ModelData proof, including unsigned indices and cross-mesh node parts. */
public final class VillageProbe {
    static void check(boolean ok, String message) { if (!ok) throw new IllegalArgumentException(message); }
    public static void main(String[] args) throws Exception {
        Path path = Path.of(args[0]).toAbsolutePath().normalize();
        ModelData model = new G3dModelLoader(new UBJsonReader()).loadModelData(new FileHandle(path.toFile()));
        Map<String, ModelMesh> meshes = new HashMap<>();
        Map<String, ModelMeshPart> parts = new HashMap<>();
        Set<String> materials = new HashSet<>();
        int totalVertices=0, totalTriangles=0, disagreements=0, degenerate=0, maxVertices=0;
        for (ModelMesh mesh : model.meshes) {
            check(mesh.attributes.length==3 && mesh.attributes[0].usage==VertexAttributes.Usage.Position
                && mesh.attributes[1].usage==VertexAttributes.Usage.Normal
                && mesh.attributes[2].usage==VertexAttributes.Usage.TextureCoordinates, "Wrong attributes");
            int vertices=mesh.vertices.length/8;
            check(vertices>0 && vertices<=65535 && mesh.vertices.length%8==0,"Vertex limit/layout");
            maxVertices=Math.max(maxVertices,vertices); totalVertices+=vertices;
            for (float value:mesh.vertices) check(Float.isFinite(value),"Nonfinite vertex");
            for (ModelMeshPart part:mesh.parts) {
                check(parts.put(part.id,part)==null,"Duplicate part"); meshes.put(part.id,mesh);
                check(part.indices.length%3==0,"Nontriangle part");
                totalTriangles+=part.indices.length/3;
                for(int i=0;i<part.indices.length;i+=3) {
                    int a=Short.toUnsignedInt(part.indices[i]), b=Short.toUnsignedInt(part.indices[i+1]), c=Short.toUnsignedInt(part.indices[i+2]);
                    check(a<vertices&&b<vertices&&c<vertices,"Index overflow");
                    float[] v=mesh.vertices;
                    double ux=v[b*8]-v[a*8],uy=v[b*8+1]-v[a*8+1],uz=v[b*8+2]-v[a*8+2];
                    double vx=v[c*8]-v[a*8],vy=v[c*8+1]-v[a*8+1],vz=v[c*8+2]-v[a*8+2];
                    double nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx;
                    if(nx*nx+ny*ny+nz*nz<1e-24) degenerate++;
                    for(int corner:new int[]{a,b,c})
                        if(nx*v[corner*8+3]+ny*v[corner*8+4]+nz*v[corner*8+5]<=0) { disagreements++;break; }
                }
            }
        }
        for(ModelMaterial material:model.materials) {
            materials.add(material.id);
            if(material.textures!=null)for(ModelTexture texture:material.textures) {
                Path image=Path.of(texture.fileName).toAbsolutePath().normalize();
                check(image.startsWith(path.getParent()) && ImageIO.read(image.toFile())!=null,"Invalid PNG");
                System.out.printf("TEXTURE material=%s usage=%d file=%s%n",material.id,texture.usage,image.getFileName());
            }
        }
        for(ModelNode node:model.nodes) {
            check(node.translation==null && node.rotation==null && node.scale==null,"Expected identity nodes");
            double[] low={Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY};
            double[] high={Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY};
            int triangles=0;
            for(ModelNodePart np:node.parts) {
                check(materials.contains(np.materialId)&&parts.containsKey(np.meshPartId),"Bad node reference");
                ModelMeshPart part=parts.get(np.meshPartId); ModelMesh mesh=meshes.get(np.meshPartId);
                triangles+=part.indices.length/3;
                for(short index:part.indices)for(int j=0;j<3;j++) {
                    double v=mesh.vertices[Short.toUnsignedInt(index)*8+j];low[j]=Math.min(low[j],v);high[j]=Math.max(high[j],v);
                }
            }
            System.out.printf("NODE %s triangles=%d parts=%d attributes=POSITION,NORMAL,TEXCOORD0 min=%s max=%s%n",node.id,triangles,node.parts.length,Arrays.toString(low),Arrays.toString(high));
            if(node.id.equals("marker"))check(Arrays.equals(low,new double[]{11,33,-26})&&Arrays.equals(high,new double[]{14,33,-22}),"Sandbox marker mismatch");
        }
        System.out.printf("SUMMARY meshes=%d nodes=%d materials=%d vertices=%d triangles=%d max_mesh_vertices=%d winding_disagreements=%d degenerate=%d%n",model.meshes.size,model.nodes.size,model.materials.size,totalVertices,totalTriangles,maxVertices,disagreements,degenerate);
        check(disagreements==0 && degenerate==0,"Winding/degenerate failure");
    }
}
