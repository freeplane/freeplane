# Archive the former image folder

**New functionality, Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** After [embedding linked images](3071-embed-linked.md), a companion folder can contain redundant files. Manual cleanup is possible. Its contents can also belong to other maps, so convenience alone is a weak reason to relocate it.

![Trip_files/   /   two maps may share one photo — illustration](images/3071-move-folder.svg)

**Proposal and assessment.** Do not rely on the proposed unused-folder check. It scans this map before confirmation. The listener later moves the whole directory once the map looks saved, without rechecking references. Undoing conversion or adding a link before saving can invalidate the original result.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover moving and missing directories, not changed references. Check undo before save and another map referencing the same folder.

[Local MFileManager](../../freeplane/src/main/java/org/freeplane/features/url/mindmapmode/MFileManager.java) · PR: [FolderArchiverAfterSave](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/url/mindmapmode/FolderArchiverAfterSave.java) · [FolderArchiverAfterSaveTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/url/mindmapmode/FolderArchiverAfterSaveTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
