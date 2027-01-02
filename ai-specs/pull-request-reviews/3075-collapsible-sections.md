# Remember collapsed sections across sessions

**New functionality · Low priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Long panels require scrolling. This was an independent request within #3034, not a prerequisite for tracking a template. HEAD already installs collapsible groups in Format and Preferences. This comes from the earlier Styles work in the branch, not the template checkbox request.

![Preferences and Format   /   close one group — illustration](images/3075-collapsible-sections.svg)

**Proposal and assessment.** Keep HEAD. The PR stores section state under context-specific keys and reconstructs it when the panel opens. The distinction between an invisible control and an unset property is important for the [modification badge](3073-style-badge.md). No remaining gap was found in the persistence mechanism.

**Merge · [PR #3075](https://github.com/freeplane/freeplane/pull/3075) 👎** — Earlier Styles work overlaps HEAD, the patch includes [edge position](3073-edge-position.md), and [template tracking](3075-follow-template.md) infers intent from matching paths.

**Verification.** Source review only; no local run. Tests check serialization, expansion and independent contexts. Check a search result inside a collapsed section and reopening Format on another selection.

[Local CollapsibleSections](../../freeplane/src/main/java/org/freeplane/core/resources/components/CollapsibleSections.java) · PR: [CollapsedSections](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/main/java/org/freeplane/core/resources/components/CollapsedSections.java) · [CollapsedSectionsTest](https://github.com/freeplane/freeplane/blob/c7cbb366a51acde16d47c197bc6dd80954b64341/freeplane/src/test/java/org/freeplane/core/resources/components/CollapsedSectionsTest.java) · [Local Styles integration](https://github.com/freeplane/freeplane/commit/2fd21c6038cd56a9d462ef076e822d1c037924c2) · [Issue #3034](https://github.com/freeplane/freeplane/issues/3034)

[Diff #3075](https://github.com/freeplane/freeplane/pull/3075/files) · Reviewed PR head: `c7cbb366a51acde16d47c197bc6dd80954b64341`
