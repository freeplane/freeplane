# Suggest a clipboard URL for new links

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The HTML action starts new links with a protocol placeholder. A manual paste is easy. The separate map link action already consults clipboard text.

![Clipboard   /   https://example.org/help — illustration](images/3071-link-prefill.svg)

**Proposal and assessment.** The PR proposes a recognized web address when creating a link, keeping an existing destination ahead of clipboard text. This reduces typing, but unrelated clipboard text that resembles a URL may become an unintended proposal. The user still confirms the dialog.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover surrounding whitespace and rejected text. Check that editing an existing link keeps its address, including on an image.

[Local SHTMLEditLinkAction](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/SHTMLEditLinkAction.java) · PR: [ClipboardUrl](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/text/mindmapmode/ClipboardUrl.java) · [ClipboardUrlTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/text/mindmapmode/ClipboardUrlTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
