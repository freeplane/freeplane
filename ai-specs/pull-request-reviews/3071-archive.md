# Save a map and its images in one archive

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** A local .mm save writes XML. Linked files can be left behind when the map is moved. Portability matters to many users, but sending the folder together is a workaround. Existing links require [embedding linked images](3071-embed-linked.md) for self-containment.

![Send a map with two references to one image — illustration](images/3071-archive.svg)

**Proposal and assessment.** The [save prompt](3071-archive-offer.md) is separate from the format. Plain .mm remains available. The ZIP contains map.mm and deduplicated image entries. Reading buffers all entries and rebuilds inline data in memory. Large-map cost and compatibility with other readers remain open. Assess [moving the original map](3071-move-original.md) separately.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Archive tests cover round trips, duplicate images and unresolved references. Verify backup, autosave, partial archives and memory use with large maps.

[Local MFileManager](../../freeplane/src/main/java/org/freeplane/features/url/mindmapmode/MFileManager.java) · PR: [FpmxArchive](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/url/fpmx/FpmxArchive.java) · [FpmxArchiveTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/url/fpmx/FpmxArchiveTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
