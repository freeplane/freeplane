# [PR #3113 — Add option to use the Windows title bar with FlatLaf](https://github.com/freeplane/freeplane/pull/3113)

**New option · Low priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3113/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `81aa778edb9e13f4fd484547a81cb63fcfbeea45`

**The active window can be hard to distinguish.** With Windows accent colors enabled, a FlatLaf title bar may not show the system accent. Local [FrameController](../../freeplane/src/main/java/org/freeplane/features/ui/FrameController.java) offers no Freeplane preference for this. The contributor identifies `flatlaf.useWindowDecorations=false` as a workaround.

![FlatLaf on Windows · illustrative active window](images/3113-windows-title-bar.svg)

**Assessment.** The Windows-only **Use Windows title bar** preference defaults to off. Startup configures the FlatLaf default; [the change listener](../../freeplane/src/main/java/org/freeplane/main/application/FreeplaneGUIStarter.java) updates open windows. Windows controls the actual color. The additional menu row costs vertical space. The author reports that an explicit JVM setting still takes precedence.

**Recommendation.** The opt-in behavior is reasonable. Check the platform boundary: the preference control is Windows-only, but `configureFlatTitleBar()` runs for FlatLaf without a Windows check. The new tests exercise the UI default, not native decoration changes. The author reports Windows 11 checks with dialogs, full screen and look-and-feel switching; other platforms remain unverified.
