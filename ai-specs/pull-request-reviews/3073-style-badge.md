# Count local style modifications

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** On the older base a customized node and one relying on its style were hard to distinguish. HEAD already shows a marker at the style selector and on the Styles tab. There is little remaining work for this idea.

![Two overrides   /   color and width — illustration](images/3073-style-badge.svg)

**Proposal and assessment.** Keep the local behavior. #3073 counts visible revert controls and places a badge above Format. #3075 tracks logical state through collapsed sections and uses a marker on the selector. A count for the primary node is not a count of all selected nodes.

**Merge · [PR #3073](https://github.com/freeplane/freeplane/pull/3073) 👎** — The panel changes largely exist locally. The remaining [edge position](3073-edge-position.md) choice does not work uniformly across layouts.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. The two test sets differ on hidden controls. Local counter and marker tests cover the newer presentation. Check switching the primary selection while a section is closed.

[Local StyleBoxModificationLayer](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/StyleBoxModificationLayer.java) · PR: [LocalModificationCounter](https://github.com/freeplane/freeplane/blob/59cb4ae5e21e2942f67fadefbb47eafe54c0529e/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/LocalModificationCounter.java) · [LocalModificationCounterTest](https://github.com/freeplane/freeplane/blob/59cb4ae5e21e2942f67fadefbb47eafe54c0529e/freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/LocalModificationCounterTest.java) · [#3075 counter](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/LocalModificationCounter.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3035](https://github.com/freeplane/freeplane/issues/3035)

[Diff #3073](https://github.com/freeplane/freeplane/pull/3073/files) · Reviewed PR head: `59cb4ae5e21e2942f67fadefbb47eafe54c0529e`

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
