# [PR #2992 — Display tag usage counts in the tag panel](https://github.com/freeplane/freeplane/pull/2992)

**New functionality, Behavior change · Medium priority** · BernhardRosenzweig · [Diff](https://github.com/freeplane/freeplane/pull/2992/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `b747024e5bd989f7da4d18f96a1b04bf0e9ed8b4`

**Tag Categories shows names but not how many nodes use each tag.** [#2948](https://github.com/freeplane/freeplane/issues/2948) asks for that information before reorganizing or deleting tags. A node count is useful evidence, not a guarantee that deletion is safe.

![Tag Categories · illustration after three assignments](images/2992-tag-usage.svg)

- **Counts · New functionality · Medium.** `TagUsage` walks the map, counting full tag names once per node. [TagPanelManager](../../freeplane/src/main/java/org/freeplane/features/icon/mindmapmode/TagPanelManager.java) batches edits with a 200 ms timer and refreshes the displayed tree. This avoids counting per row but still traverses the map on the Swing event thread. Counts can briefly lag edits. The new strong reference to `displayedMap` can also retain the last map while the panel is hidden: the visibility check precedes the reset.
- **Fading · Behavior change · Low.** [TagCellRenderer](../../freeplane/src/main/java/org/freeplane/features/icon/mindmapmode/TagCellRenderer.java) dims both the icon and the zero count. This is automatic, without a preference. It can make an available tag look disabled. Category headings do not receive counts.

**Recommendation.** The counting rule fits the request. Verify map release, large-map responsiveness and selected-row contrast before adoption. The author cites 11 previously saved count and renderer results, not a fresh run; the reported JOrtho build failure prevented one. No test exercises delayed refresh across a map switch.
