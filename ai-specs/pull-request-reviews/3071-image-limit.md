# Reduce image resolution in node text and details

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The local linked-image paste does not impose this target-specific 800-pixel limit. Smaller images may reduce map size, but fine print in screenshots can become unreadable. This matters when choosing a [image paste target](3071-paste-target.md).

![Paste the same 1600 × 900 screenshot — illustration](images/3071-image-limit.svg)

**Proposal and assessment.** Do not adopt the silent limit as part of target selection. NodeImagePaster resamples the bitmap before PNG encoding for node text and details. Note paste bypasses the limit. Enlarging the result with [resize handles](3071-resize-handles.md) cannot restore discarded detail.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover image encoding and restoration, not the width boundary. Check 800 and 801 pixels and paste the same wide diagram into text and a note.

[Local MMapClipboardController](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/clipboard/MMapClipboardController.java) · PR: [ImageDataUri](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/url/fpmx/ImageDataUri.java) · [ImageDataUriTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/url/fpmx/ImageDataUriTest.java) · [NodeImagePaster](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/map/mindmapmode/clipboard/NodeImagePaster.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
