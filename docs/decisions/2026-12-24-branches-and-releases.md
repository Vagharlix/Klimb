# `dev` integrates, `main` shows what is published

**Decision.** PRs go to `dev`. Merging the notes of a version publishes it, then the release workflow fast-forwards `main` to that commit. The version is written once, in `app/build.gradle.kts`; Android's version code and the tag come from it.

**Why.** Visitors land on `main` and find the code and the README of the app they can download. Publishing is a reviewed merge, not a command to remember, and one number can't disagree with itself.

**Rejected**
- PRs from `dev` to `main`: the merge commit would exist only on `main` and block the next fast-forward.
- Publishing from a pushed tag: the notes and the version would not be reviewed together.
- A third-party release action: the GitHub CLI already on the runners does the same.
