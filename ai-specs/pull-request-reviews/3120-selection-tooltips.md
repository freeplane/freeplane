# [PR #3120 — #3119 Display tooltips of nodes selected without the mouse](https://github.com/freeplane/freeplane/pull/3120)

**New functionality, New option, Behavior change · Medium priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3120/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `1ac62d504901cf85975b1fd1032778f12340f766`

**Arrow-key navigation cannot reveal all minimized text without another action.** Local [NodeTooltipManager](../../freeplane/src/main/java/org/freeplane/view/swing/map/NodeTooltipManager.java) dismisses an unrelated tooltip on selection but does not schedule one. [#3119](https://github.com/freeplane/freeplane/issues/3119) asks for keyboard access without expanding the node or reaching for the mouse.

![Select a minimized node with the arrow keys](images/3120-selection-tooltips.svg)

**Assessment.** The new **Display tooltips of selected nodes** preference defaults to on. It uses the existing delay, focus and tooltip eligibility checks. Mouse selection is excluded. Bookmark and script selections can also qualify. Disabling the preference restores hover-only behavior. A link target still requires pointing at its icon.

**Recommendation.** Support keyboard access. Treat automatic popups for all non-mouse selections as a separate consequence of the default: they can obscure the next node. The shared [TooltipHover](../../freeplane/src/main/java/org/freeplane/view/swing/map/TooltipHover.java) logic is plausible, but its first pointer event sets the resting position rather than proving the pointer was stationary.

**Verification.** The author reports six new hover tests and Windows trials. With zero delay, scrolling can make the tooltip blink. The tests do not establish native focus, screen placement or pointer handoff on other platforms.
