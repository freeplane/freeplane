# Resize and fit TreeTable columns

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The new [TreeTable](3002-branch-table.md) may contain very short and very long headings. Manual control helps dense comparisons. Ordinary maps have no shared column separator, so this is not a standalone layout defect.

![Column separator   /   fit to contents — illustration](images/3002-column-width.svg)

**Proposal and assessment.** The resizer converts zoomed pixels to points and sets both width limits on the column node. A double-click measures header and visible content. A hidden wider value may not fit when revealed. This is useful polish after basic table behavior is settled.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests cover zoom conversion, minimum width and padding, not the hit region. Check a drag at non-default scale, undo and fitting with a folded row.

[Local MapView](../../freeplane/src/main/java/org/freeplane/view/swing/map/MapView.java) · PR: [TreeTableColumnResizer](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/view/swing/map/TreeTableColumnResizer.java) · [TreeTableColumnTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableColumnTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
