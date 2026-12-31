# Select nodes by style from its row menu

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The contributor wanted to act on all nodes using a style. HEAD already provides separate first-style and included-style commands. The distinction matters for nodes with multiple applicable styles. This comes from the earlier Styles work in the branch, not the template checkbox request.

![Node uses Review as an additional style — illustration](images/3075-style-selection.svg)

**Proposal and assessment.** Keep the local choices. The PR recursively compares the explicit logical style with the menu row’s style. This does not express every effective-style match. A single “all” label would hide an important difference.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. PR tests cover nested nodes and absent matches. Local StylesPanelSelectionTest distinguishes first versus any style. Verify a conditional style and a folded branch.

[Local StylesPanel](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanel.java) · PR: [StyleNodeCollector](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StyleNodeCollector.java) · [StyleNodeCollectorTest](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/stylespane/StyleNodeCollectorTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3034](https://github.com/freeplane/freeplane/issues/3034)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
