# Capture a screen region from Freeplane

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** An OS screenshot followed by paste already works. Combining the steps helps frequent screenshot users, but is less important than [in-editor paste](3071-editor-paste.md).

![Screen capture   /   `Ctrl+Shift+I` — illustration](images/3071-capture.svg)

**Proposal and assessment.** The menu binds `Ctrl+Shift+I` to ScreenCaptureAction, not ordinary paste. It hides showing windows, captures the combined desktop, restores windows and sends a crop to the [image paste target](3071-paste-target.md). This prevents capturing the hidden Freeplane window itself. The timed capture and restoration need platform checks.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Selection tests cover negative origins, clamping and tiny regions, not permission denial, cancellation or mixed monitor scaling.

[Local MClipboardControllers](../../freeplane/src/main/java/org/freeplane/features/clipboard/mindmapmode/MClipboardControllers.java) · PR: [ScreenSnipper](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/clipboard/mindmapmode/ScreenSnipper.java) · [SnipSelectionTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/clipboard/mindmapmode/SnipSelectionTest.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
