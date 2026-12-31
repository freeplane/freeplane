# [PR #3056 — Fix hyperlink type setting (rel/abs) for image links (#951)](https://github.com/freeplane/freeplane/pull/3056)

**Bug fix · Medium priority** · flochir · [Diff](https://github.com/freeplane/freeplane/pull/3056/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `1f67d7fa2f10420e0eeed550449e9a5d25dcc58d`

**[Issue #951](https://github.com/freeplane/freeplane/issues/951) is real for some entry points.** With relative links selected, save a map, drop a nearby image, then move the directory tree to a different mount. An absolute path can break. The [file chooser](../../freeplane/src/main/java/org/freeplane/view/swing/features/filepreview/ViewerController.java) already supports relative paths.

![Relative links selected · map and photo in the same folder](images/3056-image-link-paths.svg)

- **Drop · Bug fix · Medium.** [MExternalImageDropListener](../../freeplane/src/main/java/org/freeplane/view/swing/features/filepreview/MExternalImageDropListener.java) currently supplies a file URI directly. The added conversion respects the existing link setting for saved maps. Unsaved maps keep an absolute path.
- **Replace · Bug fix · Medium.** [The popup](../../freeplane/src/main/java/org/freeplane/view/swing/features/filepreview/ExternalImagePopupMenu.java) currently resolves the chosen path back to an absolute URI. Passing the stored URI preserves the choice. [AddExternalImageAction](../../freeplane/src/main/java/org/freeplane/view/swing/features/filepreview/AddExternalImageAction.java) already pastes the stored URI; its changed guard is not a second conversion fix.
- **Node text · Medium · Bug fix claim not established.** [MTextController](../../freeplane/src/main/java/org/freeplane/features/text/mindmapmode/MTextController.java) builds the HTML from the original link before clearing that link. Changing the mode on a call with a null URI cannot rewrite the already constructed image source.

**Recommendation.** Adopt the drop and replacement behavior, not the claim of a general fix. Existing image paths are not migrated. The PR adds no tests for the saved XML or reopening after a move.
