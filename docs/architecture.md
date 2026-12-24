# Architecture

## Code map

```
app/src/main/
├── assets/exercises.json   The exercise library: 74 protocols, tests and drills, each with its source
└── java/com/klimb/
    ├── KlimbApp.kt         Creates the database, the repository and the backups; loads the exercise library
    ├── MainActivity.kt     One activity; opens the timer when started from its notification
    ├── data/               What is stored
    │   ├── Entities.kt         Profile, exercise, test results, and their enums
    │   ├── KlimbDatabase.kt    Room database, DAOs, converters
    │   ├── Repository.kt       Single source of truth; cleans a profile when it is saved
    │   ├── Backup.kt           Backup format, and the readers for Mango's files
    │   └── Backups.kt          Files picked by the user, auto-save, undo of a restore
    ├── domain/             How a plan is worked out: pure Kotlin, no Android
    │   ├── Periodization.kt    Phases, weeks, deloads
    │   ├── Sessions.kt         The kind of session of each day, and the blocks of each session
    │   ├── SessionSteps.kt     The steps of a block, written with the athlete's grades and weak points
    │   ├── Prescriber.kt       Replacements for missing equipment, sets, reps, holds
    │   ├── Loads.kt            From a share of a max to kilos
    │   ├── Timers.kt           Work and rest intervals, session length
    │   ├── MaxTests.kt         The tests, estimated 1RM, latest maxes
    │   ├── Grades.kt           Font, V and French scales, warm-up ladder
    │   ├── GymScale.kt         A gym's own levels, and the grades as the athlete reads them
    │   ├── Skills.kt           Drills for each weak point, check-ins
    │   └── Plan.kt             The models the others exchange
    ├── timer/              WorkoutTimerService: foreground service, beeps, vibrations
    └── ui/                 Compose screens, with their ViewModel
```

The arrows go one way: `ui` → `data` and `domain` → the entities of `data`. `domain` never calls the repository.

## From a profile to a session

1. `Periodization.build` cuts the program into weeks and gives each one a phase.
2. `Sessions.days` picks the kind of session of each day, then its list of blocks.
3. `Prescriber` replaces what the gym doesn't have, then sets the volume of the week and the loads of the athlete.
4. `SessionSteps` writes the steps.

Nothing of this is stored: only the profile and the test results are. Changing a setting or entering a result rebuilds the whole plan. The rules and their sources are in [training.md](training.md).

## Pipeline

- **CI** (`ci.yml`) runs on every PR to `dev` and on `dev`: format and lint, tests, debug APK, repository scripts.
- **Release** (`release.yml`) starts when notes in `docs/releases/` reach `dev`. It checks the version, builds the APK signed with the key kept in the secrets `KLIMB_KEYSTORE_BASE64` and `KLIMB_KEYSTORE_PASSWORD`, publishes the GitHub release, then moves `main` to the released commit. A failure stops there: nothing half-published, and `main` stays put.
- **Issue check** (`issue-check.yml`) closes incomplete issues.
- **Dependabot** opens one PR per ecosystem and per month, to `dev`.

GitHub reads the README, the issue template, the issue bot and the Dependabot settings from `main`: a change to them only takes effect with the next release.

## Known pitfalls

- **Signing key.** Android only updates an app signed with the same key. Losing it means every user must save a backup, uninstall and reinstall.
- **Schema changes.** The database has no destructive fallback: a missing migration crashes at launch rather than erasing data. Added columns need a `DEFAULT` in the `ALTER TABLE`.
- **Enum names are stored.** The names of `WeakPoint`, `Equipment`, `Discipline`, `MaxTest`… are in databases and backup files. Renaming or removing one breaks them; change the `label` instead.
- **Exercise ids are references.** Sessions, replacements and timers point at the ids of `exercises.json`; `PeriodizationTest` catches a broken replacement.
- **Robolectric and text fields.** A dialog holding a focused text field never becomes idle (the cursor blinks), so a UI test that opens one times out.
- **Robolectric's first run** downloads an Android image of about 200 MB from Maven Central, which sometimes answers 429 when it is asked too much. Run again later.
- **Board grades.** Training boards have their own Font grades, harder than the gym's. They never go through the gym scale.
