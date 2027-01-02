# Wrap text within a TreeTable

**New functionality, New option · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Long cells can make a [TreeTable](3002-branch-table.md) extend beyond the viewport. This option is useful for text-heavy tables, but not a prerequisite for short comparisons.

![Same long value   /   one table — illustration](images/3002-table-wrap.svg)

**Proposal and assessment.** A per-table toggle stores `WRAP_TEXT`. Without it, content can enlarge the column. With it, width is constrained by the column minus padding. The setting is undoable, but interaction with [column sizing](3002-column-width.md) and deeply nested content needs visual checks.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Column tests exercise fitting, not wrapped row layout. Check mixed fonts, a multi-level cell, toggling twice and reopening the saved map.

[Local NodeViewLayout](../../freeplane/src/main/java/org/freeplane/view/swing/map/NodeViewLayout.java) · PR: [TreeTableColumnSize](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/view/swing/map/TreeTableColumnSize.java) · [TreeTableColumnTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableColumnTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
