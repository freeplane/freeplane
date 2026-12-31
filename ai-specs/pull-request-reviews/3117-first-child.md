# [PR #3117 — #3116 Insert moved nodes as the first child while holding Shift](https://github.com/freeplane/freeplane/pull/3117)

**New functionality, Behavior change · Medium priority** · euu2021 · [Diff](https://github.com/freeplane/freeplane/pull/3117/files) · [Overview](README.md)

**Last updated:** `2026-12-31T13:38:53+01:00` · Local HEAD: `eff0a438ee` · Target: `1.13.x`

Reviewed PR head: `edc7c0fc45664ffc9d85e0293a6f3b9124f94d80`

**Moving a node to the front of a folded list takes extra steps.** The [current move command](../../freeplane/src/main/java/org/freeplane/features/map/mindmapmode/ChangeNodeLevelController.java) appends it. [#3116](https://github.com/freeplane/freeplane/issues/3116) also covers distant targets in bookmarks and the outline. The two commits allow separate decisions.

![Move X and Y into Inbox · existing children A, B, C](images/3117-first-child.svg)

- **Shift-drop · New functionality · Medium.** `AS_FIRST_CHILD` inserts at index zero. The clipboard handler reverses incoming items before repeated front insertion, preserving their order. Sibling drops are unchanged. Copies without Shift still follow the existing placement preference.
- **Insertion mark · Behavior change · Medium.** The double arrow is automatic even without Shift. `ChildInsertion` supplies the placement rule to both preview and drop. The live preview depends on drag-source modifier events, especially when the pointer stops.
- **Keyboard · New functionality, Behavior change · Low.** Ctrl+Shift+arrows add first-child moves. In both [mind map](../../freeplane/src/external/resources/xml/mindmapmodemenu.xml) and [code explorer](../../freeplane/src/external/resources/xml/codeexplorermodemenu.xml) modes, the default previous/next-with-folding shortcuts change to Alt+Shift+Left/Right. The new moves are bound in mind map mode. Custom bindings can still conflict.

**Recommendation.** Favor the drag and preview changes. Do not treat the default shortcut reassignment as necessary for them. The author reports 97 tests including ordering, modifier tracking and scaled marks, plus Windows trials. Stationary-pointer changes on Linux and macOS and custom-key conflicts remain unverified.
