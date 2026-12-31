# [PR #3125 — #3124 Keep the map visible after folding above the jumped-in node](https://github.com/freeplane/freeplane/pull/3125)

**Bug fix · High priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3125/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `842713a940f4355ec33b4301007f82cdef0e0508`

**Undo can leave no map visible.** Unfold P, jump into its third child and undo the unfold. [#3124](https://github.com/freeplane/freeplane/issues/3124) reports a blank view and an illegal component position. Earlier children can instead appear under a folded parent or twice after unfolding. These are display failures, not evidence that the map data was deleted.

![P has four children · jump into c3, then undo unfolding P](images/3125-folded-root-parent.svg)

**Assessment.** [MapView.restoreRootNode](../../freeplane/src/main/java/org/freeplane/view/swing/map/MapView.java) removes the displayed root before reinserting it at its model index. Folding has already removed the parent's child components. The PR routes folding and removal through `removeChildViews`, clearing the saved parent only when it is the one losing its children. The existing detached-root path then applies. No preference or change to normal unfolding is needed.

**Recommendation.** Adopt the ownership check. A blank view can force reopening the map. The important regression boundary is a parent that remains unfolded: it must still receive its child exactly once. [Sibling visibility](3133-root-siblings.md) is a separate failure.

**Verification.** The contributor reports four of five new tests failed before the patch; all passed afterward, including ancestor folding and both unfold orders. Windows trials also covered undo and redo.
