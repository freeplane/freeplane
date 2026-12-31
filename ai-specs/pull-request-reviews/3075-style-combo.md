# Preview styles in the style dropdown

**New functionality, Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local HEAD uses the tooltip renderer in the style box. The separate Styles tab already previews styles, so the remaining benefit is avoiding a panel switch. This comes from the earlier Styles work in the branch, not the template checkbox request.

![Style selector   /   same style name — illustration](images/3075-style-combo.svg)

**Proposal and assessment.** A useful convenience, not a reason to take the whole branch. The replacement renderer draws the style background and font inside a list row. It keeps the base font size, so this is a preview rather than exact node geometry. Contrast with the selected-row highlight needs checking.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. Painter tests check outlines, fills and font derivation. Check actual dropdown selection, high contrast and clipping with long style names.

[Local MUIFactory](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/MUIFactory.java) · PR: [StyleComboBoxRenderer](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StyleComboBoxRenderer.java) · [StyleLookPainterTest](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/stylespane/StyleLookPainterTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3034](https://github.com/freeplane/freeplane/issues/3034)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
