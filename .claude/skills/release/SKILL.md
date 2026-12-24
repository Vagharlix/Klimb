---
name: release
description: Prepare and publish a version of Klimb. Use when the owner asks for a release or a new version.
---

# Release a version

Merging the notes publishes, so the PR is the release. Never create a tag or a GitHub release by hand.

1. `git fetch origin`, then branch `claude/release-X.Y.Z` from `origin/dev`. Check that CI is green on that commit.
2. Choose the number: a new feature raises the minor, fixes alone raise the patch, a change that breaks people's data or habits raises the major. A suffix (`1.2.0-rc.1`) makes a pre-release, which leaves `main` where it is.
3. Set `appVersion` in `app/build.gradle.kts`.
4. Move the lines of `docs/releases/unreleased.md` to `docs/releases/X.Y.Z.md` and leave the empty headings behind. Keep only the headings used among `### Added`, `### Changed`, `### Fixed`; one line per change, from the user's point of view, no technical detail.
5. Compare with `git log vPREVIOUS..origin/dev` so nothing users can see is missing.
6. Run `git tag --list | node .github/scripts/release-version.mjs`: it must print `publish=true` and the right version.
7. Open the draft PR to `dev`, titled `chore: release X.Y.Z`.
8. Tell the owner, in French, what changes, what was checked and what wasn't, then ask. Merge only on "fusionne" and once the merge gate of `AGENTS.md` is passed.
9. After the merge, follow the Release workflow to its end, then check that:
   - the release has `Klimb-vX.Y.Z.apk` and the notes, and is the latest one;
   - `git rev-parse origin/main` equals `git rev-parse vX.Y.Z^{commit}`, unless it is a pre-release.

If the build fails, nothing is published and `main` hasn't moved: fix it with a PR to `dev`, then re-run the workflow or merge the fix with the notes.
