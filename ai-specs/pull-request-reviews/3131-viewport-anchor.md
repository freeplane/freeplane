# [PR #3131 — Prevent a brief map jump when inserting, deleting or moving nodes](https://github.com/freeplane/freeplane/pull/3131)

**Bug fix · Medium priority** · bekoeppel · [Diff](https://github.com/freeplane/freeplane/pull/3131/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `8532b8de45dba66de62887fe54ee449c868d2542`

**A node can move for one frame even when no scrolling is needed.** With a parent near the middle of the viewport, insert or delete a child. The [PR captures](https://github.com/freeplane/freeplane/pull/3131) also show a move into a folded target. The author observed a 16 px displacement in the examples. The final layout is correct.

![Insert a child · illustrative vertical motion of the parent](images/3131-viewport-anchor.svg)

**Assessment.** [MapView](../../freeplane/src/main/java/org/freeplane/view/swing/map/MapView.java) skips scrolling while selection changes are queued. The PR extracts anchor restoration from [MapScroller.scrollView](../../freeplane/src/main/java/org/freeplane/view/swing/map/MapScroller.java) and permits that part during layout. It leaves the request to reveal the selection pending. This corrects a transient visual defect, not scrolling speed or a layout preference.

**Recommendation.** Adopt the separation if repeated layouts before selection settles do not apply the same delta twice. The extracted method moves the viewport without itself updating the stored anchor location.

**Verification.** The new test checks both first and settled positions for one pending layout. The author reports 0 instead of 16 px correction before the fix, both lifecycle tests passing afterward, and Linux trials including editing near the viewport edge. Repeated pending layouts are not covered by that test.
