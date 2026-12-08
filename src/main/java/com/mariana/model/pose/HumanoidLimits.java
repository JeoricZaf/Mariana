package com.mariana.model.pose;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** The parsed biomechanical limits config ({@code animation/humanoid-limits.json}). */
public final class HumanoidLimits {
    public static final String RESOURCE = "/animation/humanoid-limits.json";
    static final String SCHEMA = "mariana-humanoid-limits/1";
    final Map<String, Object> root;

    private HumanoidLimits(Map<String, Object> root) {
        if (!SCHEMA.equals(root.get("schema"))) throw new IllegalArgumentException("humanoid limits: schema must be " + SCHEMA);
        this.root = root;
    }

    private static HumanoidLimits shipped;

    /** The shipped config, read once from the classpath. */
    public static synchronized HumanoidLimits shipped() {
        if (shipped == null) {
            try (InputStream in = HumanoidLimits.class.getResourceAsStream(RESOURCE)) {
                if (in == null) throw new IllegalStateException("Missing " + RESOURCE);
                shipped = parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read " + RESOURCE, e);
            }
        }
        return shipped;
    }

    @SuppressWarnings("unchecked")
    public static HumanoidLimits parse(String json) {
        Object value = MiniJson.parse(json);
        if (!(value instanceof Map)) throw new IllegalArgumentException("humanoid limits: top level must be an object");
        return new HumanoidLimits((Map<String, Object>) value);
    }

    // ---- typed access ----

    @SuppressWarnings("unchecked")
    static Map<String, Object> object(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (!(value instanceof Map)) throw new IllegalArgumentException("humanoid limits: '" + key + "' must be an object");
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    static List<Object> list(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (!(value instanceof List)) throw new IllegalArgumentException("humanoid limits: '" + key + "' must be a list");
        return (List<Object>) value;
    }

    static List<String> strings(Map<String, Object> map, String key) {
        var out = new ArrayList<String>();
        for (Object value : list(map, key)) out.add(string(value, key));
        return out;
    }

    static String string(Object value, String key) {
        if (!(value instanceof String)) throw new IllegalArgumentException("humanoid limits: '" + key + "' must hold strings");
        return (String) value;
    }

    static String string(Map<String, Object> map, String key, String fallback) {
        Object value = map.get(key);
        return value == null ? fallback : string(value, key);
    }

    static float number(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (!(value instanceof Double)) throw new IllegalArgumentException("humanoid limits: '" + key + "' must be a number");
        double d = (Double) value;
        if (!Double.isFinite(d)) throw new IllegalArgumentException("humanoid limits: '" + key + "' must be finite");
        return (float) d;
    }

    static float number(Map<String, Object> map, String key, float fallback) {
        return map.containsKey(key) ? number(map, key) : fallback;
    }

    static float[] numbers(Map<String, Object> map, String key, int count) {
        var values = list(map, key);
        if (values.size() != count) throw new IllegalArgumentException("humanoid limits: '" + key + "' needs " + count + " numbers");
        float[] out = new float[count];
        for (int i = 0; i < count; i++) {
            if (!(values.get(i) instanceof Double)) throw new IllegalArgumentException("humanoid limits: '" + key + "' must hold numbers");
            out[i] = ((Double) values.get(i)).floatValue();
        }
        return out;
    }

    /** A bone pattern: {@code *} stands for the side letter (l or r) and {@code **} for any run of characters. */
    static Pattern glob(String pattern) {
        var regex = new StringBuilder();
        int start = 0;
        for (int i = 0; i < pattern.length(); i++) {
            if (pattern.charAt(i) != '*') continue;
            regex.append(Pattern.quote(pattern.substring(start, i)));
            boolean any = i + 1 < pattern.length() && pattern.charAt(i + 1) == '*';
            regex.append(any ? ".*" : "[lr]");
            if (any) i++;
            start = i + 1;
        }
        regex.append(Pattern.quote(pattern.substring(start)));
        return Pattern.compile(regex.toString());
    }

    /** Side of a bone: +1 left, -1 right, 0 midline. */
    static int side(String bone) {
        if (bone.endsWith("_l")) return 1;
        if (bone.endsWith("_r")) return -1;
        return 0;
    }

    /** Resolves a side pattern ({@code upperarm_*}) for a bone on that side. */
    static String forSide(String pattern, String bone) {
        if (!pattern.contains("*")) return pattern;
        int side = side(bone);
        if (side == 0) throw new IllegalArgumentException("humanoid limits: '" + pattern + "' needs a sided bone, not " + bone);
        return pattern.replace("*", side > 0 ? "l" : "r");
    }
}
