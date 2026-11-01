# Fifth Tide: object-oriented programming guide

This guide maps the running game to its Java source. The academic objective is
to explain how responsibilities and rules are represented by objects. The
specific marking rubric has not been supplied, so the guide documents the
implemented concepts rather than claiming compliance with an unknown rubric.

## 1. The object model

`GameSession` owns the campaign state and coordinates smaller objects. It does
not render 3D graphics or read keyboard events. The main application translates
input into domain actions and builds presentation snapshots for the renderer.

| Class / record | Responsibility |
| --- | --- |
| `GameSession` | Current day, phase transitions, fish-loop orchestration, event scheduling, upgrades, dawn checkpoint, saving |
| `DayConfig` | Immutable story, duration, food target, weather, and event settings for one day |
| `Fish`, `Fish.Species`, `FishView` | A landed catch, persisted rarity/price data, and immutable living-fish identity/position/activity |
| `FishingLine` | Charged cast, real fish approach/bite ownership, hook, tension, reeling and loss/landing |
| `BoatDeck` | Measured walking floor, swept movement, station anchors and hauling clearance |
| `FishingRod` | Upgrade-dependent attraction, hook window, reel speed and strain |
| `Fisherman` | Position / interaction context, gear availability, and a specific heat status; no general health meter |
| `Ocean` | Seeded living fish schools/groups/singles, movement, stable identities and replenishment |
| `Dog` | Retired source retained for history; not part of active gameplay |
| `Boat` | Water, durability, and owned hull, roof, pump, and crate components |
| `Hull` | Durability, damage, repair, and upgrade-dependent protection |
| `BoatRoof` | Shade recovery and rain protection |
| `BilgePump` | Pumping and patching capability |
| `CatchCrate` | Latch warning time, securing time, and catch-loss protection |
| `Wallet` | A balance with controlled spending and crediting |
| `Hazard` | Shared disaster identity, location, resolution, and behavior contract |
| `LeakHazard` | A persistent breach that admits water until patched |
| `WaveHazard` | A lateral balance challenge: hold E to grip both inside rails and follow the boat-relative HOLD A / HOLD D cue |
| `CrateHazard` | A timed threat to the current catch |
| `WindHazard` | Displaced equipment that must be recovered |
| `HeatwaveHazard` | Exposure that requires a break in shade |
| `TyphoonHazard` | Reduced visibility and sustained rain / water pressure |
| `SharkHazard` | Warning, repeated hull bites, spear-hit cooldown, and retreat after two hits |
| `StatusEffect` / `HeatStatus` | A bounded temporary condition with its own fatal threshold |
| `FamilyState` / `FamilyDay` | Consecutive completed-day deliveries and shortfalls, used in later story feedback |
| `SettlementPlanner` | Reserves the cheapest physical fish for food, then sells only the remainder |
| `Settlement` | Immutable food-reservation and sale result |
| `SpotView`, `HazardView`, `FishingView`, `UpgradeOffer` | Read-only values consumed by presentation code |

## 2. Inheritance

`Hazard` is an abstract superclass. Its subclasses share identity, position, and
the resolved-state mechanism, while each supplies different disaster behavior.
The proposal calls this base `Disaster`; the executable's source uses `Hazard`.

```mermaid
classDiagram
    direction TB
    class Hazard {
        <<abstract>>
        -int id
        -boolean resolved
        +severity() float
        +progress() float
        +timeRemaining() float
        update(dt, context, braced)
    }
    Hazard <|-- WindHazard
    Hazard <|-- WaveHazard
    Hazard <|-- HeatwaveHazard
    Hazard <|-- TyphoonHazard
    Hazard <|-- SharkHazard
```

The inheritance is useful because wind, waves, heat, a typhoon, and sharks share a
disaster lifecycle while their timing and responses differ. Additional
`LeakHazard` and `CrateHazard` classes use that same contract. Fish species
remain enum data; their seven small input challenges do not require a separate
fish subclass for each response. `Fish.Minigame` identifies the response rule;
`GameSession` enforces it and the common catch/cleanup lifecycle.

**Presentation demonstration:** open `Hazard.java`, then compare the `update`
implementations in `WindHazard.java` and `WaveHazard.java`. Show a threat in the
game and explain why a wave needs a different response even though both use
the same base class.

## 3. Polymorphism

The session holds a `List<Hazard>`. Its update loop invokes the same operation
on each item:

```java
for (Hazard hazard : activeHazards) {
    hazard.update(dt, hazardContext, braced);
}
```

Java dispatches the call to the concrete subclass at runtime. The session does
not need a separate update loop for every hazard. A future hazard can inherit
the contract and join the same collection.

The `view()` method also invokes overridden methods such as `severity()`, so
the UI can display a common hazard card without owning each disaster's rules.

## 4. Composition

The `Boat` contains component objects. Its hull, roof, pump, and crate are created
with the boat and owned by it.

```mermaid
classDiagram
    direction TB
    Boat *-- Hull
    Boat *-- BoatRoof
    Boat *-- BilgePump
    Boat *-- CatchCrate
```

This permits independent upgrades. Improving the bucket/repair kit changes
water removal and patching through `BilgePump`; it does not require a new boat subclass for every possible
combination of equipment. `GameSession` likewise owns a `Boat`, `FishingRod`,
`Wallet`, `Fisherman`, `Ocean`, `FishingLine`, `FamilyState`, catches, and current hazards.

**Presentation demonstration:** buy a bucket/repair-kit upgrade and show the changed
capability. Then point to the `Boat` component fields and `BilgePump` methods.

## 5. Encapsulation and invariants

Encapsulation protects rules as well as fields.

- `Wallet.balance` is private. Package-scoped `spend` rejects negative costs
  and insufficient funds; the UI cannot assign an arbitrary balance.
- Boat flooding is modified through domain operations and bounded to valid
  values. UI code reads the result without changing the field directly.
- `GameSession.buyUpgrade` checks the current phase, maximum level, price,
  and available balance before applying an upgrade.
- `GameSession.catches()` returns a copy. Presentation code cannot remove fish
  behind the settlement system's back.
- `Settlement` makes its fish lists immutable, preserving the record of which
  physical fish fed the family and which were sold.
- `retryDay()` restores a consistent dawn snapshot. It does not retain money
  or catches earned during a failed attempt.
- `FamilyState.record` accepts completed days in order and once each. Its
  immutable history protects earlier food shortages from being silently
  erased by a retry of a later day.
- `StatusEffect` clamps intensity and exposes a specific fatal threshold.
  `HeatStatus` is heat exposure, not a hidden general-purpose health bar.
- Spear actions pass through the session's phase, free-hand, and distance
  checks before a shark accepts a hit. The hazard owns its hit cooldown and
  resolution; the renderer cannot remove it by drawing a spear animation.

**Presentation demonstration:** try to buy an unaffordable upgrade. Show that
the balance is unchanged and that no upgrade was applied. Explain that the
rule lives in the domain model even if the UI button also looks disabled.

## 6. Abstraction and immutable views

The abstract `Hazard` specifies the operations every hazard must implement.
Consumers work with that contract while each subclass hides its calculations.
`StatusEffect` provides a second meaningful abstract contract for temporary
conditions. `Ocean` hides random encounter and timing calculations behind
domain methods called by the session.

Records such as `SpotView` and `HazardView` provide snapshots. The renderer can
draw a sparkling spot or leak warning without receiving permission to mutate
the live simulation. `SceneState` is a presentation-only transfer object; its
public render fields are intentionally separate from protected game rules.

## 7. Data-driven progression

The five days are five `DayConfig` values, not five copies of gameplay code.
All days use the same movement, fishing, hazard, and settlement systems. Story,
food requirement, weather, and event settings change through configuration.

The difficulty values are straightforward to inspect in `DayConfig.java`.
Upgrade prices and descriptions are in `UpgradeId.java`. Fish values are in
`Fish.java`.

## 8. State transitions and persistence

The domain phases are:

```mermaid
flowchart TD
    S["Day story"] --> P["Fishing and emergencies"]
    P --> D["Sunset settlement"]
    P -->|"Fatal disaster or hull failure"| F["Game over"]
    D -->|"Record delivery, days 1–4"| U["Upgrade shop"]
    U -->|"Next day"| S
    D -->|"Record delivery, day 5"| W["Campaign complete"]
    F -->|"Retry current dawn"| S
```

Food shortages are recorded by `FamilyState`; they do not force a retry. This
follows the supplied proposal on page 4. There is no previous-day replay
operation. New Game starts a new campaign.
Saving during active play records the current day's dawn checkpoint, so
continuing does not need to reproduce a partially updated 3D scene. Shop and
completed-campaign states retain their settlement information. The model
validates save-file values before loading them.

## 9. Why the model can be tested without graphics

The model has no LibGDX imports. Tests can advance time, choose actions, and
inspect results without a window, GPU, sound device, or keyboard. Seeded
randomness makes a retry repeat the same day's event streams. Delta-time
substeps keep event progression consistent when a large time increment is
supplied by a test.

The meaningful tests exercise food reservation before sale, persistent family
shortfalls, duplicate-sale prevention, illegal purchases, fishing timing, day
retry, save/load, hazard responses, and five-day progression. Run them with:

```sh
python3 tools/build.py --test
```

## 10. A short classroom demonstration

1. Start a day and identify the visible family food target.
2. Catch fish and explain that species' prompt, then compare it with a different response such as alternating keys or rhythm.
3. Handle a weather event or shark and explain the inherited hazard contract.
4. At sunset, show which fish are reserved and which are sold.
5. Buy an upgrade and explain the composed component that changed.
6. Show a failed action or model test proving an invariant is protected.
7. Open the small class diagrams and connect each example to source code.

Read and understand the implementation before presenting it. Adjust the
explanation to the actual requirements your instructor gives your team.

## 11. Differences from the proposal's illustrative UML

The supplied proposal's diagrams are a planning baseline. The actual diagrams
in this guide describe the implementation that is shipped:

- The proposed `Disaster` superclass is named `Hazard`, and its time-stepped
  `update` contract serves the role of the illustrative `makeDisaster` method.
- `Hull` serves the proposed `BoatHull` responsibility; `BoatRoof` is an actual
  composed component.
- The proposed `DayManager`, `DisasterScheduler`, and `Shop` responsibilities
  are currently coordinated in `GameSession`, with immutable `DayConfig` and
  `UpgradeOffer` data. They are not represented as separate classes merely to
  match names in the draft.
- Fish species are an enum with rarity and timing data, and the fishing rod has an
  encapsulated upgrade level. The proposal's separate fish-species and rod
  subclasses are intentionally not fabricated. Inheritance and polymorphism
  are demonstrated by the disasters and the `StatusEffect` hierarchy.
- Movement input is handled by the application, while `Fisherman` holds the
  interaction context needed by heat, gear, and wave rules. Rendering never
  owns the family-settlement or spending rules.

If the instructor specifically requires the proposed fish/rod subclass
hierarchies or separate managers, those would be explicit next refinements.
The current guide does not claim those classes already exist.

## Playtest update

DayConfig now provides 180-second days. Fish.Species keeps common, uncommon,
and rare pricing as enum data; no artificial fish subclasses were added.
GameSession owns the 5 m cast-range check and nearby pet operation. Seeded rain
varies visibility without changing the hazard inheritance contract. The input
MouseLookFilter suppresses cursor warps after pause/help transitions, while
SceneState carries presentation-only action, rod, weather, and pet values.
The shark follows the existing hazard update contract and damages the composed
Hull through Boat. Fishing challenges share the cast lifecycle and reward path:
regardless of species response, a successful challenge creates one physical fish.
GameSession owns the challenge rules; FishingView exposes the species, reel or
marker progress, target band, release prompt, required key, press count, and
immutable rhythm beat schedule as presentation data. The application sends
fresh key presses through `FishingButtons`; held A/D used for a mackerel cannot
leak into walking when the challenge ends. The model remains independent of
LibGDX keys and receives plain characters through `pressFishingKey`. All seven
species use the existing schema-2 name encoding; original enum names remain
valid so completed saves retain their exact catches and payments.

The easier balance uses DayConfig targets of day * 5 and half-size fish payouts
and upgrade prices. FamilyState records new results against current DayConfig;
FamilyDay can also represent historical day * 10 results. Loading completed
settlements uses their recorded target and economy version, preserving the
meaning of past shortfalls and earnings. Schema 2 economy 1/2 remain readable;
economy 3 represents current payouts. Wallet balances and purchased gear survive.
