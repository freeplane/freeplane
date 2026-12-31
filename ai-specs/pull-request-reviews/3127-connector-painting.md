# [PR #3127 — #3126 Speed up painting of maps with connectors](https://github.com/freeplane/freeplane/pull/3127)

**Speed up · Medium priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3127/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:10+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `a24faceabc4c6bb3c95b0474bc313ed2e1d85fef`

**Even a tiny repaint can be expensive.** With a large unfolded map,
add one connector and compare repeated 10 × 10 pixel repaints with and
without it. [Issue #3126](https://github.com/freeplane/freeplane/issues/3126) provides the scripts.
Local [MapView](../../freeplane/src/main/java/org/freeplane/view/swing/map/MapView.java) still converts bounds throughout the
visible subtree. This can affect scrolling and typing, mainly on large maps.

![MapView can obtain bounds directly from component offsets rather than going through the screen](images/3127-connector-painting.svg)

**Recommendation.** Adopt the narrower coordinate conversion for attached
views. The PR uses [UITools.convertRectangleToAncestor](../../freeplane/src/main/java/org/freeplane/core/ui/components/UITools.java)
on fresh bounds from `getBounds()`. It changes neither the visibility test
nor the drawing settings. No opt-in is needed.

**Risk.** The helper stops at a missing parent even if it never reaches
`MapView`. A detached endpoint could therefore yield the wrong rectangle.
Child traversal follows attached components. For endpoints,
`getDisplayedNodeView` checks ancestry in a jumped-in view but relies on
map membership in the full view. No detached case was reproduced.

**Verification.** On Windows 11 with Java 23, the author reports median
repaint times of **31–36 ms before and 0.3 ms after** with 4,521 visible
nodes and one connector. The author also reports identical images at
several zoom levels and 183 passing map-view tests. No new regression test covers coordinate equivalence.
No local tests, timings or image comparisons.
