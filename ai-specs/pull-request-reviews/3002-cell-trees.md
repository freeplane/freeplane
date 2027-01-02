# Use node trees as table cells

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** A normal child in HEAD is a branch, not content assigned to a column. This is the major extension beyond a simple [TreeTable](3002-branch-table.md). It matters where individual cells need structured content rather than a single value.

![Rail   /   two reasons in the Pros column — illustration](images/3002-cell-trees.svg)

**Proposal and assessment.** The final diff marks container nodes, places ordinary descendants inside them and completes blank intersections with empty content. This preserves a tree per cell but also creates nodes for empty positions. A large sparse table can therefore grow with rows multiplied by columns. Compatibility and cost remain open.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests distinguish content from rows and complete missing cells. Check map size, search results and script-visible descendants after creating a sparse table.

[Local NodeModel](../../freeplane/src/main/java/org/freeplane/features/map/NodeModel.java) · PR: [TreeTableCells](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/TreeTableCells.java) · [TreeTableCellsTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableCellsTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
