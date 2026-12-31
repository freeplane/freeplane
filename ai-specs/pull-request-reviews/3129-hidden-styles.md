# [PR #3129 — #3128 Release closed maps from the hidden Styles list](https://github.com/freeplane/freeplane/pull/3129)

**Bug fix, Memory leak · High priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3129/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:10+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `ce1030c17c47bacd778b5a5ed3c4c769b67ed347`

**Local HEAD already addresses the leak in the GitHub target branch.**
With the tool panel closed, repeatedly open and close maps.
[Issue #3128](https://github.com/freeplane/freeplane/issues/3128) reports that all eight closed maps stayed
in memory. Showing Styles once released the accumulated rows. Large maps
and long sessions make this costly without any change to the defaults.

![Comparison of row retention on the GitHub branch, in the PR and at local HEAD](images/3129-hidden-styles.svg)

**Assessment.** In [the GitHub version](https://github.com/freeplane/freeplane/blob/b6523072a420e1d1287d98de66f6bbf9e526e7e9/freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanel.java#L862-L867),
each renderer is also a Swing component. Removing it from its parent before
replacement addresses the accumulation without changing visible behavior.
The PR's cast to `Component` relies on that specific design.

**Recommendation.** Do not apply this patch to local HEAD.
[StylesPanel](../../freeplane/src/main/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanel.java) now separates `StyleRowRenderer` from
`StyleRowComponent`. The cast would fail. Commits `88877028e3` and
`97829b1ff7` reuse one component, clear map references and defer hidden
measurements. The PR's test also assumes the renderer is the component.

**Verification.** The author reports 34 retained rows falling to one and
eight retained closed maps falling to one on Windows. The remaining map
was attributed to the Maps menu. The PR tests row retention, not garbage
collection. Local tests cover [component reuse](../../freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanelPreviewTest.java) and
[clearing closed-map rows](../../freeplane/src/test/java/org/freeplane/features/styles/mindmapmode/stylespane/StylesPanelVisibilityTest.java).
No local tests or heap measurements were run for this review.
