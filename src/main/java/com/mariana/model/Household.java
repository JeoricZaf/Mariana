package com.mariana.model;

/**
 * What the family needs from one Day's catch: the family provision (fish for the table, in grams) and
 * the bills (fuel, ice and the electric bill, in PHP). The need is set at dawn and does not change
 * during the Day. Yesterday matters: half of a shortfall carries into today's provision, half of a
 * surplus eases it, and bills the wallet could not cover carry over in full.
 */
public final class Household {
    public static final int FUEL = 80, ICE = 30, ELECTRIC = 350, ELECTRIC_DAY = 4;
    /** Fish for the table on Days 1..5: Papa's gentle Day, Mama and Carlo, Vincent's homecoming, then three. */
    private static final int[] TABLE_GRAMS = {400, 600, 1500, 900, 900};

    /** One Day's need. {@code carriedBills} are yesterday's unpaid bills. */
    public record Need(int day, int foodGrams, int fuel, int ice, int electric, int carriedBills) {
        public Need {
            if (foodGrams < 0 || fuel < 0 || ice < 0 || electric < 0 || carriedBills < 0)
                throw new IllegalArgumentException("Negative household need");
        }
        public int bills() { return fuel + ice + electric + carriedBills; }
    }

    private Household() {}

    /** The family provision before yesterday's carry-over. */
    public static int tableGrams(int day) {
        if (day < 1 || day > 5) throw new IllegalArgumentException("Day must be 1..5");
        return TABLE_GRAMS[day - 1];
    }

    /**
     * A story Day's need. Day 1 is Papa's: no bills and no carry-over (sixteen years pass before Day 2).
     *
     * @param yesterday the previous Day's family record, or null
     */
    static Need forDay(int day, FamilyDay yesterday, int unpaidBills) {
        int base = tableGrams(day);
        int food = base;
        boolean carries = day >= 3 && yesterday != null && yesterday.byWeight() && yesterday.day() == day - 1;
        if (carries) {
            int surplus = Math.max(0, yesterday.provided() - yesterday.target());
            food = Math.max(base / 2, base + yesterday.shortfall() / 2 - surplus / 2);
        }
        if (day == 1) return new Need(day, food, 0, 0, 0, 0);
        return new Need(day, food, FUEL, ICE, day == ELECTRIC_DAY ? ELECTRIC : 0, day == 2 ? 0 : unpaidBills);
    }

    /** Endless has no family at the table, only the bangka's fuel and ice. */
    static Need forEndless(int day, int unpaidBills) {
        return new Need(day, 0, FUEL, ICE, 0, unpaidBills);
    }
}
