# Working rules

Klimb is an offline Android app (Kotlin, Compose, Room) that plans climbing training. Read `docs/architecture.md` before
touching an area you don't know, and `docs/decisions/` before proposing to change how something works: a decision is only
reopened with new evidence.

## Always

- No personal data anywhere: files, comments, test data, commits, issues, PRs, release notes. Say "the owner"; use neutral values in tests (`Zoé`, `player@example.com`). Check the diff and the PR text before every push, without typing anyone's name in a command.
- Never name a third-party project as inspiration: describe a rule by what it brings. Research behind the training rules is cited, in `docs/training.md` and in the app.
- No model identifier in commits, PRs, code or docs.
- Never edit the root `README.md` unless the owner asks for it.
- Never commit a secret. Signing keys live in the GitHub secrets.
- Code comments in French; interface, docs, templates and release notes in English.

## Branches

- `dev` receives every PR. `main`, the default branch, always holds the code of the last published version. Only the release workflow moves it.
- Start from an up-to-date `origin/dev`, never from `main`; never target `main` with a PR.
- Never push to `dev` or `main` directly, never force-push them, never rewrite their history.

## Working agreement

- Every change goes through a draft PR from a `claude/*` branch to `dev`; don't stop at a local commit.
- One PR = one coherent result that can be reviewed alone. Small, frequent commits with conventional messages (`feat`, `fix`, `chore`, `docs`, `ci`, `style`, `refactor`, `test`, `perf`). Write the failing test first when practical.
- Make the smallest change that answers the request and fits the architecture. Prefer a maintained library to custom code. No refactor, rename, reformat or dependency bump slipped into another change.
- Share code when two places really need the same behaviour; no framework for a single case.
- Propose an important architecture or behaviour change and wait for approval, then record it in `docs/decisions/`.
- Update the docs a change touches in the same PR, and `docs/releases/unreleased.md` when users can see it.

## Scope and tests

- Do what is asked, not the hypothetical needs next to it. Before adding a feature, check whether an existing one already answers; if so, explain how to use it.
- No speculative abstraction, fallback, validation, limit or guard: a guard answers a requirement, a reproducible bug or a documented invariant.
- When behaviour changes, add one targeted regression test that no existing suite already covers. End-to-end tests keep only what unit tests can't see.
- End-to-end tests find elements by `testTag` and semantics role, never by interface text. Write a new scenario before its implementation.
- Never skip, disable or quarantine a test to get green; lengthen a timeout that is too short.

## Specific to Klimb

- `domain/` is pure Kotlin: no Android import. The plan is derived from the profile and the test results, never stored.
- A change of the database schema comes with a Room migration, tested on a real SQLite database. An athlete's data is never erased by an update.
- A training rule (volume, rest, order, spacing) cites its source in `docs/training.md`, and the tests in `SessionsTest` keep its limits.
- Every exercise id used in the code exists in `exercises.json`, and every exercise in the file is used.
- The app never asks for the `INTERNET` permission.

## Accessibility

Any change of colour, contrast, focus, semantics, animation or text size gets the `accessibility` label and phone screenshots. The app has a single, dark theme.

## Validation

- Run the most targeted checks that cover the change; the commands are in `CONTRIBUTING.md`.
- Never report a check that wasn't run. Give each command and its exact result in the PR.

## Diagnostics and performance

- Keep what helps diagnose a feature up to date. Never put a token, secret, e-mail or user data in a log or an error message.
- Measure performance before and after, on representative data and a release build, several samples on the same device. Fix a measured regression before merging; don't claim a gain on one measure.

## Before opening a PR

- Simplification pass on the whole diff (`/simplify`), `git diff --check`, full read of the diff, `/code-review`.
- Remove generated leftovers, debug logs and unrelated changes.
- Conventional title, body following the template, screenshots for a visible change, generated files that changed are named.

## Merge gate

Merge only when the owner says "fusionne", and only when all of this holds on the exact head commit:

- CI fully green and a clean merge state.
- Every review comment fixed and every thread resolved.
- SonarQube Cloud, queried directly for the PR: 0 issue, 0 security hotspot, 0 % duplication on new code. A green quality gate isn't enough.

Run the gate again after every commit, docs included. Squash with a neutral title and message, then start again from an up-to-date `dev`. Afterwards nothing stays open: the branch is deleted, and a PR whose content arrived through another one is closed with a comment naming it.

## Dependencies

A Dependabot PR that starts from an old base or rewrites unrelated versions is redone on a fresh branch with the smallest version diff, then the original is closed with a link to it.

## Releases

Use the `release` skill. Merging the PR that adds `docs/releases/X.Y.Z.md` publishes the version and moves `main` to it. Never open a PR from `dev` to `main`: its merge commit, absent from `dev`, would block the next moves.
