# Android's own backup stays on

**Decision.** `allowBackup` stays `true`: Android may copy Klimb's data to the user's Google account and bring it back on a new phone.

**Why.** Changing phones is when training data gets lost, and few people think of saving a file first. The data (weight, grades, test results) is not very sensitive, and the copy is made by Android, under the user's own account and settings. Klimb itself still never connects.

**Consequence.** SonarQube Cloud reports `xml:S6358` on the manifest. The point is accepted there, not worked around in the code.

**Rejected**
- Turning it off: only the backup file would be left, for people who thought of making one.
