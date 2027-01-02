# Choose where edges meet a node

**New functionality, New option · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Shape normally determines attachment. A rounded rectangle (formerly Bubble) cannot reproduce the bottom attachment of a fork just by keeping its shape. This is the unresolved part of issue #3035. It is an aesthetic choice, not a confirmed rendering defect.

![Rounded rectangle   /   incoming edge from the left — illustration](images/3073-edge-position.svg)

**Proposal and assessment.** Both PRs persist `ATTACHMENT`, allow style and parent inheritance, and leave the old fallback when unset. Entry and exit helpers return the original point for horizontal layouts and non-side connectors. The manual choice is therefore not uniform. Do not treat it as ready across layouts.

**Merge · [PR #3073](https://github.com/freeplane/freeplane/pull/3073) 👎** — The panel changes largely exist locally. The remaining edge position choice does not work uniformly across layouts.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes edge position, and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. Tests check ellipse, corner and border geometry, not matched source and target painting. Check a rounded rectangle and a fork in both layout orientations and after reopening.

[Local EdgeView](../../freeplane/src/main/java/org/freeplane/view/swing/map/edge/EdgeView.java) · PR: [EdgeView](https://github.com/freeplane/freeplane/blob/59cb4ae5e21e2942f67fadefbb47eafe54c0529e/freeplane/src/main/java/org/freeplane/view/swing/map/edge/EdgeView.java) · [EdgeEntryGeometryTest](https://github.com/freeplane/freeplane/blob/59cb4ae5e21e2942f67fadefbb47eafe54c0529e/freeplane/src/test/java/org/freeplane/view/swing/map/EdgeEntryGeometryTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3035](https://github.com/freeplane/freeplane/issues/3035)

[Diff #3073](https://github.com/freeplane/freeplane/pull/3073/files) · Reviewed PR head: `59cb4ae5e21e2942f67fadefbb47eafe54c0529e`

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
