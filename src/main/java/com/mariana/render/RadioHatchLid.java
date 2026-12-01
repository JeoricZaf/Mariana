package com.mariana.render;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.model.NodePart;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.mariana.model.BoatDeck;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Day 5 radio hatch lid, cut from the bangka's own floor planks: the same vertices, UVs and
 * materials, clipped to the hatch footprint and lifted a hair. It lies flush and reads as deck.
 */
final class RadioHatchLid {
    /** Lift over the planks against depth fighting, in metres. */
    static final float LIFT = .003f;
    private static final float FLOOR_BAND = .06f;

    private RadioHatchLid() { }

    /** Deck-local lid built from {@code boat}, which renders rotated 180 degrees about Y. */
    static Model build(ModelInstance boat) {
        Map<Material, List<float[]>> triangles = new IdentityHashMap<>();
        Map<Material, VertexAttributes> layouts = new IdentityHashMap<>();
        Matrix4 toDeck = new Matrix4();
        for (Node node : boat.nodes) collect(node, toDeck, triangles, layouts);
        if (triangles.isEmpty()) throw new IllegalStateException("No boat floor under the radio hatch");
        var builder = new ModelBuilder();
        builder.begin();
        int index = 0;
        for (var entry : triangles.entrySet()) {
            VertexAttributes attributes = layouts.get(entry.getKey());
            int stride = attributes.vertexSize / 4;
            List<float[]> polygons = entry.getValue();
            int vertices = 0, indices = 0;
            for (float[] polygon : polygons) {
                int count = polygon.length / stride;
                vertices += count;
                indices += 3 * (count - 2);
            }
            float[] vertexData = new float[vertices * stride];
            short[] indexData = new short[indices];
            int v = 0, i = 0;
            for (float[] polygon : polygons) {
                int count = polygon.length / stride;
                System.arraycopy(polygon, 0, vertexData, v * stride, polygon.length);
                for (int k = 1; k + 1 < count; k++) {
                    indexData[i++] = (short)v;
                    indexData[i++] = (short)(v + k);
                    indexData[i++] = (short)(v + k + 1);
                }
                v += count;
            }
            var mesh = new Mesh(true, vertices, indices, attributes);
            mesh.setVertices(vertexData);
            mesh.setIndices(indexData);
            builder.part("radio-hatch-" + index++, mesh, GL20.GL_TRIANGLES, entry.getKey());
        }
        return builder.end();
    }

    private static void collect(Node node, Matrix4 toDeck, Map<Material, List<float[]>> out,
                                Map<Material, VertexAttributes> layouts) {
        // The boat instance is drawn rotated 180 degrees about Y; the lid is drawn in plain deck space.
        toDeck.idt().rotate(Vector3.Y, 180).mul(node.globalTransform);
        for (NodePart part : node.parts) {
            if (!part.enabled || part.meshPart.primitiveType != GL20.GL_TRIANGLES) continue;
            Mesh mesh = part.meshPart.mesh;
            VertexAttributes attributes = mesh.getVertexAttributes();
            VertexAttribute position = attributes.findByUsage(Usage.Position);
            if (position == null || mesh.getNumIndices() == 0) continue;
            int stride = attributes.vertexSize / 4;
            float[] vertices = new float[mesh.getNumVertices() * stride];
            mesh.getVertices(vertices);
            short[] indices = new short[mesh.getNumIndices()];
            mesh.getIndices(indices);
            int first = part.meshPart.offset, last = first + part.meshPart.size;
            for (int t = first; t + 2 < last; t += 3) {
                float[] polygon = new float[3 * stride];
                for (int c = 0; c < 3; c++) {
                    int source = (indices[t + c] & 0xffff) * stride;
                    System.arraycopy(vertices, source, polygon, c * stride, stride);
                    transform(polygon, c * stride, attributes, toDeck);
                }
                if (!floorFacing(polygon, stride, position.offset / 4)) continue;
                float[] clipped = clip(polygon, stride, position.offset / 4);
                if (clipped == null) continue;
                for (int c = 0; c < clipped.length / stride; c++) clipped[c * stride + position.offset / 4 + 1] += LIFT;
                out.computeIfAbsent(part.material, key -> new ArrayList<>()).add(clipped);
                layouts.put(part.material, attributes);
            }
        }
        for (Node child : node.getChildren()) collect(child, toDeck, out, layouts);
    }

    private static final Vector3 scratch = new Vector3();

    private static void transform(float[] vertex, int at, VertexAttributes attributes, Matrix4 toDeck) {
        for (VertexAttribute attribute : attributes) {
            int o = at + attribute.offset / 4;
            boolean point = attribute.usage == Usage.Position;
            boolean direction = attribute.usage == Usage.Normal || attribute.usage == Usage.Tangent
                || attribute.usage == Usage.BiNormal;
            if (!point && !direction || attribute.numComponents < 3) continue;
            scratch.set(vertex[o], vertex[o + 1], vertex[o + 2]);
            if (point) scratch.mul(toDeck); else scratch.rot(toDeck).nor();
            vertex[o] = scratch.x; vertex[o + 1] = scratch.y; vertex[o + 2] = scratch.z;
        }
    }

    /** An upward plank top at floor height whose footprint touches the hatch. */
    private static boolean floorFacing(float[] tri, int stride, int p) {
        float ax = tri[p], ay = tri[p + 1], az = tri[p + 2];
        float bx = tri[stride + p] - ax, by = tri[stride + p + 1] - ay, bz = tri[stride + p + 2] - az;
        float cx = tri[2 * stride + p] - ax, cy = tri[2 * stride + p + 1] - ay, cz = tri[2 * stride + p + 2] - az;
        float nx = by * cz - bz * cy, ny = bz * cx - bx * cz, nz = bx * cy - by * cx;
        float length = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (!(length > 1e-9f) || ny < .95f * length) return false;
        for (int c = 0; c < 3; c++)
            if (Math.abs(tri[c * stride + p + 1] - BoatDeck.FLOOR_Y) > FLOOR_BAND) return false;
        return true;
    }

    /** Sutherland-Hodgman against the hatch rectangle in XZ, interpolating every vertex component. */
    private static float[] clip(float[] polygon, int stride, int p) {
        float hx = BoatDeck.RADIO_HATCH_HALF_X, hz = BoatDeck.RADIO_HATCH_HALF_Z, cz = BoatDeck.RADIO_HATCH_Z;
        polygon = clipAxis(polygon, stride, p, 1, -hx);
        polygon = clipAxis(polygon, stride, p, -1, -hx);
        polygon = clipAxis(polygon, stride, p + 2, 1, cz - hz);
        polygon = clipAxis(polygon, stride, p + 2, -1, -(cz + hz));
        return polygon == null || polygon.length / stride < 3 ? null : polygon;
    }

    /** Keep the side where {@code sign * value >= bound}. */
    private static float[] clipAxis(float[] polygon, int stride, int component, float sign, float bound) {
        if (polygon == null) return null;
        int count = polygon.length / stride;
        var kept = new ArrayList<float[]>();
        for (int i = 0; i < count; i++) {
            int a = i * stride, b = ((i + 1) % count) * stride;
            float da = sign * polygon[a + component] - bound, db = sign * polygon[b + component] - bound;
            if (da >= 0) kept.add(slice(polygon, a, stride));
            if (da >= 0 != db >= 0) {
                float t = da / (da - db);
                float[] vertex = new float[stride];
                for (int k = 0; k < stride; k++) vertex[k] = polygon[a + k] + (polygon[b + k] - polygon[a + k]) * t;
                kept.add(vertex);
            }
        }
        if (kept.size() < 3) return null;
        float[] result = new float[kept.size() * stride];
        for (int i = 0; i < kept.size(); i++) System.arraycopy(kept.get(i), 0, result, i * stride, stride);
        return result;
    }

    private static float[] slice(float[] source, int at, int stride) {
        float[] vertex = new float[stride];
        System.arraycopy(source, at, vertex, 0, stride);
        return vertex;
    }
}
