# One tool per kind of check

**Decision.** ktlint formats, Android Lint and the Kotlin compiler look for mistakes with warnings as errors, SonarQube Cloud covers duplication, unused code and security.

**Why.** Each finds something the others don't, and all of them can block a merge.

**Consequence.** A few ktlint layout rules are off (`.editorconfig`): they spread data tables and short Compose calls over many lines.

**Rejected**
- A second Kotlin analyser: its rules overlap the compiler, Android Lint and SonarQube, with one more configuration to keep.
- Emulator tests in CI: slow and unstable, for what the end-to-end suite already shows on the computer.
