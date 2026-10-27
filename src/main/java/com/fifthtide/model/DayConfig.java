package com.fifthtide.model;

import java.util.List;

/** Immutable content and difficulty for one day. Difficulty changes data, not five copies of the game. */
public record DayConfig(int day, float durationSeconds, int foodTarget, String name,
                        String story, String forecast, float baseStorm,
                        float minEventDelay, float maxEventDelay, int maxHazards) {
    private static final List<DayConfig> DAYS = List.of(
        new DayConfig(1, 180f, 5, "A quiet promise",
            "It is five in the morning on the eastern Philippine coast. Your family waits on shore while Bantay settles onto the deck of your wooden bangka. Bring fish home first. Sell only what is left. The older fishers say these seasons have become harder to read; this week will test the boat and your judgment.",
            "Fair breaks, passing showers, and light gusts. Learn the shoals, bucket bailing at the rails, roof shade, and hull seams.", .12f, 52f, 66f, 1),
        new DayConfig(2, 180f, 10, "Changing winds",
            "Wind pulls at the harbour flags before sunrise. Bantay watches loose equipment while you check the rod. A poor evening does not end the voyage, but it leaves less money for improvements. Today, keep an eye on the deck and jump repeatedly on the raised side when the boat begins to tilt.",
            "Strong winds can displace your rod. Counterbalance waves by repeatedly jumping on the indicated side.", .32f, 42f, 56f, 2),
        new DayConfig(3, 180f, 15, "Under the white sun",
            "The wind falls and the morning turns unusually hot. Beneath the fabric roof there is a little relief. Your family needs a larger catch, but staying out in the glare too long can end the day. Listen to Bantay and leave time to rest in the shade.",
            "Heatwaves between squalls. Reach roof shade before heat exposure becomes fatal.", .28f, 39f, 51f, 2),
        new DayConfig(4, 180f, 20, "The warning",
            "The storm has a name now. Radio reports warn the coastal communities to prepare. You check the boat with what the previous catches allowed you to buy. There is still food to bring home. Work carefully, and leave yourself a way out of every problem.",
            "Stronger gusts, waves, heat breaks, and rain. Use the bucket before flooding damages the hull; watch for sharks at the rails.", .65f, 34f, 46f, 2),
        new DayConfig(5, 180f, 25, "The fifth tide",
            "One last day. A typhoon is closing the harbour, and your family is counting on what you can bring home. Bantay stays close as the sky darkens. Keep the bangka level, recover loose gear, and bucket out the water. Whatever the catch, your family needs you to return.",
            "Typhoon bands reduce visibility and flood the boat. Watch hull durability, heat, balance, and shark packs.", .90f, 30f, 42f, 3)
    );

    public static DayConfig forDay(int day) {
        if (day < 1 || day > DAYS.size()) throw new IllegalArgumentException("Day must be 1..5");
        return DAYS.get(day - 1);
    }

    public static List<DayConfig> all() { return DAYS; }
}
