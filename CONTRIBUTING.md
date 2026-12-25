# Contributing

Klimb needs JDK 17 or newer (`.java-version`), the Android SDK (platform 37.1) and, for the repository scripts, Node (`.node-version`). Gradle comes with the wrapper.

## Checks

These are the exact commands CI runs.

| Command | What it proves |
|---|---|
| `./gradlew ktlintCheck lintDebug` | Formatting, Android Lint; warnings are errors |
| `./gradlew testDebugUnitTest` | Unit and end-to-end tests, see [app/src/test/README.md](app/src/test/README.md) |
| `./gradlew assembleDebug` | The app builds; Kotlin warnings are errors |
| `node --test '.github/scripts/*.test.mjs'` | The issue bot and the release version check, see [.github/scripts/README.md](.github/scripts/README.md) |

`./gradlew ktlintFormat` fixes most formatting errors. To run one test class: `./gradlew testDebugUnitTest --tests com.klimb.domain.SessionsTest`.

## Pull requests

Start from an up-to-date `dev` and target `dev`: GitHub offers `main` by default, which only holds the last published version. One PR brings one coherent result; fill in the template with the commands you ran and their results. Add a line to [docs/releases/unreleased.md](docs/releases/unreleased.md) when users can see the change.

Klimb is under the [MIT licence](LICENSE), and so is what you contribute.

## Issues

An issue that leaves out a part of the template is closed by a bot. Edit it to complete it and it reopens.
