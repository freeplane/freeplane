# Keep large image payloads out of HTML parsing

**Speed up · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local rich-text cleanup processes the whole HTML string. Embedded screenshots can make this much larger than linked images. The reported freeze has not been reproduced or timed. Impact grows with use of [in-editor paste](3071-editor-paste.md).

![RichTextModel   /   note with a large data URI — illustration](images/3071-defer-images.svg)

**Proposal and assessment.** The parser sees short tokens for matching Base64 payloads of at least 20,000 characters. Restoration is plausible, but replacement scans ordinary text too. A literal token matching a generated one can be rewritten. Undo cleanup also depends on reflection. Do not treat this as a measured speedup.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover small, large and multiple payloads. Check literal placeholder text, undo history and timings on the same image-heavy note.

[Local RichTextModel](../../freeplane/src/main/java/org/freeplane/features/text/RichTextModel.java) · PR: [DeferredImageSources](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/url/fpmx/DeferredImageSources.java) · [DeferredImageSourcesTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/url/fpmx/DeferredImageSourcesTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
