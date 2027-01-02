# Choose where map image paste goes

**New functionality, New option, Behavior change · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local image-flavor paste requires a saved map, asks for a filename and inserts a linked child. Quickly attaching images to an existing node is useful, but a change here affects familiar paste behavior.

![Clipboard contains an image   /   map focused — illustration](images/3071-paste-target.svg)

**Proposal and assessment.** Keep the target choice separate from endorsing the new default. The PR remembers an explicit choice and uses it on subsequent pastes. Node text and details apply an 800-pixel [resolution limit](3071-image-limit.md), unlike notes. A linked file remains available. The destination is remembered even if insertion subsequently fails.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default image paste target.

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover appending HTML and the NOTE default. Check actual undo, replacing an existing image extension and legibility of a large screenshot.

[Local MMapClipboardController](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/clipboard/MMapClipboardController.java) · PR: [NodeImagePaster](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/map/mindmapmode/clipboard/NodeImagePaster.java) · [ImageHtmlTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/map/mindmapmode/clipboard/ImageHtmlTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
