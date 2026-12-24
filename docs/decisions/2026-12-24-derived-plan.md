# The plan is worked out, never stored

**Decision.** Only the profile and the test results are saved. The whole program is rebuilt from them each time.

**Why.** Every setting (sessions a week, equipment, grades, weak points) and every test result must change the coming sessions at once, and past weeks must keep showing the loads of their time. A pure function of the data gives both, and is tested without a phone.

**Consequence.** Changing a rule also changes how past weeks are displayed. That is acceptable while sessions aren't logged; a training log would have to store what was actually done.

**Rejected**
- Saving the generated sessions: each setting would need its own update of what is already saved.
