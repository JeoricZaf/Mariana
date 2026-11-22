package com.mariana.model;

import java.util.List;

/** Broad game categories are not species identifications. All text is bundled for offline reading. */
public final class FishGuide {
    public record Source(String title, String url) {}
    public record Page(String group, String habitat, String diet, String note, List<Source> sources) {}
    private static final Source LOCAL = new Source("BFAR: Philippine small pelagic fish list",
        "https://customs.gov.ph/wp-content/uploads/2025/05/2025CMC-94-2025.pdf");
    private static Source source(String title, String url) { return new Source(title, url); }
    public static Page page(Fish.Species species) {
        return switch (species) {
            case SARDINE -> new Page("Sardines / several species", "Small pelagic fish: they live in the water column.",
                "Many sardinellas feed mainly on tiny drifting animals called zooplankton.",
                "Tamban can refer to several Philippine sardines. A common name alone does not identify a species.",
                List.of(LOCAL, source("FAO: small pelagic feeding ecology", "https://www.fao.org/4/an020e/an020e.pdf")));
            case ROUND_SCAD -> new Page("Round scads / Decapterus species", "Schooling fish of coastal and open waters.",
                "Shortfin scad, one round scad, eats small planktonic invertebrates.",
                "Galunggong covers several scads. This drawing represents the group, not an exact identification.",
                List.of(LOCAL, source("FAO: shortfin scad", "https://www.fao.org/4/x2400e/x2400e54.pdf")));
            case MACKEREL -> new Page("Mackerels / several species", "Many Rastrelliger mackerels live over continental shelves.",
                "Rastrelliger mackerels eat plankton; the mix varies between species.",
                "Plankton includes drifting plants and animals. Small pelagic fish connect this food to larger predators.",
                List.of(LOCAL, source("FAO: small pelagic feeding ecology", "https://www.fao.org/4/an020e/an020e.pdf")));
            case FLYING_FISH -> new Page("Flying fishes / Exocoetidae", "Surface waters of the sea.",
                "Most flying fishes have small mouths and eat plankton.",
                "Their large fins let them glide above water. They do not flap their fins like a bird's wings.",
                List.of(LOCAL, source("Australian Museum: a flyingfish", "https://australian.museum/learn/animals/fishes/a-flyingfish-cheilopogon-sp/")));
            case TREVALLY -> new Page("Trevallies / part of Carangidae", "Marine waters; habitat differs between trevally species.",
                "Many eat fish. Some also eat crustaceans and molluscs.",
                "The jack family includes trevallies and scads, yet their diets can be very different.",
                List.of(source("Smithsonian: the jack family", "https://biogeodb.stri.si.edu/sftep/en/thefishes/taxon/1240")));
            case TUNA -> new Page("Tunas / several species", "Open-water marine fish; individual species have different ranges.",
                "Adult yellowfin tuna, one tuna species, eat fish, squid and crustaceans.",
                "Tuna is a group name. A fact about yellowfin does not necessarily describe every tuna.",
                List.of(LOCAL, source("NOAA: Pacific yellowfin tuna", "https://www.fisheries.noaa.gov/species/pacific-yellowfin-tuna/seafood")));
            default -> new Page("Earlier voyage record", "This older catch label does not identify an exact species.",
                "No verified diet is assigned to this older game category.",
                "Your record is preserved. Explore the current fish groups to build your field guide.", List.of());
        };
    }
    private FishGuide() {}
}
