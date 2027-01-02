# Open the HTML link dialog with `Ctrl+K`

**New functionality, Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The local link action exists already. A direct key binding saves a menu trip but is not essential for creating a link.

![HTML editor   /   text selected — illustration](images/3071-link-shortcut.svg)

**Proposal and assessment.** The focused editor binds `Ctrl+K` to `editLink`. The [existing setting](../../freeplane/src/viewer/resources/freeplane.properties) `simplyhtml.blackFontColorAccelerator` also names `Ctrl+K`. Verify which action wins before adopting the shortcut. It is independent of [image links](3071-image-links.md).

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. No shortcut dispatch test added. Check a remapped shortcut, read-only content and the macOS modifier convention.

[Local SHTMLEditLinkAction](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/SHTMLEditLinkAction.java) · PR: [LinkShortcut](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/text/mindmapmode/LinkShortcut.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
