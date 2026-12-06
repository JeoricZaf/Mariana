package com.mariana.render;

import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.VertexAttributes.Usage;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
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
 * The Day 5 radio hatch lid: the three middle floor planks, sawn across at both ends, with the same
 * vertices, UVs and materials as the deck. Its long sides are the planks' own seams. The sea has
 * knocked it loose: it slid forward along the planks, its near end riding up on the rim, and a dark
 * crack opens behind it.
 */
final class RadioHatchLid {
    /** Lift over the planks against depth fighting, in metres; the opening sits below it. */
    static final float LIFT = .005f;
    private static final float OPENING_LIFT = .002f;
    private static final float FLOOR_BAND = .06f;
    /** How far the loose lid slid along the planks and rides up on the near rim, in metres. */
    static final float SLIDE = .014f, RIDE = .018f;
    /** Board thickness along the lid's sawn ends, and how deep its plank seams look, in metres. */
    private static final float THICKNESS = .055f, SEAM_DEPTH = .004f;

    private RadioHatchLid() { }

    /** Deck-local lid built from {@code boat}, which renders rotated 180 degrees about Y. */
    static Model build(ModelInstance boat) {
        Map<Material, List<float[]>> triangles = new IdentityHashMap<>();
        Map<Material, VertexAttributes> layouts = new IdentityHashMap<>();
        Matrix4 toDeck = new Matrix4();
        for (Node node : boat.nodes) collect(node, toDeck, triangles, layouts);
        if (triangles.isEmpty()) throw new IllegalStateException("No boat floor under the radio hatch");
        Matrix4 loose = loose();
        var builder = new ModelBuilder();
        builder.begin();
        int index = 0;
        for (var entry : triangles.entrySet()) {
            VertexAttributes attributes = layouts.get(entry.getKey());
            for (float[] polygon : entry.getValue())
                for (int c = 0; c < polygon.length / (attributes.vertexSize / 4); c++)
                    transform(polygon, c * (attributes.vertexSize / 4), attributes, loose);
            part(builder, "radio-hatch-" + index++, attributes, entry.getValue(), entry.getKey());
        }
        edges(builder, loose);
        opening(builder, loose);
        return builder.end();
    }

    /** Deck-space placement of the knocked-loose lid, from where it was cut. */
    static Matrix4 loose() {
        float hz = BoatDeck.RADIO_HATCH_HALF_Z, cz = BoatDeck.RADIO_HATCH_Z, y = BoatDeck.FLOOR_Y;
        float tilt = (float)Math.toDegrees(Math.asin(RIDE / (2 * hz)));
        return new Matrix4().translate(0, y + LIFT, cz - SLIDE)
            // Hinged on the far (+Z) edge, so the near edge lifts.
            .translate(0, 0, hz).rotate(Vector3.X, tilt).translate(0, 0, -hz)
            .translate(0, -y, -cz);
    }

    /** The lid's sawn ends: a board's thickness hanging under them, into the opening or onto the rim. */
    private static void edges(ModelBuilder builder, Matrix4 loose) {
        float top = BoatDeck.FLOOR_Y;
        var wood = new Material("radio-hatch-edge", ColorAttribute.createDiffuse(Color.valueOf("6a5f50")),
            IntAttribute.createCullFace(GL20.GL_NONE));
        var part = builder.part("radio-hatch-edge", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal, wood);
        float hx = BoatDeck.RADIO_HATCH_HALF_X, hz = BoatDeck.RADIO_HATCH_HALF_Z, cz = BoatDeck.RADIO_HATCH_Z;
        float[][] corners = {{-hx, cz - hz}, {hx, cz - hz}, {hx, cz + hz}, {-hx, cz + hz}};
        float[][] outward = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        // The long sides are the planks' own rounded edges; only the cross cuts show end grain.
        for (int i = 0; i < 4; i += 2) {
            float[] a = corners[i], b = corners[(i + 1) % 4];
            Vector3 aTop = new Vector3(a[0], top, a[1]).mul(loose), bTop = new Vector3(b[0], top, b[1]).mul(loose);
            Vector3 aLow = new Vector3(a[0], top - THICKNESS, a[1]).mul(loose);
            Vector3 bLow = new Vector3(b[0], top - THICKNESS, b[1]).mul(loose);
            Vector3 normal = new Vector3(outward[i][0], 0, outward[i][1]).rot(loose).nor();
            part.rect(aLow, bLow, bTop, aTop, normal);
        }
        // What the deck's own plank seams show, under the lid's seams.
        var under = new Material("radio-hatch-seams", ColorAttribute.createDiffuse(Color.valueOf("2a241d")),
            IntAttribute.createCullFace(GL20.GL_NONE));
        var seams = builder.part("radio-hatch-seams", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal, under);
        Vector3[] floor = new Vector3[4];
        for (int i = 0; i < 4; i++) floor[i] = new Vector3(corners[i][0], top - SEAM_DEPTH, corners[i][1]).mul(loose);
        seams.rect(floor[0], floor[3], floor[2], floor[1], new Vector3(0, 1, 0).rot(loose).nor());
    }

    /** The dark hole left in the footprint where the lid slid away from it. */
    private static void opening(ModelBuilder builder, Matrix4 loose) {
        var dark = new Material("radio-hatch-opening", ColorAttribute.createDiffuse(Color.valueOf("0b0806")),
            IntAttribute.createCullFace(GL20.GL_NONE));
        var part = builder.part("radio-hatch-opening", GL20.GL_TRIANGLES, Usage.Position | Usage.Normal, dark);
        float hx = BoatDeck.RADIO_HATCH_HALF_X, hz = BoatDeck.RADIO_HATCH_HALF_Z, cz = BoatDeck.RADIO_HATCH_Z;
        float y = BoatDeck.FLOOR_Y + OPENING_LIFT;
        float[] lid = new float[8];
        float[][] corners = {{-hx, cz - hz}, {hx, cz - hz}, {hx, cz + hz}, {-hx, cz + hz}};
        for (int i = 0; i < 4; i++) {
            Vector3 corner = new Vector3(corners[i][0], BoatDeck.FLOOR_Y, corners[i][1]).mul(loose);
            lid[2 * i] = corner.x;
            lid[2 * i + 1] = corner.z;
        }
        float[] remaining = {-hx, cz - hz, hx, cz - hz, hx, cz + hz, -hx, cz + hz};
        // Footprint minus the lid's outline, as disjoint convex pieces: outside each lid edge in turn.
        for (int i = 0; i < 4 && remaining != null; i++) {
            float ax = lid[2 * i], az = lid[2 * i + 1], bx = lid[(2 * i + 2) % 8], bz = lid[(2 * i + 3) % 8];
            float[] piece = halfPlane(remaining, ax, az, bx, bz, false);
            remaining = halfPlane(remaining, ax, az, bx, bz, true);
            if (piece == null) continue;
            short first = -1;
            for (int k = 0; k < piece.length / 2; k++) {
                short v = part.vertex(piece[2 * k], y, piece[2 * k + 1], 0, 1, 0);
                if (k == 0) first = v;
                else if (k >= 2) part.index(first, (short)(v - 1), v);
            }
        }
    }

    /** Clips an XZ polygon to the left ({@code inside}) or right of the line a to b. */
    private static float[] halfPlane(float[] polygon, float ax, float az, float bx, float bz, boolean inside) {
        int count = polygon.length / 2;
        var kept = new ArrayList<float[]>();
        float sign = inside ? 1 : -1;
        for (int i = 0; i < count; i++) {
            float px = polygon[2 * i], pz = polygon[2 * i + 1];
            float qx = polygon[(2 * i + 2) % polygon.length], qz = polygon[(2 * i + 3) % polygon.length];
            float dp = sign * ((bx - ax) * (pz - az) - (bz - az) * (px - ax));
            float dq = sign * ((bx - ax) * (qz - az) - (bz - az) * (qx - ax));
            if (dp >= 0) kept.add(new float[] {px, pz});
            if (dp >= 0 != dq >= 0) {
                float t = dp / (dp - dq);
                kept.add(new float[] {px + (qx - px) * t, pz + (qz - pz) * t});
            }
        }
        if (kept.size() < 3) return null;
        float[] result = new float[kept.size() * 2];
        for (int i = 0; i < kept.size(); i++) {
            result[2 * i] = kept.get(i)[0];
            result[2 * i + 1] = kept.get(i)[1];
        }
        // Slivers thinner than a hair are not worth drawing.
        float area = 0;
        for (int i = 0; i < kept.size(); i++)
            area += result[2 * i] * result[(2 * i + 3) % result.length] - result[(2 * i + 2) % result.length] * result[2 * i + 1];
        return Math.abs(area) * .5f < 1e-6f ? null : result;
    }

    private static void part(ModelBuilder builder, String id, VertexAttributes attributes,
                             List<float[]> polygons, Material material) {
        int stride = attributes.vertexSize / 4;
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
        builder.part(id, mesh, GL20.GL_TRIANGLES, material);
    }

    /** Collects the floor boards inside the footprint: tops, rounded edges, sides and undersides. */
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
                int p = position.offset / 4;
                if (!inFloor(polygon, stride, p)) continue;
                float hx = BoatDeck.RADIO_HATCH_HALF_X, hz = BoatDeck.RADIO_HATCH_HALF_Z, cz = BoatDeck.RADIO_HATCH_Z;
                float[] clipped = clip(polygon, stride, p, -hx, hx, cz - hz, cz + hz);
                if (clipped == null) continue;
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

    /** A face of the floor boards: every corner within a board's depth of the deck's top. */
    private static boolean inFloor(float[] tri, int stride, int p) {
        for (int c = 0; c < 3; c++)
            if (Math.abs(tri[c * stride + p + 1] - BoatDeck.FLOOR_Y) > FLOOR_BAND) return false;
        return true;
    }

    /** Sutherland-Hodgman against an XZ rectangle, interpolating every vertex component. */
    private static float[] clip(float[] polygon, int stride, int p, float minX, float maxX, float minZ, float maxZ) {
        polygon = clipAxis(polygon, stride, p, 1, minX);
        polygon = clipAxis(polygon, stride, p, -1, -maxX);
        polygon = clipAxis(polygon, stride, p + 2, 1, minZ);
        polygon = clipAxis(polygon, stride, p + 2, -1, -maxZ);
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
