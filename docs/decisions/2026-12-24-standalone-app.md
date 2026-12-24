# Klimb is its own app, in its own repository

**Decision.** The climbing training that used to be a tab of Mango, the owner's meal planner, becomes a separate app with its own identifier, database, releases and repository. The code starts from Mango 1.2's.

**Why.** The two parts shared a profile and a database but hardly any behaviour: training used nothing from food, and food only read the training phase to set a protein target. Apart, each one is simpler to use and to publish, and Klimb needs neither the camera nor the internet.

**Moving the data.** Android keeps apps from reading each other's data, so the bridge is a file: Klimb restores a Mango backup and takes the profile and test results of the climbing part.

**Rejected**
- One repository building two apps: a shared README, a shared release page and a "latest release" that means two things.
- A shared library for the theme and small components: a few hundred lines that don't change together, for a build and a version to maintain.
- Reading Mango's data through a content provider: more code and a permission, for something done once.
