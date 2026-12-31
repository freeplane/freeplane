# Embed existing linked images

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local image references may break after moving a map. Migrating a large map one image at a time is costly. Unlike the [archive format](3071-archive.md), this changes whether subsequent edits to external images appear.

![Local disk   /   photo.png is changed later — illustration](images/3071-embed-linked.svg)

**Proposal and assessment.** The explicit command walks node image extensions, text, details and notes. It resolves local files, retains extension zoom and skips unavailable sources. Useful, but a partial conversion is not proof of portability. A subsequent [folder cleanup](3071-move-folder.md) is a separate choice.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover HTML substitution and image detection. Check missing files mixed with valid ones, relative URLs, undo and saved extension zoom.

[Local MFileManager](../../freeplane/src/main/java/org/freeplane/features/url/mindmapmode/MFileManager.java) · PR: [EmbedImagesAction](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/url/mindmapmode/EmbedImagesAction.java) · [HtmlImageEmbedderTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/url/fpmx/HtmlImageEmbedderTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
