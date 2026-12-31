# Follow the associated template

**New functionality, New option · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The local dialog still has separate associated-template and tracked-map fields. Selecting the same file twice is error-prone, especially after changing templates. This is the distinct request in #3053, not the earlier Styles panel work.

![Change associated template   /   A.mm → B.mm — illustration](images/3075-follow-template.svg)

**Proposal and assessment.** Useful, with a compatibility concern. Checking saves the previous target, follows the template and disables the tracked-map chooser and actions. Unchecking restores the old target. The code infers intent from equal paths, so an existing manual match can silently start following future template changes.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and template tracking infers intent from matching paths.

**Verification.** Source review only; no local run. Tests cover restoration and changing templates. Check reopening a map with manually equal paths, clearing the association and undoing the related property writes.

[Local ManageAssociatedMindMapsDialog](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/ManageAssociatedMindMapsDialog.java) · PR: [TemplateFollowing](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/TemplateFollowing.java) · [TemplateFollowingTest](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/TemplateFollowingTest.java) · [Issue #3053](https://github.com/freeplane/freeplane/issues/3053)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
