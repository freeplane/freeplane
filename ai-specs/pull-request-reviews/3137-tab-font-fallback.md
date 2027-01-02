# [PR #3137 — Preserve font fallback in map tabs](https://github.com/freeplane/freeplane/pull/3137)

**Bug fix · Low priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3137/files) · [Overview](README.md)

**Last updated:** `2026-12-31T17:35:22+01:00` · Local HEAD: `1029b46f6b8c3c3804e10336fa62f4e9b5058aae` · Target: `1.13.x`

Reviewed PR head: `5be3183a48842dc676c4cccce93e4a74483014a9`

**The title is intact, but the tab can lose its visual cue.** On Windows
with FlatLaf IntelliJ, open two maps and rename a tab to **🏠 Home**.
[#3136](https://github.com/freeplane/freeplane/issues/3136) shows a box
where the frame title shows the house. The text remains readable and
the Windows look and feel works, so the impact is limited.

![Illustration of the same tab name with and without font fallback](images/3137-tab-font-fallback.svg)

**Assessment.** Local HEAD still bundles [InfoNode 1.6.1](../../freeplane/lib/idw-gpl-1.6.1-sources.jar).
Its `FontUtil.copy` rebuilds the tab font by name, style and integer size,
losing the fallback. [MapViewDockingWindows](../../freeplane/src/main/java/org/freeplane/main/application/MapViewDockingWindows.java#L510-L517)
sets the menu font later, but Java can consider the fonts equal despite
different glyph coverage. InfoNode then skips notifying the label.

**Merge 👍 as submitted.** The [replacement](https://github.com/freeplane/freeplane/pull/3137/files)
derives the font from the original, preserving fallback before the equality
check. The [bundle loads local classes first](../../build.gradle#L208).
No setting or title conversion is involved. Other InfoNode font copies,
including tooltips, also retain fractional sizes; [Freeplane scales UI fonts
to whole sizes](../../freeplane/src/main/java/org/freeplane/core/ui/components/UITools.java#L756-L762).

**Verification.** The author reports a Windows 11 comparison on Java 23
and passing font and docking tests. The glyph test skips if the source
font cannot show the house. The [docking tests](../../freeplane/src/test/java/org/freeplane/main/application/MapViewDockingWindowsTest.java#L271-L289)
check label text, not painted glyphs. Source inspection only here; no local
Windows reproduction or cross-platform rendering check.
