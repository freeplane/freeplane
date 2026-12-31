# Import a text tree

**New functionality, New option · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Text paste exists locally. Importing many lines from a file, especially paths sharing prefixes, otherwise involves preprocessing or repeated editing. Useful for migrations, not a fix for ordinary paste.

![Text file   /   path mode with slash separator — illustration](images/3076-text-import.svg)

**Proposal and assessment.** The importer handles tabs, spaces and an optional path separator. It can insert under a selection or create a map. Path mode coalesces equal siblings. Blank lines and empty segments disappear. Suitable for a directory listing, not a lossless inverse of [text export](3076-text-export.md). If adding a node fails, the insertion loop returns without reporting how much of that level was skipped.

**Merge · [PR #3076](https://github.com/freeplane/freeplane/pull/3076) ❓** — Confirm whether export should include children of a folded starting node when folded content is excluded, and verify undo after import.

**Verification.** Source review only; no local run. Tests exercise whitespace, paths, links and encoding fallback. Check undo of a multi-root insertion and two distinct identical sibling names.

[Local MMapClipboardController](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/clipboard/MMapClipboardController.java) · PR: [TextTreeReader](https://github.com/freeplane/freeplane/blob/1562bf91037cb6595eb2fa078c3a6d06b9846b03/freeplane/src/main/java/org/freeplane/features/texttree/TextTreeReader.java) · [TextTreeFormatTest](https://github.com/freeplane/freeplane/blob/1562bf91037cb6595eb2fa078c3a6d06b9846b03/freeplane/src/test/java/org/freeplane/features/texttree/TextTreeFormatTest.java) · [Issue #3027](https://github.com/freeplane/freeplane/issues/3027)

[Diff #3076](https://github.com/freeplane/freeplane/pull/3076/files) · Reviewed PR head: `1562bf91037cb6595eb2fa078c3a6d06b9846b03`
