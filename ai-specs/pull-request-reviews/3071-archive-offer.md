# Offer archive conversion during Save

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local Save writes the current map format. A prompt makes the [archive format](3071-archive.md) discoverable, but interrupts a routine command even when the user has not requested conversion.

![Save Trip.mm   /   embedded image detected — illustration](images/3071-archive-offer.svg)

**Proposal and assessment.** The PR tests for embedded node images and rich text, then sets a per-map flag before asking. Declining keeps the original format. Accepting can trigger [moving the original map](3071-move-original.md). The flag also suppresses another offer on the same map object after an overwrite refusal. Review the two choices independently.

**Merge · [PR #3071](https://github.com/freeplane/freeplane/pull/3071) 👎** — The patch couples image editing to [moving the original map](3071-move-original.md) and a change to the default [image paste target](3071-paste-target.md).

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Image detection tests cover attachments and node text. Check refusal, failed writes, a later Save and reopening the map.

[Local MFileManager](../../freeplane/src/main/java/org/freeplane/features/url/mindmapmode/MFileManager.java) · PR: [MFileManager](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/url/mindmapmode/MFileManager.java) · [MapEmbeddedImagesTest](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/test/java/org/freeplane/features/url/mindmapmode/MapEmbeddedImagesTest.java) · [OldMapFolder](https://github.com/freeplane/freeplane/blob/6362ce3b408abc5d2226730dda6cfb146dd4f01e/freeplane/src/main/java/org/freeplane/features/url/mindmapmode/OldMapFolder.java) · [Issue #483](https://github.com/freeplane/freeplane/issues/483)

[Diff #3071](https://github.com/freeplane/freeplane/pull/3071/files) · Reviewed PR head: `6362ce3b408abc5d2226730dda6cfb146dd4f01e`

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
