package com.fifthtide.model;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/** Malitbog landing plan in metres. East (+X) is toward the bay, north is -Z. */
public final class VillageLayout {
    private VillageLayout() {}

    public record Point(float x, float z) {
        public boolean near(Point other, float radius) {
            return Math.hypot(other.x - x, other.z - z) <= radius;
        }
    }

    public record LightPosition(float x, float y, float z) {}

    public record Footprint(float x, float z, float width, float length) {
        boolean blocks(float px, float pz) {
            return Math.abs(px - x) < width / 2 + .23f && Math.abs(pz - z) < length / 2 + .23f;
        }
    }

    private static final Properties PLAN = loadPlan();
    private static final float[] GROUND = numbers(PLAN.getProperty("ground"), 4);
    private static final float[] FORESHORE = numbers(PLAN.getProperty("foreshore"), 4);
    public static final float FORESHORE_WIDTH = (GROUND[0] + .13f) / FORESHORE[0];

    public static final Point LANDING = point(PLAN.getProperty("landing"));
    public static final Point SHOP = point(PLAN.getProperty("shop"));
    public static final Point DEPARTURE = point(PLAN.getProperty("departure"));
    public static final Point MOORING = point(PLAN.getProperty("mooring"));
    public static final float MOORING_YAW = Float.parseFloat(PLAN.getProperty("mooringYaw"));
    public static final float LANDING_YAW = Float.parseFloat(PLAN.getProperty("landingYaw"));
    public static final LightPosition SHED_LIGHT = light(PLAN.getProperty("lamp"));
    public static final float REACH = Float.parseFloat(PLAN.getProperty("reach"));
    public static final List<Point> SHORE = points("shore");
    public static final List<Point> WALK_AREA = points("walkArea");
    public static final List<Footprint> BUILDINGS = footprints("buildings");
    public static final List<Footprint> FENCES = footprints("fences");
    public static final List<Footprint> SHED_POSTS = footprints("shedPosts");

    private static Properties loadPlan() {
        try (var input = VillageLayout.class.getResourceAsStream("/models/malitbog/layout.properties")) {
            if (input == null) throw new IllegalStateException("Missing Malitbog layout");
            Properties result = new Properties();
            result.load(input);
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read Malitbog layout", e);
        }
    }

    private static float[] numbers(String row, int length) {
        String[] values = row.split(",");
        if (values.length != length) throw new IllegalArgumentException("Invalid Malitbog tuple: " + row);
        float[] result = new float[length];
        for (int i = 0; i < length; i++) result[i] = Float.parseFloat(values[i]);
        return result;
    }

    private static Point point(String row) {
        float[] p = numbers(row, 2);
        return new Point(p[0], p[1]);
    }

    private static LightPosition light(String row) {
        float[] p = numbers(row, 3);
        return new LightPosition(p[0], p[1], p[2]);
    }

    private static List<Point> points(String key) {
        return Arrays.stream(PLAN.getProperty(key).split(";")).map(VillageLayout::point).toList();
    }

    private static List<Footprint> footprints(String key) {
        return Arrays.stream(PLAN.getProperty(key).split(";")).map(row -> {
            float[] f = numbers(row, 4);
            return new Footprint(f[0], f[1], f[2], f[3]);
        }).toList();
    }

    public static Point enter(GameSession game) {
        if (game.phase() != GameSession.Phase.SHOP) throw new IllegalStateException("Landing requires a settled day");
        return LANDING;
    }

    public static float shoreX(float z) {
        for (int i = 1; i < SHORE.size(); i++) {
            Point b = SHORE.get(i);
            Point a = SHORE.get(i - 1);
            if (z <= b.z) {
                float t = Math.max(0, (z - a.z) / (b.z - a.z));
                return a.x + t * (b.x - a.x);
            }
        }
        return SHORE.get(SHORE.size() - 1).x;
    }

    public static float ground(float x, float z) {
        return GROUND[0] + Math.min(GROUND[2], Math.max(0, shoreX(z) - x) * GROUND[1]);
    }

    /** Terrain height at distance d from the beach lip, positive toward the bay. */
    public static float foreshoreHeight(float d, float z) {
        if (d <= 0) return ground(shoreX(z) + d, z);
        // Stays gentle below sea level so cusps can move the waterline instead of being pinned at a slope break.
        float base = GROUND[0] - FORESHORE[0] * Math.min(d, FORESHORE[3]) - FORESHORE[1] * Math.max(0, d - FORESHORE[3]);
        float cusp = FORESHORE[2] * (float)(.6 * Math.sin(z * .33 + .7) + .4 * Math.sin(z * .47 + 2.1));
        float t = Math.min(1, d / 1.5f);
        return base + cusp * t * t * (3 - 2 * t);
    }

    public static boolean walkable(float x, float z) {
        if (x > shoreX(z) - GROUND[3]) return false;
        boolean inside = false;
        for (int i = 0, j = WALK_AREA.size() - 1; i < WALK_AREA.size(); j = i++) {
            Point a = WALK_AREA.get(i), b = WALK_AREA.get(j);
            if ((a.z > z) != (b.z > z) && x < (b.x-a.x)*(z-a.z)/(b.z-a.z)+a.x) inside = !inside;
        }
        if (!inside) return false;
        for (Footprint house : BUILDINGS) if (house.blocks(x, z)) return false;
        for (Footprint fence : FENCES) if (fence.blocks(x, z)) return false;
        for (Footprint post : SHED_POSTS) if (post.blocks(x, z)) return false;
        return true;
    }

    public static Point move(Point start, float dx, float dz) {
        if (!walkable(start.x, start.z) || !Float.isFinite(dx) || !Float.isFinite(dz)) return start;
        dx = Math.max(-20, Math.min(20, dx));
        dz = Math.max(-20, Math.min(20, dz));
        int steps = Math.max(1, (int)Math.ceil(Math.max(Math.abs(dx), Math.abs(dz)) / .08f));
        float x = start.x, z = start.z;
        for (int i = 0; i < steps; i++) {
            if (walkable(x + dx / steps, z)) x += dx / steps;
            if (walkable(x, z + dz / steps)) z += dz / steps;
        }
        return new Point(x, z);
    }
}
