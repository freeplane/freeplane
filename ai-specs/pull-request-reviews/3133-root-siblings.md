# [PR #3133 — #3132 Keep the branch intact when a sibling of the jumped-in node is hidden](https://github.com/freeplane/freeplane/pull/3133)

**Bug fix · High priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3133/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `d85476f4539c7fe4ec33dc08f77424dfe7ee9df1`

**Jump out can show a broken branch.** Jump into c3 in one view, hide c1 in another, then jump out. [#3132](https://github.com/freeplane/freeplane/issues/3132) reports missing nodes and an array index exception. Folding and unfolding repairs the display, but the result can look like missing work.

![Parent P · c3 is temporarily displayed as the view root](images/3133-root-siblings.svg)

**Assessment.** The model still contains c3 while its component is outside the parent. [NodeView.addChildViews](../../freeplane/src/main/java/org/freeplane/view/swing/map/NodeView.java) currently probes the component list with the model index. The PR skips only the root taken from this parent and advances a separate component index. Keeping the original insertion index is correct: [NodeViewFactory](../../freeplane/src/main/java/org/freeplane/view/swing/map/NodeViewFactory.java) already converts it.

**Recommendation.** Adopt this focused correction. It changes no visibility settings. Unlike [the folded-parent defect](3125-folded-root-parent.md), the parent still exists and needs its remaining children. Check combinations with moving the root, since the predicate depends on the saved parent.

**Verification.** The author reports four new tests failing before and passing after, covering first, middle and last roots and a missing sibling. Windows trials covered hiding, showing and undo. The author also reports testing with #3122 and #3125.
