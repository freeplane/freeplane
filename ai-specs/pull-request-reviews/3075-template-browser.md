# Remember the last template folder

**Behavior change · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Repeatedly navigating to the same folder is inconvenient, but the session helper already exists in HEAD. This is separate from changing which template the map follows. This comes from the earlier Styles work in the branch, not the template checkbox request.

![Template chooser   /   one application session — illustration](images/3075-template-browser.svg)

**Proposal and assessment.** No additional implementation appears necessary. The chooser proposes the remembered directory if valid, otherwise the user template directory. It remembers the chooser’s current folder, not a persistent map association. That scope is appropriate for session navigation.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. Tests cover the first visit, a remembered location and a deleted directory. Check what happens when the user browses elsewhere and cancels.

[Local MindMapPreviewWithOptions](../../freeplane/src/main/java/org/freeplane/view/swing/features/filepreview/MindMapPreviewWithOptions.java) · PR: [TemplateBrowseDirectory](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/url/mindmapmode/TemplateBrowseDirectory.java) · [TemplateBrowseDirectoryTest](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/test/java/org/freeplane/features/url/mindmapmode/TemplateBrowseDirectoryTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3034](https://github.com/freeplane/freeplane/issues/3034)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
