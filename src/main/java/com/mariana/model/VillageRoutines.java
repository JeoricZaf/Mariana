package com.mariana.model;

import java.util.ArrayList;
import java.util.List;

import com.mariana.model.NpcStaging.Cast;
import com.mariana.model.NpcStaging.Look;
import com.mariana.model.NpcStaging.Move;
import com.mariana.model.NpcStaging.Pose;

/**
 * Looping village routines sampled from a clock: Bystanders walking, working and chatting,
 * the boat mechanic at his bench, and the Neighbours' small chores while they wait. World metres.
 */
final class VillageRoutines {
    private static final float WALK_SPEED = 1.05f, CARRY_SPEED = .85f, TURN_SECONDS = .6f;

    /** One stretch of a routine: standing at a mark, or walking to it from the previous one. */
    record Leg(Move move, float seconds, float x, float z, float yaw, boolean walking) {}

    /** A loop of legs starting and ending at the same mark. */
    static final class Rounds {
        private final List<Leg> legs = new ArrayList<>();
        private float x, z, yaw, total;

        Rounds(float x, float z, float yaw) {
            this.x = x;
            this.z = z;
            this.yaw = yaw;
        }

        Rounds stay(Move move, float seconds) { return stay(move, seconds, yaw); }

        Rounds stay(Move move, float seconds, float yaw) {
            this.yaw = yaw;
            return add(new Leg(move, seconds, x, z, yaw, false));
        }

        Rounds walk(Move move, float toX, float toZ) {
            float speed = move == Move.CARRY ? CARRY_SPEED : WALK_SPEED;
            float seconds = (float)Math.hypot(toX - x, toZ - z) / speed;
            yaw = heading(toX - x, toZ - z);
            x = toX;
            z = toZ;
            return add(new Leg(move, seconds, toX, toZ, yaw, true));
        }

        private Rounds add(Leg leg) {
            legs.add(leg);
            total += leg.seconds();
            return this;
        }

        List<Leg> legs() { return List.copyOf(legs); }
        float total() { return total; }

        /** Where the routine stands at a clock; offset (0..1) staggers people sharing a routine. */
        Pose sample(String id, float clock, float offset, Look look) {
            float t = total <= 0 ? 0 : (float)(((clock + offset * total) % total + total) % total);
            int index = 0;
            while (index < legs.size() - 1 && t >= legs.get(index).seconds()) t -= legs.get(index++).seconds();
            Leg leg = legs.get(index), previous = legs.get((index + legs.size() - 1) % legs.size());
            float progress = leg.seconds() <= 0 ? 1 : Math.min(1, t / leg.seconds());
            float px = leg.walking() ? previous.x() + (leg.x() - previous.x()) * progress : leg.x();
            float pz = leg.walking() ? previous.z() + (leg.z() - previous.z()) * progress : leg.z();
            float facing = angle(previous.yaw(), leg.yaw(), ease(t / TURN_SECONDS));
            float phase = leg.move() == Move.PLACE || leg.move() == Move.PICKUP ? Math.min(.999f, progress)
                : -1 - fraction(offset + index * .37f);
            return new Pose(id, Cast.NEIGHBOUR, id, px, pz, facing, 0, leg.move(), phase, look);
        }
    }

    /** A conversation: the speaker turn passes round the group every few seconds. */
    static List<Pose> group(float clock, float slot, float offset, Move[] listening, Member... members) {
        var people = new ArrayList<Pose>(members.length);
        double cx = 0, cz = 0;
        for (Member member : members) {
            cx += member.x() / members.length;
            cz += member.z() / members.length;
        }
        int turn = (int)Math.floor(Math.max(0, clock) / slot + offset * members.length);
        for (int i = 0; i < members.length; i++) {
            Member member = members[i];
            Move move = turn % members.length == i ? Move.TALK : listening[(turn + i) % listening.length];
            if (!NpcStaging.supports(member.id(), move)) move = Move.IDLE;
            float yaw = heading((float)cx - member.x(), (float)cz - member.z());
            people.add(new Pose(member.id(), Cast.NEIGHBOUR, member.id(), member.x(), member.z(), yaw, 0, move,
                -1 - fraction(offset + i * .29f + turn * .13f), Look.AHEAD));
        }
        return people;
    }

    record Member(String id, float x, float z) {}

    // Carlo's lanes from the landing to the house stay clear; marks below are checked by StoryRunnerChecks.
    private static final Move[] CHAT = {Move.LISTEN, Move.NOD, Move.FOLD_ARMS};
    private static final Move[] WORRY = {Move.FOLD_ARMS, Move.LISTEN, Move.FOLD_ARMS, Move.NOD};
    private static final Move[] CHEER = {Move.NOD, Move.LISTEN, Move.GREET, Move.FOLD_ARMS};
    private static final Move[] PAIR = {Move.HOLD, Move.IDLE, Move.IDLE};

    /** Bystanders for a day. Rain sends most of them home; the rest shelter under the boathouse roof. */
    static List<Pose> bystanders(int day, boolean dry, boolean morning, float clock) {
        if (day < 1 || day > 5) return List.of();
        var people = new ArrayList<Pose>();
        if (!dry) {
            if (morning && day == 1) return List.of();
            if (morning || day <= 4) {
                people.addAll(group(clock, 6.5f, .10f, PAIR,
                    new Member("salt-towel", -21.5f, -7.0f), new Member("pandan-brim", -21.5f, -8.4f)));
            }
            if (!morning && day >= 2 && day <= 4) {
                people.addAll(group(clock, 5.5f, .40f, WORRY, new Member("ecru-sando", -21.0f, 4.0f),
                    new Member("ochre-tee", -22.4f, 4.0f), new Member("brick-jersey", -21.7f, 5.21f)));
            }
            return List.copyOf(people);
        }
        if (morning) {
            // Before dawn the shore crews ready their boats in near silence.
            people.add(netMender(clock, -8.5f, -9.5f, .05f));
            if (day == 1) people.add(new Rounds(-8.5f, -10.9f, 0).stay(Move.IDLE, 5).stay(Move.HOLD, 4)
                .stay(Move.IDLE, 3, 40).sample("salt-towel", clock, .3f, Look.AHEAD));
            else people.add(shoreCarrier(clock, -7.5f, -11.5f, -16.5f, .55f));
            if (day == 5) {
                // After the storm night: checking the boathouse for damage.
                people.add(new Rounds(-21.5f, 2.0f, 0).walk(Move.WALK_RELAXED, -21.5f, 7.5f)
                    .stay(Move.CROUCH, 4, 270).stay(Move.FOLD_ARMS, 3, 180)
                    .walk(Move.WALK_RELAXED, -21.5f, 2.0f).stay(Move.IDLE, 3, 270)
                    .sample("indigo-blouse", clock, .2f, Look.AHEAD));
                people.add(new Rounds(-21.5f, -7.0f, 270).stay(Move.KNEEL, 6).stay(Move.IDLE, 3, 180)
                    .stay(Move.CROUCH, 4, 270).sample("sea-glass-dress", clock, .6f, Look.AHEAD));
            }
            return List.copyOf(people);
        }
        if (day == 5) return List.of();
        if (day == 1) {
            return group(clock, 6.0f, 0, PAIR,
                new Member("salt-towel", -8.5f, -9.5f), new Member("pandan-brim", -8.5f, -10.9f));
        }
        switch (day) {
            case 2 -> {
                people.add(shoreCarrier(clock, -7.5f, -11.5f, -16.5f, .15f));
                people.add(netMender(clock, -8.5f, -9.5f, .62f));
                people.addAll(tindahan(clock, CHAT, .24f));
                people.add(laneWalker("indigo-blouse", clock, Move.WALK_RELAXED, -16, -16, -16, -26, .48f));
                people.add(new Rounds(-19.7f, 11.4f, 0).stay(Move.SIT_GROUND, 10).stay(Move.CROUCH, 4, 20)
                    .stay(Move.SIT_GROUND, 8, 0).stay(Move.IDLE, 3, 300)
                    .sample("sea-glass-dress", clock, .73f, Look.AHEAD));
            }
            case 3 -> {
                // Vincent's homecoming: the north lane gathers to talk while food and chairs are carried about.
                people.addAll(group(clock, 5.0f, .36f, CHEER, new Member("ecru-sando", -18.7f, -20.5f),
                    new Member("ochre-tee", -20.1f, -20.5f), new Member("brick-jersey", -19.4f, -19.29f)));
                people.add(laneWalker("indigo-blouse", clock, Move.CARRY, -16, -26, -16, -16, .61f));
                people.add(new Rounds(-21.5f, 7.5f, 180).walk(Move.WALK_RELAXED, -21.5f, 2.0f)
                    .stay(Move.KNEEL, 6, 270).stay(Move.KNEEL, 2.4f).walk(Move.CARRY, -21.5f, 7.5f)
                    .stay(Move.SIT_GROUND, 7, 90).stay(Move.IDLE, 2, 180)
                    .sample("sea-glass-dress", clock, .12f, Look.AHEAD));
                people.addAll(group(clock, 6.5f, .55f, PAIR,
                    new Member("salt-towel", -9.5f, 11.2f), new Member("pandan-brim", -9.5f, 12.6f)));
            }
            default -> {
                // Day 4: the storm is coming, so the shore secures boats and the tindahan worries.
                people.add(shoreCarrier(clock, -8.0f, -10.5f, -16.5f, .33f));
                people.add(new Rounds(-6.5f, -12.0f, 90).stay(Move.HOLD, 4).stay(Move.PICKUP, 2.4f)
                    .stay(Move.IDLE, 2, 60).stay(Move.PICKUP, 2.4f, 90)
                    .sample("pandan-brim", clock, .81f, Look.AHEAD));
                people.addAll(tindahan(clock, WORRY, .52f));
                people.add(laneWalker("indigo-blouse", clock, Move.CARRY, -25, -21, -17, -21, .09f));
                people.add(new Rounds(-21.5f, 2.0f, 0).walk(Move.WALK_RELAXED, -21.5f, 7.5f)
                    .stay(Move.CROUCH, 5, 270).walk(Move.WALK_RELAXED, -21.5f, 2.0f).stay(Move.FOLD_ARMS, 4, 90)
                    .sample("sea-glass-dress", clock, .44f, Look.AHEAD));
            }
        }
        return List.copyOf(people);
    }

    private static List<Pose> tindahan(float clock, Move[] listening, float offset) {
        return group(clock, 5.5f, offset, listening, new Member("ecru-sando", -18.7f, -11.55f),
            new Member("ochre-tee", -20.1f, -11.55f), new Member("brick-jersey", -19.4f, -10.34f));
    }

    private static Pose netMender(float clock, float x, float z, float offset) {
        return new Rounds(x, z, 90).stay(Move.HOLD, 4).stay(Move.PICKUP, 2.5f).stay(Move.IDLE, 3, 60)
            .stay(Move.PICKUP, 2.5f, 90).sample("pandan-brim", clock, offset, Look.AHEAD);
    }

    private static Pose shoreCarrier(float clock, float x, float fromZ, float toZ, float offset) {
        return new Rounds(x, fromZ, 180).walk(Move.CARRY, x, toZ).stay(Move.PICKUP, 2.4f, 90)
            .stay(Move.IDLE, 2, 0).walk(Move.WALK, x, fromZ).stay(Move.HOLD, 3, 90).stay(Move.IDLE, 2)
            .sample("salt-towel", clock, offset, Look.AHEAD);
    }

    private static Pose laneWalker(String id, float clock, Move move, float fromX, float fromZ,
                                   float toX, float toZ, float offset) {
        float back = heading(fromX - toX, fromZ - toZ), out = heading(toX - fromX, toZ - fromZ);
        return new Rounds(fromX, fromZ, out).walk(move, toX, toZ).stay(Move.IDLE, 3, back + 60)
            .stay(Move.FOLD_ARMS, 4, back).walk(move, fromX, fromZ).stay(Move.IDLE, 3, out - 60)
            .sample(id, clock, offset, Look.AHEAD);
    }

    /** The boat mechanic kneels at his work while Carlo is away and turns to him at the upgrade trigger. */
    static Pose boatMechanic(int day, VillageLayout.Point carlo, float clock) {
        if (day < 1 || day > 4) return null;
        var shop = VillageLayout.SHOP;
        if (carlo.near(shop, VillageLayout.REACH)) {
            return new Pose("silt-shirt", Cast.NEIGHBOUR, "silt-shirt", shop.x(), shop.z(),
                heading(carlo.x() - shop.x(), carlo.z() - shop.z()), 0, Move.IDLE, -1.86f, Look.CARLO);
        }
        return new Rounds(shop.x(), shop.z(), 270).stay(Move.KNEEL, 7).stay(Move.IDLE, 3, 90)
            .stay(Move.HOLD, 4).stay(Move.CROUCH, 5, 270).stay(Move.PICKUP, 2.4f)
            .sample("silt-shirt", clock, .86f, Look.AHEAD);
    }

    /** A Neighbour's small chores at her mark, facing the banner; Carlo nearby stops them. */
    static Rounds neighbourChores(String id, VillageLayout.Point at, float yaw, boolean pace) {
        var rounds = new Rounds(at.x(), at.z(), yaw);
        return switch (id) {
            case "lina" -> rounds.stay(Move.IDLE, 4).stay(Move.PLACE, 2.6f).stay(Move.HOLD, 3.5f).stay(Move.IDLE, 3);
            case "rosa" -> {
                if (!pace) yield rounds.stay(Move.IDLE, 5).stay(Move.HOLD, 3).stay(Move.IDLE, 3);
                double r = Math.toRadians(yaw);
                float x = at.x() + (float)Math.sin(r) * ROSA_PACE, z = at.z() + (float)Math.cos(r) * ROSA_PACE;
                yield rounds.stay(Move.IDLE, 5).stay(Move.HOLD, 3).walk(Move.WALK, x, z).stay(Move.IDLE, 3, yaw)
                    .walk(Move.WALK, at.x(), at.z()).stay(Move.IDLE, 2, yaw);
            }
            case "beto" -> rounds.stay(Move.IDLE, 4).stay(Move.PLACE, 2.4f).stay(Move.IDLE, 2).stay(Move.HOLD, 4);
            default -> rounds.stay(Move.IDLE, 6).stay(Move.HOLD, 3);
        };
    }

    /** How far Rosa steps out toward the banner and back. */
    static final float ROSA_PACE = .6f;

    /** Degrees about +Y for a direction: 0 faces +Z, 90 faces +X. */
    static float heading(float dx, float dz) {
        return (float)Math.toDegrees(Math.atan2(dx, dz));
    }

    static float angle(float start, float end, float t) {
        return start + (((end - start + 540) % 360) - 180) * t;
    }

    private static float fraction(float t) {
        return t - (float)Math.floor(t);
    }

    private static float ease(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private VillageRoutines() {}
}
