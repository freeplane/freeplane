# Set exact image dimensions

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The local editor lacks this dedicated size dialog. Exact sizing is most useful for consistent illustrations across notes and is independent of [resize handles](3071-resize-handles.md).

![Resize an unlinked image   /   800 × 400 — illustration](images/3071-image-size.svg)

**Proposal and assessment.** A useful secondary control. Double-clicking an unlinked image opens the dialog. Linked images open their destination instead, so the context menu matters. Width and height track the current ratio, while percentage can refer to the original width. A previously distorted image may stay distorted.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Arithmetic tests cover ratios and percentages. Check cancellation, undo and an image whose original size is unavailable.

[Local EditNodeWYSIWYG](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/EditNodeWYSIWYG.java) · PR: [ImageSizeDialog](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/text/mindmapmode/ImageSizeDialog.java) · [ImageResizingTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/url/fpmx/ImageResizingTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
