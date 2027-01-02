# Apply a style and clear local formatting

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Simply changing a style can leave local values in place. HEAD already offers a combined command alongside ordinary application. This removes the outstanding need for a new entry. This comes from the earlier Styles work in the branch, not the template checkbox request.

![Select A and B   /   each has a different override — illustration](images/3075-apply-reset.svg)

**Proposal and assessment.** Prefer the existing implementation. The PR applies the style and asks the tracker to revert the selected primary node. HEAD explicitly visits each selected node. The same command label therefore does not imply equivalent behavior for multi-selection.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. Tracker tests address the published node. Local StylesPanelLocalModificationTest checks each node’s own values. Check undo and two nodes with different overrides.

[Local StylesPanel](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanel.java) · PR: [StylesPanel](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanel.java) · [LocalModificationTrackerTest](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/LocalModificationTrackerTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3034](https://github.com/freeplane/freeplane/issues/3034)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
