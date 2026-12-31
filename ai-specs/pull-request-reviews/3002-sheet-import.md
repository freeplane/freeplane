# Paste a spreadsheet as a TreeTable

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local paste can create ordinary nodes but cannot infer a [TreeTable](3002-branch-table.md) from a spreadsheet. An explicit import is useful for existing comparisons and is distinct from exporting them.

![Paste Special   /   choose Paste as table — illustration](images/3002-sheet-import.svg)

**Proposal and assessment.** Paste as table prefers HTML, then tab-separated text. The importer infers header depth from empty leading cells and reconstructs indented lines as trees. The same layout can describe an intentionally blank row label. Treat as a structural interpretation, not a lossless spreadsheet round trip.

**Merge · [PR #3002](https://github.com/freeplane/freeplane/pull/3002) 👎** — The [style migration](3002-style-migration.md) can affect maps with no table, and [moving rows into cells](3002-cell-transfer.md) can discard values on a move.

**Verification.** Source review only; no local run. Tests cover grouped headers, quoted multiline cells and duplicates. Check formulas, blank first-column values, merged cells and undo with a real clipboard.

[Local MMapClipboardController](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/clipboard/MMapClipboardController.java) · PR: [TreeTableSheetImport](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/main/java/org/freeplane/features/treetable/TreeTableSheetImport.java) · [TreeTableSheetImportTest](https://github.com/freeplane/freeplane/blob/796d6b95777ed242656b98f6443597f697bda611/freeplane/src/test/java/org/freeplane/features/treetable/TreeTableSheetImportTest.java) · [Issue #2230](https://github.com/freeplane/freeplane/issues/2230)

[Diff #3002](https://github.com/freeplane/freeplane/pull/3002/files) · Reviewed PR head: `796d6b95777ed242656b98f6443597f697bda611`
