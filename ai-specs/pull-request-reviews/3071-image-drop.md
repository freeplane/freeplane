# Drop image files into rich text

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Dropping files on a map is not equivalent to dropping pictures into an editable note. Existing editor setup lacks this dedicated insertion path. Clipboard paste offers a partial workaround.

![Drag photo.png into a paragraph — illustration](images/3071-image-drop.svg)

**Proposal and assessment.** The handler accepts copy or link and refuses a move-only source, contrary to the broader issue wording. That protects originals. It replaces the drop target with `COPY_OR_MOVE` despite its LINK branch, and rejects an entire mixed list. Verify compatibility before adopting.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Unit tests check action preference and move refusal, not negotiated drag events. Check a link-only source, a mixed selection and non-image drops.

[Local EditNodeWYSIWYG](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/EditNodeWYSIWYG.java) · PR: [ImageFileDrop](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/text/mindmapmode/ImageFileDrop.java) · [ImageFileDropTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/text/mindmapmode/ImageFileDropTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
