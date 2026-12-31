# Add saved imports to recent files

**Behavior change · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** XmlImporter sets a URL before the first save. Local recent-file updates listen for URL changes, so a save to the same URL can miss registration. The reported gap is plausible. Manually opening the output is a workaround.

![Import Plan.mmap   /   URL assigned before save — illustration](images/3072-saved-recent.svg)

**Proposal and assessment.** The new notification covers that gap but also promotes ordinary saved maps via `MAP_VIEW_TITLE`. The check suppresses only a map already first. This changes ordering outside import, so the proposed event scope needs scrutiny.

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. The new test checks list position only. Existing history tests cover restoration. Check first save, ordinary resave, background save and reopening at the last node.

[Local LastOpenedList](../../freeplane/src/main/java/org/freeplane/main/application/LastOpenedList.java) · PR: [LastOpenedList](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/main/application/LastOpenedList.java) · [RecentFilesHeadTest](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/test/java/org/freeplane/main/application/RecentFilesHeadTest.java) · [MMapController](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/map/mindmapmode/MMapController.java) · [Issue #3028](https://github.com/freeplane/freeplane/issues/3028)

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
