# Navigate a TreeTable with arrow keys

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Ordinary map navigation follows relationships rather than a visual grid. Crossing a wide [TreeTable](3002-branch-table.md) by mouse for each comparison is slow. Keyboard access is a substantive benefit for repeated editing.

![Selection starts at Rail / Cost — illustration](images/3002-table-navigation.svg)

**Proposal and assessment.** The table-specific lookup consults shown nodes and column keys before falling back to ordinary navigation. It distinguishes movement inside a cell from crossing its boundary. Promising, but the boundary between leaving a cell and descending into it needs interaction testing.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests cover grouped headers, hidden rows, empty cells and entering a tree from below. Check focus during editing, selection extension and return from a folded branch.

[Local MapView](../../freeplane/src/main/java/org/freeplane/view/swing/map/MapView.java) · PR: [TreeTableNavigation](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/TreeTableNavigation.java) · [TreeTableNavigationTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableNavigationTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
