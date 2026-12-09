package com.mariana.model;

import java.util.List;

/**
 * How Carlo reaches and looks at Tasks and Artifacts. Reach is measured from where he stands to the object
 * itself, and a look counts anywhere on the object's bounds, not only at its centre.
 */
public final class Reach {
    /** Horizontal metres from Carlo to the nearest edge of an object's footprint. */
    public static final float ARM = 1.25f;
    /** Gaze slack around an object's bounds, in metres. */
    public static final float MARGIN = .08f;
    /** A look further than this along the gaze never counts. */
    public static final float SIGHT = 3.5f;
    /** Pitch range, in degrees, that a player can hold without straining. */
    public static final float COMFORT_DOWN = -55, COMFORT_UP = 40;
    /** Eye height above the floor: Carlo is 8 on Day 1 and 24 from Day 2. */
    public static final float CHILD_EYE = 1.16f, ADULT_EYE = CapsizeMotion.STANDING;

    public static float eye(int day) { return day == 1 ? CHILD_EYE : ADULT_EYE; }

    /** Where a Task or Artifact sits. House objects use house-local metres, Village ones world metres. */
    public enum Place {
        LIVING, DINING, KITCHEN, BEDROOM, BATHROOM, PORCH, VILLAGE;

        public boolean indoors() { return this != VILLAGE; }

        /** The open-plan living, dining and kitchen share one zone; walls separate the others. */
        Zone zone() {
            return switch (this) {
                case LIVING, DINING, KITCHEN -> Zone.MAIN;
                case BEDROOM -> Zone.BEDROOM;
                case BATHROOM -> Zone.BATHROOM;
                case PORCH -> Zone.PORCH;
                case VILLAGE -> Zone.VILLAGE;
            };
        }

        static Place parse(String name, String key) {
            try {
                return valueOf(name.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Unknown place '" + name.trim() + "' at " + key);
            }
        }
    }

    enum Zone {
        MAIN, BEDROOM, BATHROOM, PORCH, VILLAGE;

        /** The zone Carlo stands in: house-local metres indoors, the Village outside. */
        static Zone of(VillageLayout.Point position) {
            if (!AshoreDirector.indoors(position)) return VILLAGE;
            float x = AshoreDirector.houseX(position), z = AshoreDirector.houseZ(position);
            if (HousePlan.Room.BEDROOM.area.contains(x, z)) return BEDROOM;
            if (HousePlan.Room.BATHROOM.area.contains(x, z)) return BATHROOM;
            if (HousePlan.Room.PORCH.area.contains(x, z)) return PORCH;
            return MAIN;
        }
    }

    /** An axis-aligned box in metres. */
    public record Box(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        public Box {
            if (!(minX < maxX && minY < maxY && minZ < maxZ)) throw new IllegalArgumentException("Empty box");
        }

        public static Box centred(float x, float y, float z, float width, float height, float depth) {
            return new Box(x - width / 2, y - height / 2, z - depth / 2, x + width / 2, y + height / 2, z + depth / 2);
        }

        public float x() { return (minX + maxX) / 2; }
        public float y() { return (minY + maxY) / 2; }
        public float z() { return (minZ + maxZ) / 2; }

        /** Horizontal distance from a point to the box's footprint; zero inside it. */
        public double reach(float x, float z) {
            double dx = Math.max(0, Math.max(minX - x, x - maxX)), dz = Math.max(0, Math.max(minZ - z, z - maxZ));
            return Math.hypot(dx, dz);
        }

        /** Distance along a unit ray to where it enters this box grown by {@code margin}, or NaN if it misses. */
        double hit(double ox, double oy, double oz, double dx, double dy, double dz, double margin) {
            double near = 0, far = Double.POSITIVE_INFINITY;
            double[] origin = {ox, oy, oz}, direction = {dx, dy, dz};
            double[] low = {minX - margin, minY - margin, minZ - margin}, high = {maxX + margin, maxY + margin, maxZ + margin};
            for (int axis = 0; axis < 3; axis++) {
                if (Math.abs(direction[axis]) < 1e-9) {
                    if (origin[axis] < low[axis] || origin[axis] > high[axis]) return Double.NaN;
                    continue;
                }
                double a = (low[axis] - origin[axis]) / direction[axis], b = (high[axis] - origin[axis]) / direction[axis];
                near = Math.max(near, Math.min(a, b));
                far = Math.min(far, Math.max(a, b));
                if (near > far) return Double.NaN;
            }
            return near;
        }
    }

    /** Which way a flat object's face points, in its own metres. Carlo uses it only from in front of it. */
    public enum Facing {
        PLUS_X("+x", 1, 0), MINUS_X("-x", -1, 0), PLUS_Z("+z", 0, 1), MINUS_Z("-z", 0, -1);

        private final String key;
        private final float dx, dz;

        Facing(String key, float dx, float dz) {
            this.key = key;
            this.dx = dx;
            this.dz = dz;
        }

        static Facing parse(String value, String key) {
            for (Facing facing : values()) if (facing.key.equals(value.trim())) return facing;
            throw new IllegalArgumentException("Expected +x, -x, +z or -z at " + key);
        }

        /** The yaw, in degrees, that turns a model's front (+Z) this way. */
        public float yaw() { return (float) Math.toDegrees(Math.atan2(dx, dz)); }

        /** True when a point is on the face's side of the box's centre. */
        boolean front(Box box, float x, float z) { return (x - box.x()) * dx + (z - box.z()) * dz > 0; }
    }

    /** A Task or Artifact: something Carlo can reach and look at. */
    public interface Target {
        String id();
        String prompt();
        Place place();
        Box bounds();
        String trigger();
        /** False for people and meals: usable anywhere in reach, whatever Carlo looks at. */
        boolean look();
        /** Which way its face points, or null when it can be used from any side. */
        default Facing facing() { return null; }
        /** A comfortable place to stand for it, in the same metres as its bounds. */
        VillageLayout.Point standing();
        /** Its standing place in village metres. */
        default VillageLayout.Point world() {
            var at = standing();
            return place().indoors() ? AshoreDirector.toWorld(at.x(), at.z()) : at;
        }
    }

    /** The object Carlo can use from where he stands, and whether he is looking at it. */
    public record Sight(Target target, boolean looking) {}

    private Reach() {}

    /** The object's centre must sit in its place: in that room of the house, or outside it in the Village. */
    static void place(Place place, Box box, String id) {
        var centre = place.indoors() ? AshoreDirector.toWorld(box.x(), box.z()) : new VillageLayout.Point(box.x(), box.z());
        if (place.indoors() != AshoreDirector.indoors(centre) || Zone.of(centre) != place.zone())
            throw new IllegalArgumentException(id + " does not sit in the " + place.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Carlo's position in the target's own metres. */
    static float localX(Target target, VillageLayout.Point position) {
        return target.place().indoors() ? AshoreDirector.houseX(position) : position.x();
    }

    static float localZ(Target target, VillageLayout.Point position) {
        return target.place().indoors() ? AshoreDirector.houseZ(position) : position.z();
    }

    /**
     * True when Carlo stands in the same room or yard as the target, within {@link #ARM} of it and, for something
     * with a face, in front of it: a notice can't be read from behind its pole.
     */
    static boolean inReach(Target target, VillageLayout.Point position) {
        if (target.place().zone() != Zone.of(position)) return false;
        float x = localX(target, position), z = localZ(target, position);
        if (target.facing() != null && !target.facing().front(target.bounds(), x, z)) return false;
        return target.bounds().reach(x, z) <= ARM;
    }

    /**
     * Distance along Carlo's gaze to the target's bounds grown by {@code margin}, or NaN when he is not looking at
     * it. Yaw and pitch are camera degrees; eyeY is house-local indoors and world height outdoors.
     */
    static double gaze(Target target, VillageLayout.Point position, float yaw, float pitch, float eyeY, double margin) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        // Village view direction is (sin yaw, -cos yaw); the house swaps axes: house x = -world z, house z = world x.
        double wx = Math.sin(y) * Math.cos(p), wz = -Math.cos(y) * Math.cos(p), up = Math.sin(p);
        double dx = target.place().indoors() ? -wz : wx, dz = target.place().indoors() ? wx : wz;
        double hit = target.bounds().hit(localX(target, position), eyeY, localZ(target, position), dx, up, dz, margin);
        return hit <= SIGHT ? hit : Double.NaN;
    }

    /**
     * The target Carlo uses from here: the one he looks at, nearest along his gaze, where a look right on an
     * object beats one only within {@link #MARGIN} of another; else the closest in reach that needs no look.
     * Otherwise the closest one in reach, unlooked, for a faint prompt. Null when nothing is in reach.
     */
    static Sight sight(List<? extends Target> targets, VillageLayout.Point position, float yaw, float pitch, float eyeY) {
        Target looked = null, closest = null;
        double lookedAt = Double.POSITIVE_INFINITY, closestAt = Double.POSITIVE_INFINITY;
        for (Target target : targets) {
            if (!inReach(target, position)) continue;
            double reach = target.bounds().reach(localX(target, position), localZ(target, position));
            double exact = gaze(target, position, yaw, pitch, eyeY, 0);
            double along = Double.isNaN(exact) ? SIGHT + gaze(target, position, yaw, pitch, eyeY, MARGIN) : exact;
            if (Double.isNaN(along) && !target.look()) along = 3 * SIGHT + reach;
            if (!Double.isNaN(along) && along < lookedAt) {
                looked = target;
                lookedAt = along;
            }
            if (reach < closestAt) {
                closest = target;
                closestAt = reach;
            }
        }
        if (looked != null) return new Sight(looked, true);
        return closest == null ? null : new Sight(closest, false);
    }

    /** The closest target in reach, ignoring the gaze. */
    static Target nearest(List<? extends Target> targets, VillageLayout.Point position) {
        Target best = null;
        double bestReach = Double.POSITIVE_INFINITY;
        for (Target target : targets) {
            if (!inReach(target, position)) continue;
            double reach = target.bounds().reach(localX(target, position), localZ(target, position));
            if (reach < bestReach) {
                best = target;
                bestReach = reach;
            }
        }
        return best;
    }

    /** Camera yaw and pitch, in degrees, that look from a standing point at the centre of a box. */
    public static float[] aim(Place place, float x, float eyeY, float z, Box box) {
        double dx = box.x() - x, dy = box.y() - eyeY, dz = box.z() - z;
        double wx = place.indoors() ? dz : dx, wz = place.indoors() ? -dx : dz;
        float yaw = (float) Math.toDegrees(Math.atan2(wx, -wz));
        float pitch = (float) Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        return new float[] {yaw, pitch};
    }

    /** True when this floor point is a comfortable place to use the box from: in reach and at an easy pitch. */
    static boolean comfortable(Box box, float x, float z, float eyeY) {
        double reach = box.reach(x, z);
        if (reach > ARM) return false;
        double horizontal = Math.hypot(box.x() - x, box.z() - z);
        double pitch = Math.toDegrees(Math.atan2(box.y() - eyeY, horizontal));
        return horizontal > .05 && pitch >= COMFORT_DOWN && pitch <= COMFORT_UP;
    }

    /**
     * A comfortable standing point for a box, searched on a 5 cm grid: open floor Carlo can walk to, a little
     * back from the object, from which it can be used. The floor test is in the same metres as the box.
     */
    static VillageLayout.Point standing(Place place, Box box, Facing facing, float eyeHeight,
                                        java.util.function.BiPredicate<Float, Float> floor) {
        record Candidate(VillageLayout.Point at, double score) {}
        var candidates = new java.util.ArrayList<Candidate>();
        float step = .05f;
        for (float x = box.minX() - ARM; x <= box.maxX() + ARM; x += step) {
            for (float z = box.minZ() - ARM; z <= box.maxZ() + ARM; z += step) {
                float px = Math.round(x * 100) / 100f, pz = Math.round(z * 100) / 100f;
                if (!floor.test(px, pz) || facing != null && !facing.front(box, px, pz)) continue;
                float eyeY = eyeHeight + (place.indoors() ? HousePlan.SLAB : VillageLayout.ground(px, pz));
                if (!comfortable(box, px, pz, eyeY)) continue;
                // Prefer standing a little back from the object, facing it.
                candidates.add(new Candidate(new VillageLayout.Point(px, pz), Math.abs(Math.hypot(box.x() - px, box.z() - pz) - .85)));
            }
        }
        candidates.sort(java.util.Comparator.comparingDouble(Candidate::score));
        for (Candidate candidate : candidates)
            if (!place.indoors() || walkable(candidate.at())) return candidate.at();
        throw new IllegalArgumentException("No comfortable standing place for " + place + " " + box);
    }

    /** House floor Carlo can walk to from the front door, with the room doors open. */
    private static boolean walkable(VillageLayout.Point at) {
        return !HousePlan.route(new VillageLayout.Point(HousePlan.ENTRY_X, HousePlan.ENTRY_Z), at,
            p -> HousePlan.inside(p.x(), p.z()) && HousePlan.open(p.x(), p.z())).isEmpty();
    }
}
