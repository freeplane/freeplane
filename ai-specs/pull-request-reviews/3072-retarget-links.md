# Redirect links to converted maps

**New functionality, New option · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** A converted map can still point to legacy documents. Repairing a network of links manually is costly, though this only affects linked archives. Depends on [MindManager 2002 import](3072-mm2002.md).

![Import Index.mmp   /   link to Budget.mmp — illustration](images/3072-retarget-links.svg)

**Proposal and assessment.** An explicit prompt is appropriate. The code appends .mm to nested, case-insensitive .mmp targets without arguments. It does not check whether the target has been converted, and it will not find a differently named file or a later .fpmx conversion. Declining retains the old address.

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover nested links, case and arguments. Check missing targets, fragments and a link reopened after a second format conversion.

[Local ImportMindmanagerFiles](../../freeplane/src/main/java/org/freeplane/features/export/mindmapmode/ImportMindmanagerFiles.java) · PR: [Mm2002Map](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/mindmanager2002/Mm2002Map.java) · [Mm2002MapLinksTest](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/test/java/org/freeplane/features/mindmanager2002/Mm2002MapLinksTest.java) · [Issue #3028](https://github.com/freeplane/freeplane/issues/3028)

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
