# Task: Defer visual updates while the Format panel is hidden

- **Task Identifier:** 2026-12-31-format-panel
- **Scope:** Separate work needed by other panels from purely visual
  updates to the Format panel. Defer the latter while another tab is
  selected or the tool panel is closed. Refresh the controls from the
  current selection when Format is shown. Verify both transitions and
  the behavior of local modifications while Format is hidden.
- **Motivation:** After initialization, `StyleEditorPanel` updates its
  control groups even when hidden. Skipping those updates outright would
  leave the Styles tab without current local modification data:
  `LocalModificationPublisher` derives it from the Format controls.
- **Constraints:** Keep modification counts, listed properties and their
  reveal and revert actions current. Preserve editability and style
  editor behavior. Check the node references in `displayedNode` and
  `LocalModificationTracker` on map switch and close. Releasing obsolete
  references must not depend on showing Format again.
