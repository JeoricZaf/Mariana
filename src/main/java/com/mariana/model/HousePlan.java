package com.mariana.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Predicate;
import java.util.Map;
import java.util.stream.Stream;

/** The family home in metres. Local +Z points out through the village entrance. */
public final class HousePlan {
    public static final float LEFT = 0, RIGHT = 6, BACK = -5, FRONT = 0;
    public static final float HEIGHT = 2.5f, SLAB = .10f;
    public static final float ENTRY_X = 2, ENTRY_Z = -.55f, PORCH_Z = .37f;
    public static final float BODY = .17f, WAKE_X = 4.80f, WAKE_Z = -1.60f;
    // Lying eye position above the aisle-side pillow on the boys' bed.
    public static final float BED_PILLOW_X = 5.51f, BED_PILLOW_Z = -.79f, BED_PILLOW_EYE_Y = .69f;
    public static final float BOYS_BED_MATTRESS_Y = .46f, PARENTS_BED_MATTRESS_Y = .52f;
    public static final float DINNER_APPROACH_X = 1.90f, DINNER_APPROACH_Z = -2.78f;
    public static final float NEWS_SEAT_X = .52f, NEWS_SEAT_Z = -1.28f;
    public static final float NEWS_APPROACH_X = 1.03f, NEWS_MARIA_Z = -1.93f;
    public static final float TV_X = 3.274f, TV_Y = 1.055f, TV_Z = -2.88f;
    public static final float TABLE_TOP = .858f, SEAT = .53f;
    public static final float EXAM_RESULT_X = 3.528f, EXAM_RESULT_Y = 2.06f, EXAM_RESULT_Z = -2.26f;
    public static final float VINCENT_X = 1.63f, VINCENT_Z = -3.79f;

    public record Area(float left, float back, float right, float front) {
        public float x() { return (left + right) / 2; }
        public float z() { return (back + front) / 2; }
        public float width() { return right - left; }
        public float depth() { return front - back; }
        public boolean contains(float x, float z) {
            return x >= left && x <= right && z >= back && z <= front;
        }
    }

    public enum Room {
        LIVING(0, -2.7f, 3.6f, 0),
        DINING(0, -4.0f, 3.6f, -2.7f),
        KITCHEN(0, -5, 3.6f, -4.0f),
        BEDROOM(3.6f, -3.35f, 6, 0),
        BATHROOM(3.6f, -5, 6, -3.35f),
        PORCH(0, 0, 6, 1.5f);

        public final Area area;
        Room(float left, float back, float right, float front) {
            area = new Area(left, back, right, front);
        }
    }

    public enum Fixture {
        TABLE(Room.DINING, .56f, 1.60f, 2.86f, 3.52f, TABLE_TOP),
        CHAIR_LEFT(Room.DINING, .20f, .58f, 3, 3.38f, .95f),
        CHAIR_RIGHT(Room.DINING, 1.71f, 2.09f, 3, 3.38f, .95f),
        CHAIR_BACK(Room.DINING, .89f, 1.27f, 3.47f, 3.85f, .95f),
        CHAIR_FRONT(Room.DINING, .89f, 1.27f, 2.53f, 2.91f, .95f),
        COUNTER(Room.KITCHEN, .20f, 2.20f, 4.25f, 4.85f, 1.30f),
        DISPENSER(Room.KITCHEN, 2.28f, 2.74f, 4.34f, 4.80f, 1.28f),
        BENCH(Room.LIVING, .19f, .75f, .94f, 2.26f, .94f),
        SIDE_TABLE(Room.LIVING, .22f, .64f, 2.34f, 2.68f, .61f),
        TV_CABINET(Room.LIVING, 3.094f, 3.53f, 2.325f, 3.375f, 1.5f),
        ENTRY_CONSOLE(Room.LIVING, 2.74f, 3.48f, .19f, .565f, 1.14f),
        // Two-door fridge beside the water dispenser, facing the dining area.
        FRIDGE(Room.KITCHEN, 2.79f, 3.24f, 4.2705f, 4.827f, 1.476f),
        SHOE_RACK(Room.LIVING, .66f, 1.34f, .19f, .52f, .83f),
        FAN(Room.LIVING, .25f, .59f, .50f, .86f, 1.32f),
        PARENTS_BED(Room.BEDROOM, 3.94f, 5.83f, 2.13f, 3.28f, .95f),
        BOYS_BED(Room.BEDROOM, 3.96f, 5.83f, .17f, 1.07f, .83f),
        NIGHTSTAND(Room.BEDROOM, 5.336f, 5.81f, 1.32f, 1.88f, .96f),
        TOILET(Room.BATHROOM, 4.78f, 5.26f, 4.17f, 4.82f, .94f),
        WATER_DRUM(Room.BATHROOM, 5.255f, 5.75f, 3.475f, 3.965f, .86f),
        BATH_STOOL(Room.BATHROOM, 5.40f, 5.80f, 4.35f, 4.75f, .45f),
        BATH_SHELF(Room.BATHROOM, 4.18f, 4.98f, 3.405f, 3.59f, 1.35f),
        PORCH_BENCH(Room.PORCH, 4.05f, 5.75f, -1.36f, -.52f, .88f),
        PORCH_STOOL(Room.PORCH, 3.52f, 3.90f, -1.14f, -.76f, .52f),
        PORCH_PLANT(Room.PORCH, .28f, .96f, -.50f, -.13f, .62f);

        public final Room room;
        public final float x, z, width, depth, top;
        Fixture(Room room, float left, float right, float near, float far, float top) {
            this.room = room;
            this.x = (left + right) / 2;
            this.z = -(near + far) / 2;
            this.width = right - left;
            this.depth = far - near;
            this.top = top;
        }

        public boolean contains(float px, float py, float pz) {
            return py >= 0 && py <= top && Math.abs(px-x) <= width/2 && Math.abs(pz-z) <= depth/2;
        }
    }

    public record Wall(Area area, float base, float top) {}

    public static final List<Wall> WALLS = List.of(
        wall(0, -5, 6, -4.85f),
        wall(0, -.15f, 6, 0),
        wall(0, -5, .15f, 0),
        wall(5.85f, -5, 6, 0),
        wall(3.548f, -1.11f, 3.652f, 0),
        wall(3.548f, -3.64f, 3.652f, -2.11f),
        wall(3.548f, -5, 3.652f, -4.64f),
        wall(3.56f, -3.39f, 5.85f, -3.31f),
        wall(.025f, 1.275f, .275f, 1.525f),
        wall(2.875f, 1.275f, 3.125f, 1.525f),
        wall(5.725f, 1.275f, 5.975f, 1.525f)
    );

    private static final List<Area> WALK_OBSTACLES = Stream.concat(
        WALLS.stream().map(Wall::area),
        Arrays.stream(Fixture.values()).map(item -> new Area(item.x-item.width/2, item.z-item.depth/2,
            item.x+item.width/2, item.z+item.depth/2))
    ).map(area -> new Area(area.left-BODY, area.back-BODY, area.right+BODY, area.front+BODY)).toList();

    public enum Door {
        BEDROOM("Door_Bedroom", "bedroom door", -2.105f),
        CR("Door_CR", "CR door", -4.635f);

        public static final float X = 3.636f, WIDTH = .98f, OPEN_ANGLE = 86;
        private static final float CLEARANCE = BODY + .057f;
        public final String node, label;
        public final float z;

        Door(String node, String label, float z) {
            this.node = node;
            this.label = label;
            this.z = z;
        }

        public boolean blocks(float x, float z, float angle) {
            return distanceToLeaf(x, z, angle) < CLEARANCE;
        }

        private double distanceToLeaf(float x, float z, float angle) {
            double radians = Math.toRadians(angle);
            float dx = (float)Math.sin(radians), dz = (float)Math.cos(radians);
            float along = Math.max(0, Math.min(WIDTH, (x-X)*dx + (z-this.z)*dz));
            return Math.hypot(x - (X + along*dx), z - (this.z + along*dz));
        }

        boolean sweepsOver(float x, float z, float from, float to) {
            float angle = (float)Math.toDegrees(Math.atan2(x-X, z-this.z));
            float closest = Math.max(Math.min(from, to), Math.min(Math.max(from, to), angle));
            return blocks(x, z, closest);
        }
    }

    public static final class Doors {
        private static final float SPEED = 155, REACH = .88f;
        private final EnumMap<Door, Float> angles = new EnumMap<>(Door.class);
        private final EnumMap<Door, Boolean> targets = new EnumMap<>(Door.class);

        public float angle(Door door) { return angles.getOrDefault(door, 0f); }
        public boolean opening(Door door) { return targets.getOrDefault(door, false); }

        public Door nearby(float x, float z) {
            for (Door door : Door.values()) {
                if (Math.hypot(x-Door.X, z-(door.z+Door.WIDTH/2)) < REACH) return door;
            }
            return null;
        }

        public void toggle(Door door) { targets.put(door, !opening(door)); }

        public void update(float dt, float x, float z) {
            if (!Float.isFinite(dt) || dt <= 0) return;
            for (Door door : Door.values()) {
                float current = angle(door), target = opening(door) ? Door.OPEN_ANGLE : 0;
                float step = SPEED*dt;
                if (current == target) continue;
                // A closing door waits until Carlo clears its swing.
                if (target < current && door.sweepsOver(x, z, current, target)) continue;
                angles.put(door, current + Math.max(-step, Math.min(step, target-current)));
            }
        }

        public boolean allows(float x, float z) {
            for (Door door : Door.values()) if (door.blocks(x, z, angle(door))) return false;
            return true;
        }

        boolean allowsStep(float fromX, float fromZ, float x, float z) {
            for (Door door : Door.values()) {
                float angle = angle(door);
                double next = door.distanceToLeaf(x, z, angle);
                // If the door opened into Carlo, let him step out of the overlap.
                if (next < Door.CLEARANCE && next <= door.distanceToLeaf(fromX, fromZ, angle)) return false;
            }
            return true;
        }
    }

    /** Find a standing approach to the chair or bench through the same obstacles used for walking. */
    static List<VillageLayout.Point> route(VillageLayout.Point start, VillageLayout.Point goal,
                                           Predicate<VillageLayout.Point> allows) {
        if (!allows.test(start) || !allows.test(goal)) return List.of();
        if (clearSegment(start, goal, allows)) return List.of(goal);
        final float spacing = .10f;
        final int columns = 61, rows = 51;
        int[] previous = new int[columns * rows];
        Arrays.fill(previous, -1);
        var queue = new ArrayDeque<Integer>();
        int originX = Math.round(start.x()/spacing), originZ = Math.round((start.z()-BACK)/spacing);
        for (int z = Math.max(0, originZ-1); z <= Math.min(rows-1, originZ+1); z++) {
            for (int x = Math.max(0, originX-1); x <= Math.min(columns-1, originX+1); x++) {
                int index = z*columns+x;
                if (!clearSegment(start, gridPoint(index, columns, spacing), allows)) continue;
                previous[index] = index;
                queue.addLast(index);
            }
        }
        int[] dx = {1, -1, 0, 0}, dz = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            int index = queue.removeFirst();
            var point = gridPoint(index, columns, spacing);
            if (point.near(goal, .16f) && clearSegment(point, goal, allows)) {
                var path = new ArrayList<VillageLayout.Point>();
                path.add(goal);
                for (int i = index; ; i = previous[i]) {
                    path.add(gridPoint(i, columns, spacing));
                    if (i == previous[i]) break;
                }
                Collections.reverse(path);
                var simplified = new ArrayList<VillageLayout.Point>();
                for (int i = 0; i < path.size();) {
                    int next = path.size()-1;
                    while (next > i && !clearSegment(start, path.get(next), allows)) next--;
                    start = path.get(next);
                    simplified.add(start);
                    i = next+1;
                }
                return List.copyOf(simplified);
            }
            for (int d = 0; d < dx.length; d++) {
                int x = index%columns+dx[d], z = index/columns+dz[d];
                if (x < 0 || x >= columns || z < 0 || z >= rows) continue;
                int next = z*columns+x;
                if (previous[next] >= 0 || !clearSegment(point, gridPoint(next, columns, spacing), allows)) continue;
                previous[next] = index;
                queue.addLast(next);
            }
        }
        return List.of();
    }

    private static VillageLayout.Point gridPoint(int index, int columns, float spacing) {
        return new VillageLayout.Point(index%columns*spacing, BACK+index/columns*spacing);
    }

    private static boolean clearSegment(VillageLayout.Point from, VillageLayout.Point to,
                                        Predicate<VillageLayout.Point> allows) {
        float dx = to.x()-from.x(), dz = to.z()-from.z();
        for (Area obstacle : WALK_OBSTACLES) {
            if (crosses(obstacle, from, dx, dz)) return false;
        }
        int steps = Math.max(1, (int)Math.ceil(Math.hypot(dx,dz)/.025));
        for (int i = 1; i <= steps; i++) {
            if (!allows.test(new VillageLayout.Point(from.x()+dx*i/steps, from.z()+dz*i/steps))) return false;
        }
        return true;
    }

    private static boolean crosses(Area area, VillageLayout.Point from, float dx, float dz) {
        if (dx == 0 && (from.x() <= area.left || from.x() >= area.right)) return false;
        if (dz == 0 && (from.z() <= area.back || from.z() >= area.front)) return false;
        float left = dx == 0 ? Float.NEGATIVE_INFINITY : (area.left-from.x())/dx;
        float right = dx == 0 ? Float.POSITIVE_INFINITY : (area.right-from.x())/dx;
        float back = dz == 0 ? Float.NEGATIVE_INFINITY : (area.back-from.z())/dz;
        float front = dz == 0 ? Float.POSITIVE_INFINITY : (area.front-from.z())/dz;
        float enter = Math.max(0, Math.max(Math.min(left,right),Math.min(back,front)));
        float leave = Math.min(1, Math.min(Math.max(left,right),Math.max(back,front)));
        return enter < leave;
    }

    /** Fixed house obstacles. The front door is a permanent wall for movement. */
    public static boolean open(float x, float z) {
        for (Area obstacle : WALK_OBSTACLES) {
            if (x > obstacle.left && x < obstacle.right && z > obstacle.back && z < obstacle.front) return false;
        }
        return true;
    }

    public static boolean inside(float x, float z) {
        return x > LEFT && x < RIGHT && z > BACK && z < FRONT;
    }

    public enum Person { AUGUSTIN, MARIA, VINCENT }
    public record Mark(Person person, Room room, float x, float z, float yaw,
                       boolean seated, float startX, float startZ) {
        public float x(float arrival) { return startX + (x - startX) * arrival; }
        public float z(float arrival) { return startZ + (z - startZ) * arrival; }
    }

    static final Mark DINNER_MARIA = chair(Person.MARIA, Fixture.CHAIR_BACK, 0);
    private static final Mark BROTHER_VINCENT = mark(Person.VINCENT, Room.DINING, VINCENT_X, VINCENT_Z, 33, false);
    private static final Mark NEWS_VINCENT = mark(Person.VINCENT, Room.DINING, VINCENT_X, VINCENT_Z, 62, false);
    private static final Mark BENCH_MARIA = mark(Person.MARIA, Room.LIVING, NEWS_SEAT_X, NEWS_MARIA_Z, 90, true);

    public static final float BIRTHDAY_CAKE_X = 1.302f, BIRTHDAY_CAKE_Z = -3.314f;

    public static final Map<String, List<Mark>> STAGING = Map.of(
        "arrive-home", List.of(
            walking(Person.AUGUSTIN, 2.65f, -1.72f, 222, 2.43f, -.50f),
            mark(Person.MARIA, Room.KITCHEN, 2.46f, -4.02f, -16, false),
            chair(Person.VINCENT, Fixture.CHAIR_FRONT, 155)),
        "birthday-at-home", List.of(
            mark(Person.AUGUSTIN, Room.LIVING, 2.65f, -1.72f, 207, false),
            mark(Person.MARIA, Room.DINING, 1.55f, -3.80f, -27, false),
            chair(Person.VINCENT, Fixture.CHAIR_FRONT, 155)),
        "dinner-news", List.of(DINNER_MARIA),
        "dinner-together", List.of(DINNER_MARIA),
        "brothers-catch-up", List.of(BROTHER_VINCENT),
        "weather-handoff", List.of(NEWS_VINCENT, BENCH_MARIA),
        "evening-blackout", List.of(NEWS_VINCENT, BENCH_MARIA)
    );

    private static Wall wall(float left, float back, float right, float front) {
        return new Wall(new Area(left, back, right, front), 0, HEIGHT);
    }

    private static Mark mark(Person person, Room room, float x, float z, float yaw, boolean seated) {
        return new Mark(person, room, x, z, yaw, seated, x, z);
    }

    private static Mark walking(Person person, float x, float z, float yaw, float startX, float startZ) {
        return new Mark(person, Room.LIVING, x, z, yaw, false, startX, startZ);
    }

    private static Mark chair(Person person, Fixture chair, float yaw) {
        return mark(person, chair.room, chair.x, chair.z, yaw, true);
    }

    private HousePlan() {}
}
