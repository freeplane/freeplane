# Copy a TreeTable to a spreadsheet

**New functionality, Behavior change · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Current node copying provides Freeplane and text representations but not an aligned spreadsheet projection of a [TreeTable](3002-branch-table.md). This matters to people reporting or comparing results outside Freeplane.

![Copy one table root   /   two destinations — illustration](images/3002-sheet-export.svg)

**Proposal and assessment.** Worth assessing independently of [spreadsheet import](3002-sheet-import.md). Copying one table root retains the native format and changes the spreadsheet formats. The exporter traverses model children rather than just displayed rows. Folded or filtered content may therefore leave the map even when not visible.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests check grouped spans, hierarchy, formatting and same-named leaves. Check a filtered table in a real spreadsheet and plain-text destination before relying on visible-only copying.

[Local MapClipboardController](../../freeplane/src/main/java/org/freeplane/features/map/clipboard/MapClipboardController.java) · PR: [TreeTableSheetExport](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/TreeTableSheetExport.java) · [TreeTableSheetExportTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableSheetExportTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
