# Move the original map on archive conversion

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local saving does not relocate an original just because another format was chosen. Avoiding two working copies is convenient, but other maps and bookmarks may still refer to the original path.

![Accept the archive offer   /   save succeeds — illustration](images/3071-move-original.svg)

**Proposal and assessment.** Do not adopt this side effect as submitted. Accepting the [save prompt](3071-archive-offer.md) triggers a move to `OLD_MM_TO_DELETE` after successful save. There is no separate move decision. Recent-file cleanup infers conversion from paths, not successful relocation. #3072 generalizes the move helper for imports.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to moving the original map and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover matched names and collision-safe moves separately. Check a failed move, a path containing spaces and reopening via an existing link.

[Local MFileManager](../../freeplane/src/main/java/org/freeplane/features/url/mindmapmode/MFileManager.java) · PR: [MFileManager](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/url/mindmapmode/MFileManager.java) · [ArchiveConversionTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/main/application/ArchiveConversionTest.java) · [OldMapFolder](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/url/mindmapmode/OldMapFolder.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
