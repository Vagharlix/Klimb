# Android's own backup holds the database only

Replaces the consequence of [Android's own backup stays on](2026-12-24-android-backup.md): the backup is still on, but its content is now declared.

**Decision.** `data_extraction_rules.xml` (Android 12 and newer) and `backup_rules.xml` (older versions) include the database and nothing else.

**Why.** The owner wants no open point in SonarQube Cloud, and `xml:S6358` asks for a backup that is off or restricted. Restricting it also fixes a flaw: the auto-save setting used to follow the user to a new phone, where its file can't be reached. So did the copy that undoes a restore, which makes no sense there.

**Consequence.** A new file or preference isn't backed up unless both rule files name it.

**Rejected**
- Accepting the point in SonarQube Cloud: the flaw would stay.
- Turning the backup off: see the first decision.
