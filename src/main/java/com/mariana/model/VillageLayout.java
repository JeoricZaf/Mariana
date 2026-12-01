package com.mariana.model;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/** Trintsera landing plan in metres. East (+X) is toward the bay, north is -Z. */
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
    private static final Ground TERRAIN = loadGround();
    public static final float FORESHORE_WIDTH = (GROUND[0] + .13f) / FORESHORE[0];

    public static final Point LANDING = point(PLAN.getProperty("landing"));
    public static final Point SHOP = point(PLAN.getProperty("shop"));
    public static final Point MOORING = point(PLAN.getProperty("mooring"));
    public static final Point NEARBY_BOAT_MOORING = point(PLAN.getProperty("nearbyBoatMooring"));
    public static final float MOORING_YAW = Float.parseFloat(PLAN.getProperty("mooringYaw"));
    public static final float LANDING_YAW = Float.parseFloat(PLAN.getProperty("landingYaw"));
    public static final LightPosition SHED_LIGHT = light(PLAN.getProperty("lamp"));
    public static final float REACH = Float.parseFloat(PLAN.getProperty("reach"));
    public static final List<Point> SHORE = points("shore");
    public static final List<Point> WALK_AREA = points("walkArea");
    // The nipa eaves need clearance beside the family home.
    public static final float NIPA_SHELTER_SHIFT_Z = -1.55f;
    public static final List<Footprint> BUILDINGS = footprints("buildings").stream()
        .map(f -> f.x == -22f && f.z == 13.5f
            ? new Footprint(f.x, f.z + NIPA_SHELTER_SHIFT_Z, f.width, f.length)
            : f)
        .toList();
    public static final List<Footprint> FENCES = footprints("fences");
    public static final List<Footprint> SHED_POSTS = footprints("shedPosts");

    private static Properties loadPlan() {
        try (var input = VillageLayout.class.getResourceAsStream("/models/trintsera/layout.properties")) {
            if (input == null) throw new IllegalStateException("Missing Trintsera layout");
            Properties result = new Properties();
            result.load(input);
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read Trintsera layout", e);
        }
    }

    private static float[] numbers(String row, int length) {
        if (row == null) throw new IllegalArgumentException("Missing Trintsera tuple");
        String[] values = row.split(",");
        if (values.length != length) throw new IllegalArgumentException("Invalid Trintsera tuple: " + row);
        float[] result = new float[length];
        for (int i = 0; i < length; i++) {
            result[i] = Float.parseFloat(values[i]);
            if (!Float.isFinite(result[i])) throw new IllegalArgumentException("Nonfinite Trintsera tuple: " + row);
        }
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
        if (PLAN.getProperty(key).isBlank()) return List.of();
        return Arrays.stream(PLAN.getProperty(key).split(";")).map(VillageLayout::point).toList();
    }

    private static List<Footprint> footprints(String key) {
        if (PLAN.getProperty(key).isBlank()) return List.of();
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
        return TERRAIN.height(x, z, shoreX(z));
    }

    private static Ground loadGround() {
        String resource = PLAN.getProperty("heightGrid");
        if (resource == null) return new Ground(PLAN, null);
        try (var input = VillageLayout.class.getResourceAsStream("/models/trintsera/" + resource)) {
            if (input == null) throw new IllegalArgumentException("Missing height grid: " + resource);
            return new Ground(PLAN, input);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read height grid", e);
        }
    }

    /** Optional terrain surface, also constructible from streams for formula/grid regression checks. */
    static final class Ground {
        private final float[] formula;
        private final HeightGrid grid;

        Ground(Properties plan, InputStream samples) {
            formula = numbers(plan.getProperty("ground"), 4);
            grid = samples == null ? null : new HeightGrid(samples);
        }

        float height(float x, float z, float shore) {
            float inland = Math.max(0, shore - x);
            float base = formula[0] + Math.min(formula[2], inland * formula[1]);
            if (grid == null) return base;
            // One metre of smooth blending meets the unchanged foreshore at the beach lip.
            float t = Math.min(1, inland);
            return base + (grid.sample(x, z) - base) * t * t * (3 - 2 * t);
        }
    }

    /** CSV: x origin,z origin,spacing,x count,z count; then z-major rows of metre samples. */
    static final class HeightGrid {
        private final float x0, z0, spacing;
        private final int nx, nz;
        private final float[][] heights;

        HeightGrid(InputStream input) {
            try {
                var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
                float[] header = numbers(reader.readLine(), 5);
                x0 = header[0]; z0 = header[1]; spacing = header[2];
                nx = (int)header[3]; nz = (int)header[4];
                if (spacing <= 0 || nx < 2 || nz < 2 || nx != header[3] || nz != header[4]
                        || (long)nx * nz > 1_000_000
                        || !Float.isFinite(x0 + spacing * (nx - 1)) || !Float.isFinite(z0 + spacing * (nz - 1)))
                    throw new IllegalArgumentException("Invalid height grid dimensions");
                heights = new float[nz][];
                for (int z = 0; z < nz; z++) {
                    String row = reader.readLine();
                    if (row == null) throw new IllegalArgumentException("Missing height grid row " + z);
                    heights[z] = numbers(row, nx);
                }
                if (reader.lines().anyMatch(row -> !row.isBlank())) throw new IllegalArgumentException("Extra height grid rows");
            } catch (IOException e) {
                throw new IllegalArgumentException("Cannot read height grid", e);
            }
        }

        float sample(float x, float z) {
            // Clamp outside the measured rectangle, avoiding a height step at its edges.
            float gx = Math.max(0, Math.min(nx - 1, (x - x0) / spacing));
            float gz = Math.max(0, Math.min(nz - 1, (z - z0) / spacing));
            int ix = Math.min(nx - 2, (int)gx), iz = Math.min(nz - 2, (int)gz);
            float tx = gx - ix, tz = gz - iz;
            float a = heights[iz][ix] + tx * (heights[iz][ix + 1] - heights[iz][ix]);
            float b = heights[iz + 1][ix] + tx * (heights[iz + 1][ix + 1] - heights[iz + 1][ix]);
            return a + tz * (b - a);
        }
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
        return move(start, dx, dz, (fromX, fromZ, x, z) -> true);
    }

    @FunctionalInterface
    interface Passage { boolean allows(float fromX, float fromZ, float x, float z); }

    static Point move(Point start, float dx, float dz, Passage passage) {
        if (!walkable(start.x, start.z) || !Float.isFinite(dx) || !Float.isFinite(dz)) return start;
        dx = Math.max(-20, Math.min(20, dx));
        dz = Math.max(-20, Math.min(20, dz));
        int steps = Math.max(1, (int)Math.ceil(Math.max(Math.abs(dx), Math.abs(dz)) / .03f));
        float x = start.x, z = start.z;
        for (int i = 0; i < steps; i++) {
            float nextX = x+dx/steps, nextZ = z+dz/steps;
            if (walkable(nextX,nextZ) && passage.allows(x,z,nextX,nextZ)) {
                x = nextX;
                z = nextZ;
            } else {
                if (walkable(nextX,z) && passage.allows(x,z,nextX,z)) x = nextX;
                if (walkable(x,nextZ) && passage.allows(x,z,x,nextZ)) z = nextZ;
            }
        }
        return new Point(x, z);
    }
}
