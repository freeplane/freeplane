# Inspect and restore individual style overrides

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** The [modification badge](3073-style-badge.md) alone cannot explain why a node looks different. The local menu already lists modified properties and allows individual or complete restoration, so the original need is covered. This comes from the earlier Styles work in the branch, not the template checkbox request.

![Style “Review”   /   two local changes — illustration](images/3075-style-reset.svg)

**Proposal and assessment.** Keep HEAD. The PR publishes property entries and callbacks and drops restored rows while leaving the menu open. That is useful, but independent of setting a new style. Replacing the local menu would require checking selection changes while a menu is open.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. PR tests isolate labels and a single revert. Local menu tests add coverage. Check undo after two successive restores and a property inside a collapsed group.

[Local LocalModificationMenu](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/LocalModificationMenu.java) · PR: [LocalModificationMenu](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/LocalModificationMenu.java) · [LocalModificationListerTest](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/styleeditorpanel/LocalModificationListerTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3034](https://github.com/freeplane/freeplane/issues/3034)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
