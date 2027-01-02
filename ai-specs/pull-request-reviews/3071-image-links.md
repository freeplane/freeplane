# Edit and follow links on images

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The existing link dialog handles text selections, not an explicit selected-image branch. Image references are useful in illustrated instructions even for externally stored pictures.

![Same image file   /   different destination — illustration](images/3071-image-links.svg)

**Proposal and assessment.** The PR edits the image’s anchor attribute rather than its source. Empty input removes the anchor. Double-click follows the link instead of opening the [image size](3071-image-size.md) dialog. The image context menu exposes both commands. Worth considering once selection boundaries are verified.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. The clipboard URL tests do not exercise image attributes. Check adjacent linked text, removing a link, saving and reopening, and double-click dispatch.

[Local SHTMLEditLinkAction](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/SHTMLEditLinkAction.java) · PR: [ImageLinks](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/text/mindmapmode/ImageLinks.java) · [ClipboardUrlTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/text/mindmapmode/ClipboardUrlTest.java) · [EmbeddedImageResizer](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/text/mindmapmode/EmbeddedImageResizer.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
