package com.mariana.model;

import java.util.List;

import com.mariana.model.NpcStaging.Look;
import com.mariana.model.NpcStaging.Move;
import com.mariana.model.NpcStaging.Pose;
import com.mariana.model.VillageLayout.Point;

/**
 * Maria's chores in the open living, dining and kitchen area while Carlo walks the house. House-local metres.
 * Before her meal or talk with Carlo she cooks and lays the table; afterwards she clears and tidies.
 * Films always hold her scripted mark, and the chores resume from wherever a film left her.
 * Maria's model has only the family clips, so she works with HOLD, PLACE and IDLE and walks with WALK or CARRY.
 */
public final class HouseChores {
    /** Where Maria works, standing clear of furniture, the front door and the room doors. */
    public enum Station {
        COUNTER(1.85f, -3.95f, 180), DISPENSER(2.51f, -4.00f, 180), FRIDGE(3.015f, -3.87f, 180),
        TABLE(1.55f, -2.20f, 180), SHELF(2.80f, -2.85f, 90), SALA(1.05f, -1.60f, 270);

        public final float x, z, yaw;
        Station(float x, float z, float yaw) {
            this.x = x;
            this.z = z;
            this.yaw = yaw;
        }
        public Point at() { return new Point(x, z); }
    }

    record Step(Move move, float seconds) {}
    /** A walk to a station (null: back to her own mark) and the work done there. */
    record Task(Station station, Move walk, List<Step> steps) {}

    static final List<Task> BEFORE = List.of(
        task(Station.COUNTER, Move.WALK, Move.HOLD, 3.2f, Move.PLACE, 2.4f, Move.IDLE, 1.6f),
        task(Station.DISPENSER, Move.WALK, Move.PLACE, 2.2f, Move.IDLE, 1.4f),
        task(Station.FRIDGE, Move.WALK, Move.HOLD, 2.8f, Move.IDLE, 1.2f),
        task(Station.COUNTER, Move.CARRY, Move.PLACE, 2.4f, Move.HOLD, 2.6f),
        task(Station.TABLE, Move.CARRY, Move.PLACE, 2.4f, Move.IDLE, 1.8f),
        task(null, Move.WALK, Move.IDLE, 6f));
    static final List<Task> AFTER = List.of(
        task(Station.TABLE, Move.WALK, Move.PLACE, 2.4f, Move.PLACE, 2.0f),
        task(Station.COUNTER, Move.CARRY, Move.PLACE, 2.4f, Move.IDLE, 1.4f),
        task(Station.FRIDGE, Move.CARRY, Move.HOLD, 2.4f, Move.PLACE, 2.2f),
        task(Station.SHELF, Move.WALK, Move.PLACE, 2.8f, Move.IDLE, 1.6f),
        task(Station.SALA, Move.WALK, Move.PLACE, 2.6f, Move.IDLE, 1.8f),
        task(Station.DISPENSER, Move.WALK, Move.PLACE, 2.0f, Move.IDLE, 1.6f),
        task(null, Move.WALK, Move.IDLE, 7f));

    /** Carlo this close to her, or to a Task that stages her, gets her attention. */
    public static final float NOTICE = 1.8f;
    private static final float RELEASE = 2.4f, WALK_SPEED = .9f, CARRY_SPEED = .75f, TURN_RATE = 260;
    private static final float FIRST_REST = 4f, MARK_CLEARANCE = .45f, CAST_CLEARANCE = .6f, CAST_BODY = .5f;
    private static final float MAIN_EDGE = 3.45f;

    /**
     * What the house is doing this frame.
     * anchor: Maria's scripted pose; hold: a film or scripted moment pins her there;
     * after: her meal or talk with Carlo is done; talking: she speaks in a monologue;
     * carlo: Carlo in house metres, or null outdoors; calling: pending Tasks whose films stage her, where their
     * object or person is; marks: every Task's object and the floor props, to keep clear; others: the rest of the
     * family's marks.
     */
    public record Scene(Pose anchor, boolean hold, boolean after, boolean talking, Point carlo,
                        List<Point> calling, List<Point> marks, List<Point> others) {}

    private enum Mode { REST, WALK, WORK }

    private Pose anchor;
    private float x, z, yaw, restSeconds, stepTime;
    private boolean seated, after, attentive, homing, homeBlocked, talking, atAnchor;
    private Point standFrom, standPoint;
    private Mode mode = Mode.REST;
    private Task task;
    private int taskIndex = -1, step;
    private List<Point> path = List.of();
    private int leg;
    private Point carlo;
    private Scene scene;

    public void update(float dt, Scene next) {
        scene = next;
        if (anchor == null || next.hold()) {
            settle(next.anchor());
            return;
        }
        anchor = next.anchor();
        if (atAnchor) {
            x = anchor.x();
            z = anchor.z();
            seated = anchor.seating() > 0;
            if (seated) yaw = anchor.yaw();
        }
        if (next.after() != after) {
            after = next.after();
            taskIndex = -1;
            if (mode == Mode.WORK) finishTask();
        }
        if (!Float.isFinite(dt) || dt <= 0) return;
        carlo = next.carlo();
        float distance = carlo == null ? Float.POSITIVE_INFINITY : (float)Math.hypot(carlo.x() - x, carlo.z() - z);
        boolean called = carlo != null && next.calling().stream().anyMatch(mark -> mark.near(carlo, NOTICE));
        if (distance < NOTICE || called) attentive = true;
        else if (distance > RELEASE) attentive = false;
        talking = next.talking();
        if (talking) {
            face(carlo, dt);
            return;
        }
        if (!called) homing = homeBlocked = false;
        else if (!homing && !homeBlocked) {
            homing = atAnchor || startTrip(null, Move.WALK);
            homeBlocked = !homing;
        }
        if (homing) {
            if (atAnchor) {
                face(carlo, dt);
                return;
            }
            walk(dt, Move.WALK);
            return;
        }
        if (attentive) {
            face(carlo, dt);
            return;
        }
        switch (mode) {
            case REST -> {
                if (atAnchor && !seated) turn(anchor.yaw(), dt);
                stepTime += dt;
                if (stepTime >= restSeconds) nextTask();
            }
            case WALK -> walk(dt, task == null ? Move.WALK : task.walk());
            case WORK -> {
                turn(task.station().yaw, dt);
                stepTime += dt;
                if (stepTime >= task.steps().get(step).seconds()) {
                    stepTime = 0;
                    if (++step >= task.steps().size()) finishTask();
                }
            }
        }
    }

    /** Maria's pose, or her scripted anchor while a film holds her or she has not left it. */
    public Pose pose(Pose scripted) {
        if (anchor == null || scene == null || scene.hold()) return scripted;
        Look look = attentive || homing || talking ? Look.CARLO : Look.AHEAD;
        if (atAnchor && !attentive && !talking && mode == Mode.REST && (seated || yaw == scripted.yaw())) return scripted;
        Move move;
        float phase = -1;
        if (talking) move = seated ? Move.SIT_TALK : Move.TALK;
        else if (homing && !atAnchor) move = Move.WALK;
        else if (attentive) move = seated ? Move.SIT : Move.IDLE;
        else if (mode == Mode.WALK) move = task == null ? Move.WALK : task.walk();
        else if (mode == Mode.WORK) {
            Step current = task.steps().get(step);
            move = current.move();
            if (move == Move.PLACE) phase = Math.min(.999f, stepTime / current.seconds());
        } else move = seated ? Move.SIT : Move.IDLE;
        return new Pose(scripted.id(), scripted.cast(), scripted.model(), x, z, yaw, seated ? 1 : 0,
            move, phase, look);
    }

    public float x() { return x; }
    public float z() { return z; }
    public boolean seated() { return seated; }
    public boolean atAnchor() { return atAnchor; }
    public boolean attentive() { return attentive; }
    public boolean homing() { return homing; }
    /** The station she is walking to or working at, or null at her own mark. */
    public Station station() { return task == null || mode == Mode.REST ? null : task.station(); }

    private void settle(Pose at) {
        anchor = at;
        x = at.x();
        z = at.z();
        yaw = at.yaw();
        seated = at.seating() > 0;
        atAnchor = true;
        if (mode != Mode.REST || task != null) {
            mode = Mode.REST;
            task = null;
            stepTime = 0;
            restSeconds = FIRST_REST;
            path = List.of();
        } else if (restSeconds == 0) restSeconds = FIRST_REST;
    }

    private void finishTask() {
        if (task != null && task.station() == null) {
            arriveHome();
            return;
        }
        nextTask();
    }

    private void nextTask() {
        var tasks = after ? AFTER : BEFORE;
        for (int tries = 0; tries < tasks.size(); tries++) {
            taskIndex = (taskIndex + 1) % tasks.size();
            Task next = tasks.get(taskIndex);
            if (next.station() == null && atAnchor) continue;
            if (next.station() != null && !usable(next.station())) continue;
            if (startTrip(next, next.walk())) return;
        }
        mode = Mode.REST;
        task = null;
        stepTime = 0;
        restSeconds = 3;
    }

    /** Route to a station, or home when station is null. Seated, she first steps out beside her seat. */
    private boolean startTrip(Task next, Move walk) {
        Point from = new Point(x, z);
        if (seated) from = stand(anchor);
        if (from == null) return false;
        Point goal = next == null || next.station() == null ? homeStand() : next.station().at();
        if (goal == null) return false;
        List<Point> route = from.near(goal, .02f) ? List.of(goal) : HousePlan.route(from, goal, this::allows);
        if (route.isEmpty()) return false;
        if (seated) {
            seated = false;
            x = from.x();
            z = from.z();
        }
        task = next == null ? task(null, walk, Move.IDLE, 4f) : next;
        path = route;
        leg = 0;
        step = 0;
        stepTime = 0;
        mode = Mode.WALK;
        atAnchor = false;
        return true;
    }

    private void walk(float dt, Move move) {
        float travel = dt * (move == Move.CARRY ? CARRY_SPEED : WALK_SPEED);
        while (travel > 0 && leg < path.size()) {
            Point target = path.get(leg);
            float dx = target.x() - x, dz = target.z() - z, length = (float)Math.hypot(dx, dz);
            if (length > 1e-4f) turn(VillageRoutines.heading(dx, dz), dt);
            if (length <= travel) {
                x = target.x();
                z = target.z();
                travel -= length;
                leg++;
            } else {
                x += dx / length * travel;
                z += dz / length * travel;
                travel = 0;
            }
        }
        if (leg < path.size()) return;
        if (homing || task == null || task.station() == null) arriveHome();
        else {
            mode = Mode.WORK;
            step = 0;
            stepTime = 0;
        }
    }

    private void arriveHome() {
        Pose at = anchor;
        x = at.x();
        z = at.z();
        seated = at.seating() > 0;
        if (seated) yaw = at.yaw();
        atAnchor = true;
        mode = Mode.REST;
        task = null;
        path = List.of();
        stepTime = 0;
        Task home = (after ? AFTER : BEFORE).stream().filter(t -> t.station() == null).findFirst().orElseThrow();
        restSeconds = home.steps().get(0).seconds();
    }

    private void face(Point target, float dt) {
        if (target == null || seated) return;
        float dx = target.x() - x, dz = target.z() - z;
        if (Math.hypot(dx, dz) > 1e-3) turn(VillageRoutines.heading(dx, dz), dt);
    }

    private void turn(float target, float dt) {
        float delta = ((target - yaw + 540) % 360) - 180;
        float stepAngle = TURN_RATE * dt;
        yaw = Math.abs(delta) <= stepAngle ? target : yaw + Math.signum(delta) * stepAngle;
    }

    private Point homeStand() {
        return anchor.seating() > 0 ? stand(anchor) : new Point(anchor.x(), anchor.z());
    }

    /** The nearest open floor beside a seat, from which the table is reachable on foot. */
    Point stand(Pose seat) {
        if (seat.seating() <= 0) return new Point(seat.x(), seat.z());
        var from = new Point(seat.x(), seat.z());
        if (from.equals(standFrom)) return standPoint;
        standFrom = from;
        standPoint = findStand(seat);
        return standPoint;
    }

    private Point findStand(Pose seat) {
        for (float r = .40f; r <= .801f; r += .05f) {
            for (int k = 0; k < 24; k++) {
                double a = Math.toRadians(k * 15);
                var p = new Point(seat.x() + (float)Math.sin(a) * r, seat.z() + (float)Math.cos(a) * r);
                if (allows(p) && !HousePlan.route(p, Station.TABLE.at(), this::allows).isEmpty()) return p;
            }
        }
        return null;
    }

    boolean usable(Station station) {
        Point at = station.at();
        if (!allows(at)) return false;
        for (Point mark : scene.marks()) if (mark.near(at, MARK_CLEARANCE)) return false;
        for (Point other : scene.others()) if (other.near(at, CAST_CLEARANCE)) return false;
        return true;
    }

    /** Floor Maria may cross: open, in the main room, off the front-door landing and clear of family marks. */
    boolean allows(Point p) {
        if (!HousePlan.inside(p.x(), p.z()) || !HousePlan.open(p.x(), p.z()) || p.x() > MAIN_EDGE) return false;
        if (doorway(p.x(), p.z())) return false;
        if (scene != null) for (Point other : scene.others()) if (other.near(p, CAST_BODY)) return false;
        return true;
    }

    /** The front-door landing just inside the entrance. */
    static boolean doorway(float x, float z) {
        return x > 1.30f && x < 2.70f && z > -.80f;
    }

    private static Task task(Station station, Move walk, Object... steps) {
        var list = new java.util.ArrayList<Step>();
        for (int i = 0; i < steps.length; i += 2) list.add(new Step((Move)steps[i], (Float)steps[i + 1]));
        return new Task(station, walk, List.copyOf(list));
    }
}
