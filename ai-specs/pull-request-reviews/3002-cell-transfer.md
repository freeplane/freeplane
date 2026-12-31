# Paste or drop branches into table cells

**Behavior change · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** In a [TreeTable](3002-branch-table.md), ordinary paste can leave an empty placeholder or expose column names as content. The new rules affect both copy and move. Moving matters most because it changes the source.

![Move row “Train” into a blank cell   /   Train has Cost 80 — illustration](images/3002-cell-transfer.svg)

**Proposal and assessment.** Do not adopt the removal policy without an explicit decision. Paste prunes nested table cells from a copy. A move into a cell deletes nested cell nodes from the moved branch, while a directly moved cell is unmarked. Keeping row labels is not the same as preserving their values.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and moving rows into cells can discard values on a move.

**Verification.** Source review only; no local run. Tests check blank targets, pruning and identifying nested cells. Verify move versus copy, cancel and undo with valuable nested values and multiple selected rows.

[Local MMapController](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/MMapController.java) · PR: [MMapController](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/map/mindmapmode/MMapController.java) · [TreeTableCellsTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableCellsTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
