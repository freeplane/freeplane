# [PR #3130 — Align the inline editor with the node text baseline](https://github.com/freeplane/freeplane/pull/3130)

**Bug fix · Medium priority** · bekoeppel · [Diff](https://github.com/freeplane/freeplane/pull/3130/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `330d878f262414afff76122bad18f884caf33dab`

**Type a letter in an empty node and press Enter.** The author measured a 13 px upward shift on Linux at 136 DPI, versus 2 px on an existing line. The local code explains two sources of movement. The result remains readable, but the distraction recurs during ordinary editing.

![Inline editor · baseline illustration, not to scale](images/3130-inline-baseline.svg)

- **Empty line · Medium.** [ZoomableLabelUI](../../freeplane/src/main/java/org/freeplane/view/swing/map/ZoomableLabelUI.java) measures the actual empty string. The PR uses a space only for the available editing rectangle, giving it line height without inserting text into the node.
- **Overlay border · Medium.** [EditNodeTextField](../../freeplane/src/main/java/org/freeplane/view/swing/map/mindmapmode/EditNodeTextField.java) clamps the editor’s top edge to zero. Allowing a negative offset for overlays aligns the text inset. Embedded editors retain the clipping guard.

**Recommendation.** Both corrections fit the geometry and require no new option. Verify border clipping with custom fonts and nonstandard scaling. The author reports all 20 editor tests passing, including both text directions and icons, and Linux captures at 136 and 176 DPI. Those measurements are not universal offsets.
