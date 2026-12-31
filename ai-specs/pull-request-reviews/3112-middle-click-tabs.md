# [PR #3112 — #2163 Close map tabs with the middle mouse button](https://github.com/freeplane/freeplane/pull/3112)

**New functionality · Low priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3112/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:10+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `78a53aac06294b6ed385bf0bde2cedd3786a4faf`

**The missing feature is a one-click shortcut.** The discussion on
[closed issue #2163](https://github.com/freeplane/freeplane/issues/2163) distinguishes closing an inactive
tab from closing it with the middle button. Local Freeplane already supports
the first through **Close map** in the tab menu. That workaround makes this
a convenience improvement for people with many tabs.

![Schematic tab strip comparing the Close map menu with a middle click on Map B](images/3112-middle-click-tabs.svg)

**Recommendation.** The shortcut is useful and the implementation fits
ordinary tabs. It adds InfoNode’s built-in listener to the root window,
without a preference or a change to the menu.
[The closing handler](../../freeplane/src/main/java/org/freeplane/main/application/MapViewDockingWindows.java) lets
[MapViewController](../../freeplane/src/main/java/org/freeplane/view/swing/map/MapViewController.java)
remove a single view or check for unsaved changes on the last view.

**Risk.** The listener also applies to group tabs. The closing handler
processes contained views one at a time. Cancelling a later close can
leave earlier views closed. That matters for an easy-to-trigger gesture.

**Verification.** The author reports that two new tests fail before the
change and pass afterward. They cover keeping the active tab selected and
aborting a single close. Check grouped and floating tabs before adoption.
No local input tests or manual reproduction.
