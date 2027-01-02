# Start MindManager import without an open map

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The local action inherits the no-map restriction from AFreeplaneAction. It also reads the active map to initialize the file chooser. Creating a blank map is an easy workaround, but the conversion itself creates a document.

![File → Import   /   no map open — illustration](images/3072-empty-import.svg)

**Proposal and assessment.** The null check and override of map-change handling fit the reported disabled action. Useful for X5 users independently of [MindManager 2002 import](3072-mm2002.md). The override also skips inherited state handling, so action availability in non-editing modes needs confirmation.

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. File-format tests do not test menu enablement. Check startup without a document, closing the last map and cancelling the chooser.

[Local ImportMindmanagerFiles](../../freeplane/src/main/java/org/freeplane/features/export/mindmapmode/ImportMindmanagerFiles.java) · PR: [ImportMindmanagerFiles](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/export/mindmapmode/ImportMindmanagerFiles.java) · [MindmanagerFileFormatTest](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/test/java/org/freeplane/features/mindmanager2002/MindmanagerFileFormatTest.java) · [Action enablement](../../freeplane/src/main/java/org/freeplane/core/ui/AFreeplaneAction.java) · [Issue #3028](https://github.com/freeplane/freeplane/issues/3028)

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
