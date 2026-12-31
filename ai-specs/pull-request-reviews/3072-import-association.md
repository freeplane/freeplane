# Associate XML imports with the default template

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local XmlImporter assigns the output URL and marks the result unsaved. It does not explicitly establish a default template association here. Consistency with new maps may help, but this is not required for format conversion.

![Shared XmlImporter   /   a default template exists — illustration](images/3072-import-association.svg)

**Proposal and assessment.** Review separately. The shared XML creation path records the normalized template location when available. With `follow_mind_map_by_default` enabled, it also sets tracking and the modification time. This broadens the effect beyond [MindManager 2002 import](3072-mm2002.md) and can replace source-specific metadata.

**Merge · [PR #3072](https://github.com/freeplane/freeplane/pull/3072) 👎** — Import also triggers [relocation of the source file](3072-move-import.md) without a separate confirmation and can write to the [default template](3072-import-template.md).

**Verification.** Source review only; no local run. Tests cover the follow flag, not an actual imported map with existing style metadata. Check another XML importer and reopening after a template update.

[Local XmlImporter](../../freeplane/src/main/java/org/freeplane/features/export/mindmapmode/XmlImporter.java) · PR: [DefaultTemplateAssociation](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/url/mindmapmode/DefaultTemplateAssociation.java) · [DefaultTemplateAssociationTest](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/test/java/org/freeplane/features/url/mindmapmode/DefaultTemplateAssociationTest.java) · [XmlImporter](https://github.com/freeplane/freeplane/blob/12324b532874b9f6c64686ad86b1734e09ddc8ef/freeplane/src/main/java/org/freeplane/features/export/mindmapmode/XmlImporter.java) · [Issue #3028](https://github.com/freeplane/freeplane/issues/3028)

[Diff #3072](https://github.com/freeplane/freeplane/pull/3072/files) · Reviewed PR head: `12324b532874b9f6c64686ad86b1734e09ddc8ef`
