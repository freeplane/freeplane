# Resize an image by dragging handles

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local HTML editing does not install an interactive image overlay. Large illustrations are awkward to fit into a note, especially when comparing their width to adjacent text.

![Select an image   /   drag the lower-right corner — illustration](images/3071-resize-handles.svg)

**Proposal and assessment.** Useful independent of file format. Selecting an image places handles around it. Dragging previews proportional dimensions and release writes width and height. Handles use a fixed eight-pixel hit region and fixed strokes. This needs scaling review before adoption.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests check handle geometry, aspect ratio and minimum dimensions. Check scaled painting, actual hit targets, scrolling and undo.

[Local MTextController](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/MTextController.java) · PR: [ImageResizeHandles](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/text/mindmapmode/ImageResizeHandles.java) · [ImageHandleTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/text/mindmapmode/ImageHandleTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
