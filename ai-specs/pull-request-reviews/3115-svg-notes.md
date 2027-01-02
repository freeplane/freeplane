# [PR #3115 — checkbox on/off for notes panel in Dynamic SVG (HTML)](https://github.com/freeplane/freeplane/pull/3115)

**Behavior change · Low priority** · macmarrum · [Diff](https://github.com/freeplane/freeplane/pull/3115/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `508be95c8393db70c5bc236ae1ab67093fff7808`

**The collapsed Notes bar still occupies space.** In [Dynamic SVG (HTML)](../../freeplane_plugin_svg/src/main/resources/org/freeplane/plugin/svg/dynamic-svg.html), select a node with a note and set the side panel to 0%. All five size buttons remain visible. This proposal replaces [#3103](https://github.com/freeplane/freeplane/pull/3103); it changes newly exported viewers, not the desktop editor.

![Dynamic SVG (HTML) · schematic controls](images/3115-svg-notes.svg)

**Assessment.** The checkbox separates visibility from the last nonzero size. It starts unchecked; the first expansion uses 25%. Deselecting hides the panel but does not reset `enabled` or `chosen`, so another note can open expanded. There is no option for the previous controls.

**Recommendation.** The compact bar is worthwhile for side panels. Do not adopt the diff unchanged: scoping the pressed-button CSS to `.note-controls` also removes the selected zoom preset’s highlight. That unrelated behavior change has no stated benefit.

**Verification.** The [existing tests](../../freeplane_plugin_svg/src/test/javascript/dynamic-svg.test.cjs) check `noteSizes` and `notePanelSize`, which the new renderer no longer calls. The diff adds no browser check for remembered size, leaving 100% mode or zoom highlighting.
