# Write imported styles to the default template

**New functionality, New option, Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The current XML import does not write new color styles into a shared template. This is a convenience for repeated imports rather than a prerequisite for [color mapping](3072-import-colors.md).

![Color mapping   /   create style “Review” — illustration](images/3072-import-template.svg)

**Proposal and assessment.** Do not adopt the default as submitted. When the color dialog is shown its template checkbox starts selected. Missing styles can be written before conversion and display finish. A writable personal template is edited directly, while bundled templates use a user-directory copy. A later import failure does not roll back that write.

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the default template.

**Verification.** Source review only; no local run. Tests identify missing styles but do not cover the full write sequence. Check cancellation, a later conversion failure and an existing user template with the same name.

[Local XmlImporter](../../freeplane/src/main/java/org/freeplane/features/export/mindmapmode/XmlImporter.java) · PR: [TemplateStyles](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/mindmanager2002/TemplateStyles.java) · [NewStylesTest](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/test/java/org/freeplane/features/mindmanager2002/NewStylesTest.java) · [ColorStyleDialog](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/mindmanager2002/ColorStyleDialog.java) · [Issue #3028](https://github.com/freeplane/freeplane/issues/3028)

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
