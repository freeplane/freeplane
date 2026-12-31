# Group entering-edge controls in Format

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The PR base used less specific edge labels and separated layout controls differently. Local HEAD already has the Entering Edge section and labels such as “Same color as entering edge”. No remaining terminology problem was identified.

![Format panel   /   border color source — illustration](images/3073-format-layout.svg)

**Proposal and assessment.** Retain the local arrangement. Both diffs move edge controls before child layout and include the separate [edge position](3073-edge-position.md) control. The layout and label improvements do not require that attribute. The closure discussion on #3035 agrees with that distinction.

**Merge · [PR #3073](https://github.com/freeplane/freeplane/pull/3073) 👎** — The panel changes largely exist locally. The remaining [edge position](3073-edge-position.md) choice does not work uniformly across layouts.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. Compared the panel and English resources. No focused test for control order or translated label fit in these diffs. Check narrow panels and localized text.

[Local StyleEditorPanel](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/StyleEditorPanel.java) · PR: [StyleEditorPanel](https://github.com/freeplane/freeplane/blob/59cb4ae5e21e2942f67fadefbb47eafe54c0529e/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/StyleEditorPanel.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3035](https://github.com/freeplane/freeplane/issues/3035)

[Diff #3073](https://github.com/freeplane/freeplane/pull/3073/files) · Reviewed PR head: `59cb4ae5e21e2942f67fadefbb47eafe54c0529e`

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
