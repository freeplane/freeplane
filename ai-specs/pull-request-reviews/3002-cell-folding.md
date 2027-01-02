# Keep cell values visible when folding rows

**Behavior change · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Ordinary folding treats children as descendants. With [trees inside cells](3002-cell-trees.md), both sub-rows and cell containers are children, so normal folding alone would hide the row’s own data. This matters whenever the table is collapsed.

![Collapse the “Travel” row   /   Budget = 120 — illustration](images/3002-cell-folding.svg)

**Proposal and assessment.** The patch excludes marked containers from folding in the controller and NodeModel. This fits the visible row contract. The model tests the marker itself, whereas cell detection also checks ancestry. A marked node moved outside a table may therefore have different folding rules from its peers.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests cover stored folded cells and forced unfolding. Verify level folding, filtering and moving a marked container outside the table.

[Local FoldingController](../../freeplane/src/main/java/org/freeplane/features/map/FoldingController.java) · PR: [FoldingController](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/map/FoldingController.java) · [TreeTableCellMigrationTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableCellMigrationTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
