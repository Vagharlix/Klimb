# Repository scripts

Plain Node, no dependency. `node --test '.github/scripts/*.test.mjs'` proves that:

| Script | Tests |
|---|---|
| `issue-check.mjs` | An issue missing a part of the template is closed, except from the owner and collaborators; it reopens once completed, only if the bot had closed it; the template and the bot name the same parts. |
| `release-version.mjs` | A version is published once, when its notes exist; notes that don't match the app version fail; a suffix makes a pre-release. |
