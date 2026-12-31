# Style table grid lines independently

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The issue arises in the proposed [TreeTable](3002-branch-table.md), not in current HEAD. In earlier revisions a borderless node could also hide a separator. Independent lines help readability but are secondary to data preservation.

![A borderless row style   /   table rendering — illustration](images/3002-table-grid.svg)

**Proposal and assessment.** The latest revision assigns the outer frame to TreeTable, row lines to TreeRow and column and header lines to TreeColumn. It suppresses competing fork underlines. The ownership split is coherent. It does not require the global [style migration](3002-style-migration.md).

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Grid and line tests cover style selection, width and dash patterns. Verify mixed-height headers, scaled painting and ordinary forks outside a table.

[Local ForkPainter](../../freeplane/src/main/java/org/freeplane/view/swing/map/ForkPainter.java) · PR: [TreeTableGridStyles](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/TreeTableGridStyles.java) · [TreeTableGridStylesTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableGridStylesTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
