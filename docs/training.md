# Training rules and their sources

How Klimb builds the program, and where each rule comes from. Most of them come from coaches' practice; controlled studies are few and named as such.

## Rules

| Area | Rule | Source |
|---|---|---|
| Phases (fixed mode) | 35 % Base · 35 % Max Strength · 20 % Power/Endurance · 10 % Taper, rounded by largest remainder, at least 1 week each | — |
| Evergreen mode | Endless 16-week cycle of four 4-week blocks | — |
| Deload | Every 4th week: −40 % sets, intensity held at week-3 level | Pritchard 2015; Magnusson 2010 |
| Taper | −50 % volume, intensity maintained | Bosquet 2007 meta-analysis |
| Climbing week | You choose 2 to 5 climbing sessions a week. Max-effort days (limit bouldering, board, campus) are never on back-to-back days and at most twice a week; each hard day is followed by a lighter session of another type; one full rest day. The other days get antagonists & core, active recovery or flexibility sessions of up to an hour | Hörst / Hanes 2025 (limit bouldering); Bechtel, Climb Strong (hard then moderate, two rest days); Lattice data on 2,250 climbers (3-4 days, one aim per session) |
| Climbing session | 1 h 30 – 2 h 30, built from blocks: warm-up, technique, main set, strength, cool-down | TrainingBeta (1-2.5 h sessions) |
| Warm-up | General (5-15 min, warm and starting to sweat) → shoulders → 8-minute hangboard ladder → easy problems whose grades add up to your max → slab & footwork → 3 quick problems and 2 steady ones adding up to your max. Moderate sessions use a 4-minute ladder | Bechtel, *Effective Warm-Ups* (Climb Strong); Hörst podcast #67; warm-up study PMC11877290 (2025) |
| Order | Hangboard (3-4 max hangs) → limit or board bouldering → weighted pulls; nothing pumpy before power work | Lattice Training / BMC |
| Limit bouldering | 3 problems 1-2 grades above your max, sections of 3-5 moves, 4 attempts each, 3 min between attempts and 5 min between problems | Hanes / Hörst 2025; Lattice / BMC |
| Board | 4 short problems near your max, 4 attempts, 3 min / 5 min rests, full warm-up off the board first | Power Company Climbing; MoonBoard guides |
| Volume and endurance | Brick rounds (6-8 medium boulders + short strength set, ×3); 4×4 on problems 2-4 grades below max with 4 min rest; ARC 2 × 20 min at pump 3-4/10; routes: pyramid to onsight level, intervals, mileage | Bechtel (bricks); Hörst (4×4, ARC); Petzl / Charlotte Durif (pyramid) |
| Technique | One weak point is the focus of every 20-min technique block until the next check-in (about ten sessions); the others rotate through 10-min warm-up drills, one per week. Klimb asks for your weak points again every 4-12 weeks | Bechtel, *Boulder / Strength / Skill Sessions*; Gripped footwork drills |
| Recovery days | Easy cardio, 10 min of low-intensity hangs (effort 3/10), mobility | Movement Gyms; Gilmore et al. 2024 (observational) |
| Cool-down | 5 min very easy climbing, then 30 s static stretches | 99Boulders; Petzl (practice-based, no trials) |
| Grades | French scales: Font for boulders, French for routes. Boulder offsets from the sources are in V grades, converted both ways | — |
| Gym scale | Optional: the gym's own boulder levels (colours…), easiest first, each with the Font grade it starts at. Your max and flash are levels; "my max is red" counts as the middle of red. Offsets below the max become the levels they fall in; limit problems are the next one or two levels above your max. The board keeps its own Font grades, routes keep the French scale | — |
| Max tests | End of every deload week: day 5 tuck front lever hold, max pull-ups, dips and overhead press rep-max (1RM estimated with Epley), max push-ups; day 7 5 s max hang and weighted pull-up 1RM. Week 1 calibrates anything never tested. Results set loads (% 1RM), reps (% of max reps) and holds (% of max hold) from the next day | Lattice Training; Epley (1985); LeSuer et al. (1997) J Strength Cond Res 11:211 |
| Loads | added kg = %1RM × (bodyweight + 1RM added) − bodyweight, rounded to 0.5 kg; negative means pulley assistance | Lattice / Hörst |

## The week

| Day | 2 sessions | 3 sessions | 4 sessions | 5 sessions |
|---|---|---|---|---|
| 1 | Climbing (hard) | Climbing (hard) | Climbing (hard) | Climbing (hard) |
| 2 | Antagonists & core | Antagonists & core | Antagonists & core | Climbing |
| 3 | Flexibility | Climbing | Climbing | Antagonists & core |
| 4 | Climbing | Active recovery | Active recovery | Climbing (hard) |
| 5 | Active recovery | Climbing (hard) | Climbing (hard) | Climbing |
| 6 | Antagonists & core | Flexibility | Climbing | Climbing |
| 7 | Rest | Rest | Rest | Rest |

Day 1 is the weekday your program started. Which climbing session goes where depends on the block, most important first:

| Block | Climbing sessions |
|---|---|
| Base | Max strength (repeaters + limit bouldering), technique & volume, endurance (flash volume + ARC) |
| Max Strength | Max strength (max hangs + limit bouldering), technique & volume, power (board), projects & 4×4 |
| Power / Endurance | Max strength, projects & 4×4, power (board + campus), technique & volume |
| Taper | Max strength, power, technique & volume at half volume |
| Deload week | Easy climbing (technique and easy volume, 1 h 30); upper-body tests on day 5, fingers and pull-up tests on day 7 after a full warm-up |

If you tick both bouldering and routes, strength and power are trained on boulders and technique and endurance on routes. Routes only: strength days stay on boulders (limit bouldering helps route climbers too), the rest is on routes.

## Antagonists

Every week has push work (overhead press, dips, deficit or pike push-ups depending on the phase), reverse wrist curls, finger extensions with a rubber band and band external rotations, on the antagonists & core days and, for part of it, at the end of power sessions. No controlled trial on injury prevention in climbers was found: this is coaches' advice, cheap in fatigue.

## Equipment

The athlete ticks what the gym has. Every exercise in `exercises.json` lists what it `requires`, as groups of alternatives: pull-ups need a pull-up bar *or* rings, weighted pull-ups also need weights. When something is missing, `Prescriber.SUBSTITUTES` gives the closest exercise that trains the same quality:

- max hangs → no-hang edge lifts → limit bouldering
- board session → limit bouldering on the steepest wall
- hangboard warm-up → finger warm-up on the wall's holds
- boulder blocks ↔ route blocks when only one kind of wall is ticked
- weighted pull-ups → tempo pull-ups → band rows → inverted rows
- overhead press → pike push-ups

The app names the exercise each substitute replaces, and test days only hold the tests that can be done. With no wall at all, climbing days become fingers, pulling and core sessions.
