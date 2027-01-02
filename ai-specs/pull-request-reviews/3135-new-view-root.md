# [PR #3135 — #3134 Keep the jump in when opening a new map view](https://github.com/freeplane/freeplane/pull/3135)

**Behavior change · Medium priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3135/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `8b86fffc549e913928b8de6367168721131f9486`

**A new view keeps the selection but loses its branch context.** Jump into Sink, select Pipe size below it and invoke **New map view**. [#3134](https://github.com/freeplane/freeplane/issues/3134) explains why finding the exact root again is harder than jumping out. Both workflows are legitimate; this is a default change, not a demonstrated defect.

![New map view · Pipe size selected inside Sink](images/3135-new-view-root.svg)

**Assessment.** [NewMapViewAction](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/NewMapViewAction.java) switches to a dedicated manager method. [MapViewController](../../freeplane/src/main/java/org/freeplane/view/swing/map/MapViewController.java) creates and selects the new view before copying the root and history. Copying entries rather than sharing a list keeps later navigation independent. Bookmarks and commands specifying their own roots retain their paths.

**Recommendation.** The behavior is coherent for duplicating a working view. Users who want an overview now need one Jump out per level; no preference restores the old default. The Swing path looks plausible, but the new [headless method](../../freeplane/src/main/java/org/freeplane/main/headlessmode/HeadlessMapViewController.java) throws and the tests do not exercise the action-to-manager call.

**Verification.** The author reports 82 passing tests including three new root-copy cases and Windows checks with nested roots. Those cases verify independent histories and unchanged whole-map views, not all manager implementations.
