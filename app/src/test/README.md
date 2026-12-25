# Tests

`./gradlew testDebugUnitTest` runs three suites. Everything runs on the computer; nothing needs a phone or an emulator.

| Suite | What it proves |
|---|---|
| `domain/` | The training rules, on the exercise library that ships with the app: length and order of the sessions, spacing of hard days, phases and deloads, loads worked out from the maxes, replacements for missing equipment, French grades and gym scales, weak points, timer intervals. |
| `data/` | What happens to the athlete's data: `BackupTest` for the files (Klimb's own, and every format Mango has written), `RepositoryTest` for a real SQLite database behind Room, `UpdateTest` for a database written by 1.0.0. |
| `e2e/` | The assembled app, from an empty install to the first session: seeding, navigation and screens together. |

`resources/mango-backup-v3.json` was written by Mango 1.2 itself, with made-up data. Don't edit it: it stands for the files people already have. `resources/klimb-1.0.0.sql` is, for the same reason, the content of a database written by Klimb 1.0.0.
