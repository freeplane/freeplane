# Export branches as indented text or paths

**New functionality, New option · Medium priority** · JeanGarf · [Overview](README.md)

**Last updated:** `2026-12-31T14:20:29+01:00` · Local HEAD: `b393ec721bcc54931c7a9f2e4b185b32b1e25d70` · Target: `1.13.x`

**Problem and impact.** Local clipboard text and plain-text export cover basic outlines. Creating one complete path per leaf, or exporting only a chosen scope with visibility rules, is the useful addition for sharing lists.

![Export “June”   /   include the selected root — illustration](images/3076-text-export.svg)

**Proposal and assessment.** The action confirms overwrite and opens the generated .txt file. It warns about separators, but flattens line breaks and omits internal links. A folded starting node is deliberately traversed even when folded descendants are excluded. Review that exception before relying on visibility as an export boundary.

**Merge · [PR #3076](https://github.com/freeplane/freeplane/pull/3076) ❓** — Confirm whether export should include children of a folded starting node when folded content is excluded, and verify undo after import.

**Verification.** Source review only; no local run. Extraction tests explicitly keep children of a folded start. File and format tests cover encoding and paths. Check the actual dialog, cancellation and repeated export.

[Local MindMapPlainTextWriter](../../freeplane/src/main/java/org/freeplane/features/map/clipboard/MindMapPlainTextWriter.java) · PR: [ExportTextTreeAction](https://github.com/freeplane/freeplane/blob/1562bf91037cb6595eb2fa078c3a6d06b9846b03/freeplane/src/main/java/org/freeplane/features/texttree/mindmapmode/ExportTextTreeAction.java) · [TextTreeExtractionTest](https://github.com/freeplane/freeplane/blob/1562bf91037cb6595eb2fa078c3a6d06b9846b03/freeplane/src/test/java/org/freeplane/features/texttree/TextTreeExtractionTest.java) · [Issue #3027](https://github.com/freeplane/freeplane/issues/3027)

[Diff #3076](https://github.com/freeplane/freeplane/pull/3076/files) · Reviewed PR head: `1562bf91037cb6595eb2fa078c3a6d06b9846b03`
