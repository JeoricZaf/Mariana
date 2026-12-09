# Mariana

A five-day first-person fishing story. Carlo fishes Sogod Bay by day and comes home to his family and village.

## People

**Carlo**:
The player character. He is 8 on Day 1 and 24 from Day 2 on. The game is seen through his eyes; at most his hands show.
_Avoid_: Player, hero

**Augustin**:
Carlo's father, called Papa (or Pa) in lines. He is alive only on Day 1 and dies a year before Day 2.
_Avoid_: Father, fisherman (for the person), Tatay, Tay

**Maria**:
Carlo's mother, called Mama (or Ma) in lines.
_Avoid_: Mother, mom, Nanay, Nay

**Vincent**:
Carlo's younger brother. A small boy on Day 1. On Day 3 he comes home a young man after passing his engineering board exam; he is seen again from Day 4 on.
_Avoid_: Brother, little brother

## The day

**Day**:
One of the five playable days. Each has its own family provision, bills, weather and story.
_Avoid_: Level, chapter, stage

**Morning**:
The part of a day before at sea, before dawn, when Carlo is on foot at home and in the village on his way to the bangka.
_Avoid_: Prologue, intro, ashore (for the morning)

**At sea**:
The part of a day spent fishing from the bangka.
_Avoid_: Fishing phase, gameplay

**Ashore**:
The part of a day after the bangka lands, when Carlo is on foot in the village and the house.
_Avoid_: Shore phase, land phase, homecoming

**Shore**:
The waterline where the bangka lands.
_Avoid_: Beach, dock

**Village**:
Barangay Trintsera, the place Carlo walks through when ashore.
_Avoid_: Town, map

**Checkpoint**:
The saved point the game returns to on retry or reload: the start of the current day while at sea, or the shore, purchases and finished scenes once ashore.
_Avoid_: Save file, save state, autosave

## Story

**Scene**:
A scripted run of lines that a trigger starts.
_Avoid_: Event, sequence

**Monologue**:
A scene that plays while Carlo keeps control.
_Avoid_: Thought, bark

**Cutscene**:
A scene that takes control from the player. It is still seen through Carlo's eyes.
_Avoid_: Film, cinematic

**Ride home**:
The cutscene of the bangka going back to the shore after at sea.
_Avoid_: Boat-home film, homecoming

**Loading screen**:
The dark screen with moving waves that covers the game while it gets the next part ready.
_Avoid_: Loader, splash, black screen

**Trigger**:
The moment in play that starts a scene, such as landing at the shore or catching a tuna.
_Avoid_: Cue, hook

**Line**:
One thing one character says in a scene.
_Avoid_: Dialogue, message

**Beat**:
One step of a scripted moment: a piece of a line shown after the one before it, or one step of the ending film.
_Avoid_: Using "beat" for Tasks, Artifacts, neighbours or tap marks

**Voice blip**:
The short made-up syllable a speaker makes while their line types out. One plays on every second letter. Each speaker's sound is set only by gender and age, so Carlo, Vincent and Maria sound different on Day 1 than later. Carlo has voice blips too.
_Avoid_: Voice (alone), voice acting, gibberish, bark, talk sound

**Tap mark**:
One timing point in the rhythm fishing challenge that the player must hit.
_Avoid_: Beat

## Ashore interactions

**Task**:
Something Carlo does in the house, such as eating with Mama or talking to Vincent. A required Task must be done before he can leave in the morning or go to bed. It can start a cutscene or a monologue.
_Avoid_: Spot, chore, hotspot, objective

**Artifact**:
An object placed in the world that shows something from the family's past. It never starts a cutscene and is never required. Some give Carlo one Monologue line when he looks at them; others are just there to be noticed.
_Avoid_: Prop, collectible, lore item

**Neighbour**:
A villager Carlo can talk to when ashore.
_Avoid_: NPC, villager, beat

**Bystander**:
A villager Carlo sees but can't talk to. Bystanders have no lines.
_Avoid_: Extra, background person, NPC

## The bangka

**Bangka**:
The family's outrigger fishing boat. Carlo stands on its deck whenever he is at sea.
_Avoid_: Boat (in story text), canoe, banca

**Engine**:
The bangka's small petrol engine, bolted inside the hull near the stern. It is off while fishing and runs only when the bangka travels; it idles when it runs slowly and shakes harder as it revs.
_Avoid_: Motor, outboard

**Drive line**:
The steel shaft that runs from the engine out through the stern to the propeller.
_Avoid_: Long-tail, prop shaft

**Crate**:
The fish crate on the bangka's deck where Carlo puts his catch.
_Avoid_: Box, cooler

## Disasters and the household

**The Director**:
The rule that paces disasters at sea. It reads how much trouble Carlo is in, sends disasters until that trouble reaches the Day's ceiling, holds that peak, then gives a quiet stretch before building again. Later Days and harder Endless runs have a higher ceiling, shorter quiet stretches and more disasters at once. It stays out of Day 1 and waits for the storm on Day 5.
_Avoid_: AI Director, spawner, event scheduler

**Family provision**:
The fish the family needs for the table that evening, in kilos. It is set at dawn from who is home and from yesterday: half of a shortfall carries over, half of a surplus eases it.
_Avoid_: Catch Goal, quota, fish target

**Bills**:
What the household pays from the wallet at the shore after the sale: fuel and ice every Day from Day 2, and the electric bill on Day 4. What the wallet cannot cover is owed the next Day.
_Avoid_: Costs, expenses, debt

**Keep / Sell**:
The choice on the Daily catch report: each fish is kept for the family provision or sold. On Day 3 the last tuna is always kept for Vincent.
_Avoid_: Reserve, surplus split

## Endless

**Best runs**:
The ten best Endless runs for each difficulty, kept in their own file apart from the Checkpoint. A run ranks by Days completed, then PHP earned before bills, then fish landed.
_Avoid_: Leaderboard, high scores

**Today's sea**:
An Endless choice where everyone gets the same sea for that date. Its runs rank on their own Best runs.
_Avoid_: Daily seed, daily challenge
