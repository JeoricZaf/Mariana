package com.mariana.model;

import java.util.List;
import java.util.Map;

/** The family home in metres. Local +Z points out through the village entrance. */
public final class HousePlan {
    public static final float LEFT = -1.65f, RIGHT = 1.40f, BACK = -5.50f, FRONT = 3f;
    public static final float HEIGHT = 2.42f, WALL = .12f, DOOR = 1.16f, DOOR_HEIGHT = 2.05f;
    private static final float PRIVATE = -1.85f, BATH = -4.22f, HALL = .51f;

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
        LIVING(LEFT, .22f, RIGHT, FRONT),
        DINING(LEFT, PRIVATE, .64f, .22f),
        KITCHEN(.64f, PRIVATE, RIGHT, .22f),
        BEDROOM(LEFT, BATH, HALL, PRIVATE),
        BATHROOM(LEFT, BACK, RIGHT, BATH);

        public final Area area;
        Room(float left, float back, float right, float front) {
            area = new Area(left, back, right, front);
        }
    }

    public enum Fixture {
        TABLE(Room.DINING, -.46f, -.71f, 1.04f, .74f, .76f),
        CHAIR_LEFT(Room.DINING, -1.25f, -.71f, .42f, .42f, .80f),
        CHAIR_RIGHT(Room.DINING, .33f, -.71f, .42f, .42f, .80f),
        CHAIR_BACK(Room.DINING, -.46f, -1.37f, .42f, .42f, .80f),
        CHAIR_FRONT(Room.DINING, -.46f, -.05f, .42f, .42f, .80f),
        COUNTER(Room.KITCHEN, 1.10f, -1.04f, .42f, 1.44f, .84f),
        GAS_STOVE(Room.KITCHEN, 1.10f, -.70f, .32f, .55f, 1.12f),
        SINK(Room.KITCHEN, 1.10f, -1.44f, .31f, .40f, 1.04f),
        SHELVES(Room.KITCHEN, 1.21f, -1.04f, .33f, 1.44f, 2.02f),
        BENCH(Room.LIVING, -1.30f, 1.31f, .48f, 1.60f, .90f),
        TV_CABINET(Room.LIVING, 1.14f, 1.47f, .40f, 1.23f, 1.34f),
        PARENTS_BED(Room.BEDROOM, -.98f, -3.22f, 1.16f, 1.80f, .95f),
        FLOOR_MATTRESS(Room.BEDROOM, .02f, -3.23f, .83f, 1.77f, .13f),
        TOILET(Room.BATHROOM, -.98f, -5.06f, .44f, .62f, .85f),
        WATER_DRUM(Room.BATHROOM, .77f, -5.10f, .48f, .48f, .79f);

        public final Room room;
        public final float x, z, width, depth, top;
        Fixture(Room room, float x, float z, float width, float depth, float top) {
            this.room = room;
            this.x = x;
            this.z = z;
            this.width = width;
            this.depth = depth;
            this.top = top;
        }

        public boolean contains(float px, float py, float pz) {
            return py >= 0 && py <= top && Math.abs(px-x) <= width/2 && Math.abs(pz-z) <= depth/2;
        }
    }

    public record Wall(Area area, float base, float top) {}
    public static final float LIVING_WINDOW_BACK = .75f, LIVING_WINDOW_FRONT = 2.32f;
    public static final float DINING_WINDOW_BACK = -1.55f, DINING_WINDOW_FRONT = -.23f;
    public static final float SILL = 1.28f, LINTEL = 2.03f;
    public static final List<Wall> WALLS = List.of(
        cross(BACK, LEFT, RIGHT, 0, HEIGHT),
        cross(FRONT, LEFT, -DOOR/2, 0, HEIGHT),
        cross(FRONT, DOOR/2, RIGHT, 0, HEIGHT),
        cross(FRONT, -DOOR/2, DOOR/2, DOOR_HEIGHT, HEIGHT),
        along(LEFT, BACK, DINING_WINDOW_BACK, 0, HEIGHT),
        along(LEFT, DINING_WINDOW_BACK, DINING_WINDOW_FRONT, 0, SILL),
        along(LEFT, DINING_WINDOW_BACK, DINING_WINDOW_FRONT, LINTEL, HEIGHT),
        along(LEFT, DINING_WINDOW_FRONT, FRONT, 0, HEIGHT),
        along(RIGHT, BACK, LIVING_WINDOW_BACK, 0, HEIGHT),
        along(RIGHT, LIVING_WINDOW_BACK, LIVING_WINDOW_FRONT, 0, SILL),
        along(RIGHT, LIVING_WINDOW_BACK, LIVING_WINDOW_FRONT, LINTEL, HEIGHT),
        along(RIGHT, LIVING_WINDOW_FRONT, FRONT, 0, HEIGHT),
        cross(PRIVATE, LEFT, -.44f, 0, HEIGHT),
        cross(PRIVATE, -.44f, HALL, DOOR_HEIGHT, HEIGHT),
        along(HALL, BATH, PRIVATE, 0, HEIGHT),
        cross(BATH, LEFT, .59f, 0, HEIGHT),
        cross(BATH, .59f, 1.33f, DOOR_HEIGHT, HEIGHT),
        cross(BATH, 1.33f, RIGHT, 0, HEIGHT)
    );

    /** Body radius against walls and furniture while Carlo walks the house. */
    public static final float BODY = .17f;
    /** Carlo sleeps on the floor mattress; he wakes standing at its foot, facing the bedroom door. */
    public static final float WAKE_X = Fixture.FLOOR_MATTRESS.x, WAKE_Z = -2.55f;

    /** House-local floor point Carlo's body can occupy. Chairs and the low mattress don't block. */
    public static boolean open(float x, float z) {
        for (Wall wall : WALLS) {
            var a = wall.area();
            if (wall.base() < 1f && x > a.left() - BODY && x < a.right() + BODY
                && z > a.back() - BODY && z < a.front() + BODY) return false;
        }
        for (Fixture item : Fixture.values()) {
            // ponytail: chairs tuck under the table, so they stay passable; give them bodies if players clip them.
            if (item.top < .5f || item.name().startsWith("CHAIR")) continue;
            if (Math.abs(x - item.x) < item.width/2 + BODY && Math.abs(z - item.z) < item.depth/2 + BODY) return false;
        }
        return true;
    }

    public static boolean inside(float x, float z) {
        return x > LEFT && x < RIGHT && z > BACK && z < FRONT;
    }

    public static final float NEWS_SEAT_X = Fixture.BENCH.x + .10f, NEWS_SEAT_Z = Fixture.BENCH.z - .38f;
    public static final float NEWS_APPROACH_X = Fixture.BENCH.x + .65f;
    public static final float NEWS_MARIA_Z = Fixture.BENCH.z + .41f;

    public enum Person { AUGUSTIN, MARIA, VINCENT }
    public record Mark(Person person, Room room, float x, float z, float yaw, float size,
                       boolean seated, float startX, float startZ) {
        public float x(float arrival) { return startX + (x - startX) * arrival; }
        public float z(float arrival) { return startZ + (z - startZ) * arrival; }
    }

    private static final Mark DINNER_MARIA = chair(Person.MARIA, Fixture.CHAIR_LEFT, 90, 1);
    private static final Mark BROTHER_VINCENT = mark(Person.VINCENT, Room.DINING, -1.16f, -.23f, 113, 1.09f, false);
    private static final Mark NEWS_VINCENT = mark(Person.VINCENT, Room.DINING, -1.16f, -.23f, 57, 1.09f, false);
    private static final Mark BENCH_MARIA = mark(Person.MARIA, Room.LIVING, NEWS_SEAT_X, NEWS_MARIA_Z, 90, 1, true);

    public static final float BIRTHDAY_CAKE_X = Fixture.TABLE.x + .20f, BIRTHDAY_CAKE_Z = Fixture.TABLE.z + .17f;

    public static final Map<String, List<Mark>> STAGING = Map.of(
        "arrive-home", List.of(
            walking(Person.AUGUSTIN, -.64f, .24f, 145, 1.12f, -.47f, 1.22f),
            mark(Person.MARIA, Room.KITCHEN, .66f, -1.09f, 0, 1, false),
            chair(Person.VINCENT, Fixture.CHAIR_BACK, 0, .60f)),
        "birthday-at-home", List.of(
            chair(Person.AUGUSTIN, Fixture.CHAIR_LEFT, 90, 1.12f),
            mark(Person.MARIA, Room.DINING, .24f, -.19f, -123, 1, false),
            chair(Person.VINCENT, Fixture.CHAIR_BACK, 13, .60f)),
        "dinner-news", List.of(DINNER_MARIA),
        "dinner-together", List.of(DINNER_MARIA),
        "brothers-catch-up", List.of(BROTHER_VINCENT),
        "weather-handoff", List.of(NEWS_VINCENT, BENCH_MARIA),
        "evening-blackout", List.of(NEWS_VINCENT, BENCH_MARIA)
    );

    private static Wall cross(float z, float left, float right, float base, float top) {
        return new Wall(new Area(left, z - WALL/2, right, z + WALL/2), base, top);
    }

    private static Wall along(float x, float back, float front, float base, float top) {
        return new Wall(new Area(x - WALL/2, back, x + WALL/2, front), base, top);
    }

    private static Mark mark(Person person, Room room, float x, float z, float yaw, float size, boolean seated) {
        return new Mark(person, room, x, z, yaw, size, seated, x, z);
    }

    private static Mark walking(Person person, float x, float z, float yaw, float size, float startX, float startZ) {
        return new Mark(person, Room.LIVING, x, z, yaw, size, false, startX, startZ);
    }

    private static Mark chair(Person person, Fixture chair, float yaw, float size) {
        return mark(person, chair.room, chair.x, chair.z, yaw, size, true);
    }

    private HousePlan() {}
}
