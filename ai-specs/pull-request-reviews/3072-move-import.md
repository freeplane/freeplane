# Move source files after MindManager import

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local X5 import creates a separate map without moving its source. Tidying converted folders is optional work. Existing bookmarks and other maps may depend on the original location.

![First save   /   converted X5 map — illustration](images/3072-move-import.svg)

**Proposal and assessment.** Do not adopt as submitted. A saved-state title event triggers a move to `OLD_mmp` for the binary reader or `OLD_mmap` for X5. The notification comes after the move. Even a partial [MindManager 2002 import](3072-mm2002.md) can qualify. This is independent of whether the import itself is useful.

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers relocation of the source file without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests verify the move and notification, not the event sequence. Check incomplete conversion, Save As to another folder and a second map linking to the source.

[Local ImportMindmanagerFiles](../../freeplane/src/main/java/org/freeplane/features/export/mindmapmode/ImportMindmanagerFiles.java) · PR: [SourceFileArchiver](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/mindmanager2002/SourceFileArchiver.java) · [SourceFileArchiverTest](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/test/java/org/freeplane/features/mindmanager2002/SourceFileArchiverTest.java) · [Issue #3028](https://github.com/freeplane/freeplane/issues/3028)

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
