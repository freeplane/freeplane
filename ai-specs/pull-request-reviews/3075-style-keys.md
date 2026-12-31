# Preview assigned styles on function keys

**New functionality, Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The current function-key buttons do not ask the assigned action for a node-style preview. This mainly helps users who assign multiple styles to keys. The [Styles tab](3075-style-panel.md) already offers visual selection. This comes from the earlier Styles work in the branch, not the template checkbox request.

![Function-key toolbar   /   F4 applies “Review” — illustration](images/3075-style-keys.svg)

**Proposal and assessment.** Consider separately from the [style dropdown](3075-style-combo.md). AssignStyleAction supplies a look from the current map and the bar paints it on participating buttons. It suppresses the normal filled background for these actions. Check state feedback and repeated lookups during painting.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. Shared painter tests are not button interaction tests. Verify disabled and pressed states, reassigning a key and switching maps with different definitions.

[Local FButtonBar](../../freeplane/src/main/java/org/freeplane/core/ui/components/FButtonBar.java) · PR: [AssignStyleAction](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/AssignStyleAction.java) · [StyleLookPainterTest](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/stylespane/StyleLookPainterTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3034](https://github.com/freeplane/freeplane/issues/3034)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
