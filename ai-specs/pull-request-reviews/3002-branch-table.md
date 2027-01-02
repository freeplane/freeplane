# Display a branch as a TreeTable

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** For travel options, comparing cost and time across routes requires visually aligning separate branches or using another tool. HEAD has no corresponding table conversion. This is the core need in #2230 and is useful even without spreadsheet integration.

![Compare travel choices   /   keep rows hierarchical — illustration](images/3002-branch-table.svg)

**Proposal and assessment.** Explore the behavior, not the whole patch. Conversion creates a header subtree and aligns descendants as rows. Deleting the table removes the header and toggles the model. The final design uses [trees inside cells](3002-cell-trees.md), not just attributes as the PR body says. New `tree_table` and `tree_cell` XML elements need compatibility checks with older readers.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests distinguish rows, headers and nested tables. Check save, older-reader round trip, delete-table results and undo on a populated branch.

[Local VerticalNodeViewLayoutStrategy](../../freeplane/src/main/java/org/freeplane/view/swing/map/VerticalNodeViewLayoutStrategy.java) · PR: [TreeTableEditing](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/mindmapmode/TreeTableEditing.java) · [TreeTableNodesTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableNodesTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
