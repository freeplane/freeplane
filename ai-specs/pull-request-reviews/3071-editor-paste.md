# Paste images into HTML editors

**New functionality · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:28:19+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The map clipboard can add a linked image node. That does not insert pixels into the paragraph being edited. Requiring an external file or leaving the editor for each screenshot interrupts a common documentation workflow.

![Editing a note   /   paste a screenshot — illustration](images/3071-editor-paste.svg)

**Proposal and assessment.** Prioritize in-place insertion independently of the [archive format](3071-archive.md). The editor intercepts image-only content and image files, leaving mixed text and image clipboards to ordinary paste when no files are present. It removes the selection before insertion can fail, so preservation of selected text on failure is not established.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. File-list tests cover images and mixed lists, not replacement or undo. Check a failed insertion over selected text and a browser clipboard offering both text and pixels.

[Local MTextController](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/MTextController.java) · PR: [ClipboardImagePaste](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/text/mindmapmode/ClipboardImagePaste.java) · [ImageFilesTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/text/mindmapmode/ImageFilesTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
