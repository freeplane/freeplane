# [PR #3114 — #2263 Ask before removing many nodes or nodes matching a filter](https://github.com/freeplane/freeplane/pull/3114)

**New functionality, New option · Medium priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3114/files) · [Overview](README.md)

**Last updated:** `2026-12-31T14:28:19+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `255aab269c54a4db00c764efb6141ac5bb679642`

**A large deletion can go unnoticed until undo is impractical.** [Delete](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/DeleteAction.java) and [Cut](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/clipboard/MMapClipboardController.java) currently offer general confirmations, off by default. The [warning script](https://github.com/freeplane/freeplane/discussions/2263) can notify but cannot veto a removal. [Issue #2000](https://github.com/freeplane/freeplane/issues/2000) also mentions moves and scripts; this PR does not cover them.

![Delete or Cut · two independent reasons to ask](images/3114-removal-warnings.svg)

- **Size limit · Medium.** A positive limit applies to the combined selection including folded descendants, not just selected roots. Hidden summary nodes are excluded. The strict comparison matches “more than”; zero disables it.
- **Named filter · Medium.** Any match triggers the same warning. A missing filter prompts on every removal, so a rename is noticeable but disruptive. Like the menu, the first matching filter name wins.

**Recommendation.** Both options are useful independently. The command-level check correctly precedes clipboard and map changes, defaults to Cancel and replaces the general question when triggered. Check large selections before adoption: `NodeRemovalWarning` collects every descendant even when both options are off.

**Verification.** The author reports 181 passing tests including threshold, missing filter, cancellation and clipboard checks, plus Windows trials. No large-map timing was supplied.
