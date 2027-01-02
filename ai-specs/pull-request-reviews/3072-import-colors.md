# Map MindManager topic colors to styles

**New functionality, New option · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The local X5 path has no color-to-style workflow for binary maps. A repeated visual convention can otherwise require extensive manual restyling across a legacy archive. Depends on [MindManager 2002 import](3072-mm2002.md).

![Source legend   /   amber means “Review” — illustration](images/3072-import-colors.svg)

**Proposal and assessment.** Useful for batch migration. For unfamiliar colors the dialog offers an existing style, a new name or the original fill. The conversion table persists mappings across imports. That saves work but identical colors can have different meanings in two projects. Writing to the [default template](3072-import-template.md) is a separate effect.

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover mapping round trips, unknown colors and creating missing styles. Check repeated imports using different legends for the same fill.

[Local ImportMindmanagerFiles](../../freeplane/src/main/java/org/freeplane/features/export/mindmapmode/ImportMindmanagerFiles.java) · PR: [ColorStyleDialog](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/mindmanager2002/ColorStyleDialog.java) · [ConversionTableTest](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/test/java/org/freeplane/features/mindmanager2002/ConversionTableTest.java) · [Issue #3028](https://github.com/freeplane/freeplane/issues/3028)

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
