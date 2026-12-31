# Browse styles as node previews

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T17:35:22+01:00` · Local HEAD: `1029b46f6b8c3c3804e10336fa62f4e9b5058aae` · Target: `1.13.x`

**Problem and impact.** The original request in #3034 concerned choosing a style without applying it first. HEAD already renders grouped previews with a current-style marker, incoming edge and row actions. No need to introduce a second panel.

![Choose a style   /   before applying it — illustration](images/3075-style-panel.svg)

**Proposal and assessment.** Retain the local panel. The PR contains earlier Styles work, not just the checkbox in [template tracking](3075-follow-template.md). The current target already [reuses one row component](https://github.com/freeplane/freeplane/commit/88877028e33cc11741549c27975918e4418abe5c) and [defers hidden previews](https://github.com/freeplane/freeplane/commit/97829b1ff737846746f502876f156537c40d0f7f). Replacing the panel with this earlier version would miss those lifecycle changes.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. PR tests cover row layout and painting. HEAD also tests [clearing closed-map rows](../../freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanelVisibilityTest.java), previews and scaling.

[Local StylesPanel](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanel.java) · PR: [StylesPanel](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanel.java) · [StyleRowLayoutTest](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/stylespane/StyleRowLayoutTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3034](https://github.com/freeplane/freeplane/issues/3034)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
