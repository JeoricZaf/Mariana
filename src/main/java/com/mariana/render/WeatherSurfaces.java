package com.mariana.render;

import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.model.MeshPart;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Local triangle BVH; exact world-space sphere sweeps provide full-width narrow-phase contacts. */
final class WeatherSurfaces {
    record Triangle(Vector3 a,Vector3 b,Vector3 c) {
        BoundingBox bounds() { return new BoundingBox().inf().ext(a).ext(b).ext(c); }
    }
    final BoundingBox bounds=new BoundingBox().inf();
    private final Triangle triangle;
    private WeatherSurfaces left,right;
    WeatherSurfaces(List<Triangle> triangles) {
        for(Triangle t:triangles)bounds.ext(t.a).ext(t.b).ext(t.c);
        triangle=triangles.size()==1?triangles.get(0):null;
        if(triangles.size()<=1)return;
        int axis=bounds.getWidth()>bounds.getHeight()?0:1;
        if(bounds.getDepth()>(axis==0?bounds.getWidth():bounds.getHeight()))axis=2;
        final int splitAxis=axis;
        triangles.sort(Comparator.comparingDouble(t -> splitAxis==0?t.a.x+t.b.x+t.c.x
                :splitAxis==1?t.a.y+t.b.y+t.c.y:t.a.z+t.b.z+t.c.z));
        int middle=triangles.size()/2;
        left=new WeatherSurfaces(new ArrayList<>(triangles.subList(0,middle)));
        right=new WeatherSurfaces(new ArrayList<>(triangles.subList(middle,triangles.size())));
    }
    static WeatherSurfaces from(MeshPart part) {
        return from(part,null);
    }
    static WeatherSurfaces from(MeshPart part,Matrix4[] bones) {
        Mesh mesh=part.mesh;
        float[] vertices=new float[mesh.getNumVertices()*mesh.getVertexSize()/4];
        short[] indices=meshIndices(mesh);
        mesh.getVertices(vertices);
        int stride=mesh.getVertexSize()/4,position=mesh.getVertexAttribute(VertexAttributes.Usage.Position).offset/4;
        if(bones!=null) {
            Vector3 rest=new Vector3(),deformed=new Vector3(),sample=new Vector3();
            for(int i=0;i<vertices.length;i+=stride) {
                rest.set(vertices[i+position],vertices[i+position+1],vertices[i+position+2]);deformed.setZero();
                for(var attribute:mesh.getVertexAttributes())if(attribute.usage==VertexAttributes.Usage.BoneWeight) {
                    int offset=i+attribute.offset/4,index=(int)vertices[offset];
                    sample.set(rest).mul(bones[index]);deformed.mulAdd(sample,vertices[offset+1]);
                }
                vertices[i+position]=deformed.x;vertices[i+position+1]=deformed.y;vertices[i+position+2]=deformed.z;
            }
        }
        return from(vertices, indices, stride, position, part.offset, part.size);
    }

    static WeatherSurfaces from(float[] vertices, short[] indices, int stride, int position, int offset, int count) {
        List<Triangle> triangles=new ArrayList<>();
        for(int i=offset;i<offset+count;i+=3) {
            Vector3[] p=new Vector3[3];
            for(int j=0;j<3;j++) {
                int o=vertexIndex(indices,i+j)*stride+position;
                p[j]=new Vector3(vertices[o],vertices[o+1],vertices[o+2]);
            }
            triangles.add(new Triangle(p[0],p[1],p[2]));
        }
        return new WeatherSurfaces(triangles);
    }
    private static short[] meshIndices(Mesh mesh) {
        short[] indices=new short[mesh.getNumIndices()];
        if(indices.length>0)mesh.getIndices(indices);
        return indices;
    }

    private static int vertexIndex(short[] indices,int element) {
        return indices.length==0?element:indices[element]&0xffff;
    }

    /** A rigid mesh part with fixed topology and a render-thread-owned vertex buffer. */
    static final class Refittable {
        final WeatherSurfaces surface;
        private final float[] vertices;
        private final Vector3[] positions;
        private final int stride,position;

        Refittable(MeshPart part,float[] vertices) {
            Mesh mesh=part.mesh;
            this.vertices=vertices;
            stride=mesh.getVertexSize()/4;
            position=mesh.getVertexAttribute(VertexAttributes.Usage.Position).offset/4;
            positions=new Vector3[mesh.getNumVertices()];
            for(int i=0;i<positions.length;i++)positions[i]=new Vector3();
            updatePositions();
            short[] indices=meshIndices(mesh);
            List<Triangle> triangles=new ArrayList<>(part.size/3);
            for(int i=part.offset;i<part.offset+part.size;i+=3)
                triangles.add(new Triangle(positions[vertexIndex(indices,i)],
                    positions[vertexIndex(indices,i+1)],positions[vertexIndex(indices,i+2)]));
            surface=new WeatherSurfaces(triangles);
        }

        void refit() {
            updatePositions();
            surface.refitBounds();
        }

        private void updatePositions() {
            for(int i=0,offset=position;i<positions.length;i++,offset+=stride)
                positions[i].set(vertices[offset],vertices[offset+1],vertices[offset+2]);
        }
    }

    private void refitBounds() {
        bounds.inf();
        if(triangle!=null)bounds.ext(triangle.a).ext(triangle.b).ext(triangle.c);
        else if(left!=null) {
            left.refitBounds();
            right.refitBounds();
            bounds.ext(left.bounds).ext(right.bounds);
        }
    }

    private float hit(Placed placed,float radius,Vector3 normal) {
        if(entry(bounds,placed.localStart,placed.localDelta,placed.margin)<0)return -1;
        if(triangle!=null) {
            placed.a.set(triangle.a).mul(placed.transform); placed.b.set(triangle.b).mul(placed.transform); placed.c.set(triangle.c).mul(placed.transform);
            return placed.ops.sweep(placed.start,placed.delta,placed.a,placed.b,placed.c,radius,normal);
        }
        if(left==null)return -1;
        float a=left.hit(placed,radius,normal),b=right.hit(placed,radius,null);
        return b>=0&&(a<0||b<a)?(normal==null?b:right.hit(placed,radius,normal)):a;
    }
    private float nearest(Placed placed,float distance,Vector3 normal) {
        placed.margin.set(placed.scale).scl(distance);
        if(entry(bounds,placed.localStart,Vector3.Zero,placed.margin)<0)return distance;
        if(triangle!=null) {
            if(placed.similarity) {
                placed.ops.closest(placed.localStart,triangle.a,triangle.b,triangle.c,placed.near);
                placed.near.mul(placed.transform);
            } else {
                placed.a.set(triangle.a).mul(placed.transform); placed.b.set(triangle.b).mul(placed.transform); placed.c.set(triangle.c).mul(placed.transform);
                placed.ops.closest(placed.start,placed.a,placed.b,placed.c,placed.near);
            }
            float d=placed.start.dst(placed.near);
            if(d<distance && normal!=null)normal.set(placed.start).sub(placed.near).nor();
            return Math.min(d,distance);
        }
        if(left==null)return distance;
        return right.nearest(placed,left.nearest(placed,distance,normal),normal);
    }
    private static float entry(BoundingBox box,Vector3 p,Vector3 d,Vector3 margin) {
        if(!box.isValid())return -1;
        // Nearest-surface queries dominate storm streamlines; their ray is exactly zero.
        if(d.x==0&&d.y==0&&d.z==0)return p.x>=box.min.x-margin.x&&p.x<=box.max.x+margin.x
                &&p.y>=box.min.y-margin.y&&p.y<=box.max.y+margin.y
                &&p.z>=box.min.z-margin.z&&p.z<=box.max.z+margin.z?0:-1;
        float min=0,max=1;
        for(int axis=0;axis<3;axis++) {
            float start=axis==0?p.x:axis==1?p.y:p.z,delta=axis==0?d.x:axis==1?d.y:d.z;
            float pad=axis==0?margin.x:axis==1?margin.y:margin.z;
            float lo=(axis==0?box.min.x:axis==1?box.min.y:box.min.z)-pad;
            float hi=(axis==0?box.max.x:axis==1?box.max.y:box.max.z)+pad;
            if(Math.abs(delta)<.000001f) { if(start<lo||start>hi)return -1; }
            else {
                float a=(lo-start)/delta,b=(hi-start)/delta;
                min=Math.max(min,Math.min(a,b)); max=Math.min(max,Math.max(a,b));
                if(min>max)return -1;
            }
        }
        return min;
    }
    static final class Placed {
        final WeatherSurfaces surfaces;
        final Matrix4 inverse,transform;
        final boolean similarity;
        final BoundingBox bounds;
        private final Vector3 start=new Vector3(),delta=new Vector3(),localStart=new Vector3(),localDelta=new Vector3();
        private final Vector3 margin=new Vector3(),scale=new Vector3(),a=new Vector3(),b=new Vector3(),c=new Vector3(),near=new Vector3();
        private final TriangleOps ops=new TriangleOps();
        Placed(WeatherSurfaces surfaces,Matrix4 transform) {
            this.surfaces=surfaces;this.transform=new Matrix4(transform);inverse=new Matrix4(transform).inv();
            bounds=new BoundingBox(surfaces.bounds).mul(transform);
            float[] m=inverse.val;
            // Row norms bound the local-axis extents of the world-space swept sphere.
            scale.set((float)Math.sqrt(m[0]*m[0]+m[4]*m[4]+m[8]*m[8]),
                    (float)Math.sqrt(m[1]*m[1]+m[5]*m[5]+m[9]*m[9]),
                    (float)Math.sqrt(m[2]*m[2]+m[6]*m[6]+m[10]*m[10]));
            similarity=Math.abs(scale.x-scale.y)<.00001f&&Math.abs(scale.y-scale.z)<.00001f
                    &&Math.abs(m[0]*m[1]+m[4]*m[5]+m[8]*m[9])<.00001f
                    &&Math.abs(m[0]*m[2]+m[4]*m[6]+m[8]*m[10])<.00001f
                    &&Math.abs(m[1]*m[2]+m[5]*m[6]+m[9]*m[10])<.00001f;
        }
        float hit(Vector3 from,Vector3 to,float radius,Vector3 normal) {
            delta.set(to).sub(from);margin.set(radius,radius,radius);
            if(entry(bounds,from,delta,margin)<0)return -1;
            start.set(from);localStart.set(from).mul(inverse);localDelta.set(to).mul(inverse).sub(localStart);
            margin.set(scale).scl(radius);
            return surfaces.hit(this,radius,normal);
        }
        float nearest(Vector3 point,float distance,Vector3 normal) {
            margin.set(distance,distance,distance);
            if(entry(bounds,point,Vector3.Zero,margin)<0)return distance;
            start.set(point);localStart.set(point).mul(inverse);
            return surfaces.nearest(this,distance,normal);
        }
    }
    static float firstHit(List<Placed> obstacles,Vector3 start,Vector3 end,float radius,Vector3 normal) {
        float first=-1;
        for(Placed obstacle:obstacles) {
            float hit=obstacle.hit(start,end,radius,null);
            if(hit>=0&&(first<0||hit<first)) {
                first=hit;if(normal!=null)obstacle.hit(start,end,radius,normal);
            }
        }
        return first;
    }

    /** A small per-frame broadphase for the currently submitted objects and node transforms. */
    static final class Index {
        private final BoundingBox bounds=new BoundingBox().inf();
        private final Index left,right;
        private final Placed object;
        private final Vector3 delta=new Vector3(),margin=new Vector3();
        Index(List<Placed> objects) {
            objects=new ArrayList<>(objects);
            for(Placed placed:objects)bounds.ext(placed.bounds);
            object=objects.size()==1?objects.get(0):null;
            if(objects.size()<=1){left=right=null;return;}
            int axis=bounds.getWidth()>bounds.getHeight()?0:1;
            if(bounds.getDepth()>(axis==0?bounds.getWidth():bounds.getHeight()))axis=2;
            final int split=axis;
            objects.sort(Comparator.comparingDouble(p -> split==0?p.bounds.min.x+p.bounds.max.x
                    :split==1?p.bounds.min.y+p.bounds.max.y:p.bounds.min.z+p.bounds.max.z));
            int middle=objects.size()/2;
            left=new Index(objects.subList(0,middle));right=new Index(objects.subList(middle,objects.size()));
        }
        float hit(Vector3 start,Vector3 end,float radius,Vector3 normal) {
            delta.set(end).sub(start);margin.set(radius,radius,radius);
            if(entry(bounds,start,delta,margin)<0)return -1;
            if(object!=null)return object.hit(start,end,radius,normal);
            if(left==null)return -1;
            float a=left.hit(start,end,radius,normal),b=right.hit(start,end,radius,null);
            return b>=0&&(a<0||b<a)?(normal==null?b:right.hit(start,end,radius,normal)):a;
        }
        void nearby(Vector3 point,float radius,List<Placed> out) {
            if(point.x<bounds.min.x-radius||point.x>bounds.max.x+radius
                    ||point.y<bounds.min.y-radius||point.y>bounds.max.y+radius
                    ||point.z<bounds.min.z-radius||point.z>bounds.max.z+radius)return;
            if(object!=null)out.add(object);
            else if(left!=null){left.nearby(point,radius,out);right.nearby(point,radius,out);}
        }
    }

    /** Sphere versus triangle face, three edge capsules, and their end caps. No bounding-box false contacts. */
    private static final class TriangleOps {
        final Vector3 ab=new Vector3(),ac=new Vector3(),ap=new Vector3(),bp=new Vector3(),cp=new Vector3();
        final Vector3 n=new Vector3(),center=new Vector3(),contact=new Vector3(),ray=new Vector3(),edge=new Vector3(),offset=new Vector3();
        float best;
        void closest(Vector3 p,Vector3 a,Vector3 b,Vector3 c,Vector3 out) {
            ab.set(b).sub(a);ac.set(c).sub(a);ap.set(p).sub(a);
            float d1=ab.dot(ap),d2=ac.dot(ap);
            if(d1<=0&&d2<=0){out.set(a);return;}
            bp.set(p).sub(b);float d3=ab.dot(bp),d4=ac.dot(bp);
            if(d3>=0&&d4<=d3){out.set(b);return;}
            float vc=d1*d4-d3*d2;
            if(vc<=0&&d1>=0&&d3<=0){out.set(a).mulAdd(ab,d1/(d1-d3));return;}
            cp.set(p).sub(c);float d5=ab.dot(cp),d6=ac.dot(cp);
            if(d6>=0&&d5<=d6){out.set(c);return;}
            float vb=d5*d2-d1*d6;
            if(vb<=0&&d2>=0&&d6<=0){out.set(a).mulAdd(ac,d2/(d2-d6));return;}
            float va=d3*d6-d5*d4;
            if(va<=0&&d4-d3>=0&&d5-d6>=0){out.set(b).mulAdd(edge.set(c).sub(b),(d4-d3)/((d4-d3)+(d5-d6)));return;}
            float sum=va+vb+vc;
            if(Math.abs(sum)<1e-12f){out.set(a);return;}
            out.set(a).mulAdd(ab,vb/sum).mulAdd(ac,vc/sum);
        }
        float sweep(Vector3 p,Vector3 delta,Vector3 a,Vector3 b,Vector3 c,float radius,Vector3 normal) {
            closest(p,a,b,c,contact);
            if(p.dst2(contact)<=radius*radius+1e-9f) {
                if(normal!=null)normal.set(p).sub(contact).nor();return 0;
            }
            float length=delta.len();if(length<1e-8f)return -1;
            ray.set(delta).scl(1/length);best=Float.POSITIVE_INFINITY;
            n.set(b).sub(a).crs(ac.set(c).sub(a)).nor();
            float denominator=ray.dot(n),distance=offset.set(p).sub(a).dot(n);
            if(Math.abs(denominator)>1e-7f) for(int sign=-1;sign<=1;sign+=2) {
                float t=(sign*radius-distance)/denominator;
                if(t<0||t>length||t>=best)continue;
                center.set(p).mulAdd(ray,t);contact.set(center).mulAdd(n,-sign*radius);
                closest(contact,a,b,c,ap);
                if(ap.dst2(contact)<1e-8f){best=t;if(normal!=null)normal.set(n).scl(sign);}
            }
            capsule(p,a,b,radius,length,normal);
            capsule(p,b,c,radius,length,normal);
            capsule(p,c,a,radius,length,normal);
            return best<=length?best/length:-1;
        }
        void capsule(Vector3 p,Vector3 a,Vector3 b,float radius,float length,Vector3 normal) {
            edge.set(b).sub(a);offset.set(p).sub(a);
            float ee=edge.len2(),ed=edge.dot(ray),eo=edge.dot(offset),ro=ray.dot(offset);
            float aa=ee-ed*ed,bb=ee*ro-eo*ed,cc=ee*(offset.len2()-radius*radius)-eo*eo;
            float discriminant=bb*bb-aa*cc;
            if(aa>1e-8f&&discriminant>=0) {
                float t=(-bb-(float)Math.sqrt(discriminant))/aa,y=eo+t*ed;
                if(t>=0&&t<=length&&t<best&&y>0&&y<ee) {
                    best=t;if(normal!=null)normal.set(p).mulAdd(ray,t).sub(contact.set(a).mulAdd(edge,y/ee)).nor();
                }
            }
            sphere(p,a,radius,length,normal);sphere(p,b,radius,length,normal);
        }
        void sphere(Vector3 p,Vector3 center,float radius,float length,Vector3 normal) {
            offset.set(p).sub(center);float b=offset.dot(ray),c=offset.len2()-radius*radius,h=b*b-c;
            if(h<0)return;
            float t=-b-(float)Math.sqrt(h);
            if(t>=0&&t<=length&&t<best){best=t;if(normal!=null)normal.set(p).mulAdd(ray,t).sub(center).nor();}
        }
    }
}
