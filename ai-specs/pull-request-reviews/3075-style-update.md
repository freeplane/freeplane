# Update a map style or its template from the row menu

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** A style update can affect one document or future documents. Local HEAD already exposes distinct menu actions and confirmation text for these scopes. The outstanding template-tracking request is [template tracking](3075-follow-template.md). This comes from the earlier Styles work in the branch, not the template checkbox request.

![Styles row   /   choose what to update — illustration](images/3075-style-update.svg)

**Proposal and assessment.** Preserve the local actions. The PR routes an update from the selected node through `redefineStyle` and the template-only copy through `copyStyleToAssociatedTemplate`. The latter copies a map style, not the node’s local overrides. The distinction matters more than reorganizing the menu.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. No PR test establishes the write scope. Local StylesPanelStyleUpdateTest checks wording. Verify cancellation of the template chooser and which file actually changes.

[Local StylesPanel](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanel.java) · PR: [StylesPanel](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanel.java) · [Local style update tests](../../freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanelStyleUpdateTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3034](https://github.com/freeplane/freeplane/issues/3034)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
