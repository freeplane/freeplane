# Task: Keep ancestors of the current view root unfolded

- **Ticket:** #3124
- **Scope:** Prevent folding from breaking the return path after Jump in.
  Cover the parent and higher ancestors, including folds caused by Undo,
  Redo, transaction rollback and scripts. Restore selections with
  minimal navigation. Keep the sibling fix from #3133. Exclude the separate
  viewport positioning issue after undoing Hidden node.
- **Motivation:** Folding above the current view root can leave a blank map,
  show a child under a folded parent or duplicate it on the next unfold.
- **Scenario:** P has children c1 through c4.
  - Starting at the map root, unfold P, then Jump in at c3. Undo
    returns to the map root before folding P. P is folded and selected.
    Redo shows all four children again.
  - If the previous view root was a branch containing P, Undo stops
    there. It goes back another level only if P is still outside that
    view. P itself can be selected as the view root.
  - Rolling back a transaction that unfolded P returns to the same
    view and selects P just as Undo would.
  - Edit a node inside a branch, then Jump out. Undo restores the
    selection in the broader view without jumping back into the branch.
  - Delete a selected node, then Jump in at its sibling. Undo brings the
    node back before leaving the sibling's branch to select it. If the
    same sibling is the view root again at Redo, leave that branch before
    selecting and deleting the node again.
  - A script folds P or a higher ancestor while c3 remains the view
    root. The path back to c3 stays open in this view. Jump out returns
    to the previous view root and shows c3 once in its place under P.
- **Constraints:** Preserve model folding, Undo and Redo history, selection
  restoration, and independent folding in other views. Do not unfold
  missing ancestors at startup or change the former root's own fold state.
- **Briefing:** In the `freeplane` module, Jump in moves an existing
  `NodeView` from its parent to the top of a `MapView`. The node stays in
  the same place in the map. A view can be unfolded even when the map
  stores a folded state. The undo history holds the selected node IDs
  separately from the changes to the map.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.core.undo {
    class UndoHandler {
      +addActor(actor: IActor): void
      +undo(): void
      +rollback(): void
      +redo(): void
    }
    class CompoundActor {
      +undo(): void
      +act(): void
    }
    class SelectionActor {
      +undo(): void
      +act(): void
    }
    UndoHandler --> CompoundActor : records edits
    CompoundActor --> SelectionActor : first when present
  }
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.view.swing.map {
    class MapView {
      +getRoot(): NodeView
      +usePreviousViewRoot(): void
      ~restoreRootNode(): void
    }
    class NodeView {
      +getNode(): NodeModel
      +setFolded(folded: boolean): void
      +isFolded(): boolean
      ~fireFoldingChanged(): void
    }
    MapView --> NodeView : current root and saved parent
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant "CompoundActor" as U
  participant "P : NodeView" as P
  participant "SelectionActor" as S
  participant "MapView" as V
  U -> P : Undo unfolding P while c3 is the view root
  P -> P : Remove remaining child views
  U -> S : Restore selection of P
  S -> V : Display P outside c3
  V -> P : Return c3 at index 2
  P --> V : Illegal component position
  @enduml
  ```

  - [Issue #3124](https://github.com/freeplane/freeplane/issues/3124)
    also reports failure on explicit Jump out after a script folds an
    ancestor. Removing a higher ancestor's children removes P itself.
    #3133 accounts for the absent child when updating siblings, not for
    the removal of the branch.
  - `UndoHandler.addActor` puts a `SelectionActor` first when it has a
    selection to save. `CompoundActor` runs in reverse for Undo and
    forward for Redo. Thus Redo already restores selection first.
  - Selection restoration currently returns straight to the map root
    for an outside node. In contrast, Jump out uses the last view root
    in this view's history, falling back to the map root. A view root
    is selectable and always appears unfolded. Undo may itself bring
    a deleted selection target back. ID lookup alone does not check
    whether a node is still part of the tree.
  - Committed transactions can contain nested groups. Rollback uses
    the same reverse traversal as Undo. Only Redo uses forward replay
    in the undo handler.
  - `MapViewJumpOutContextRestorationTest` substitutes the reveal step.
    `MapViewRootSiblingsTest` updates siblings without folding. Neither
    exercises folding above a live view root followed by Jump out.
  - Fix jump-out context restoration for restored view roots defines how
    an initially absent path is revealed. The README points to external
    help. There is no project glossary or living document for this rule.
- **Analysis:**
  - Keep the current view root when it contains the saved selection.
    Never jump in automatically because restoring a selection does not
    require recreating the original view.
  - Keep folding independent of selection because one edit can fold or
    unfold several nodes that were never selected.
  - Jump out before reversing the edit when an available selection
    target is outside the current root so that folding can apply normally.
  - Use the closest suitable view root when restoring a selection so
    that the remaining navigation history is preserved.
  - Use one undo method for Undo and rollback because both reverse
    edits and restore the saved selection.
  - Keep `SelectionActor.prepareViewForSelection()` package-private
    so that `CompoundActor` can request a Jump out before reversing
    the edits without restoring the selection early.
  - Restore the selection after undoing the edit because a selected
    node may not exist again until the edit has been undone.
  - Prevent the fold in the affected view rather than detach the saved
    parent as in #3125, so that the original branch remains available.
  - Leave the model change intact because other views can have different
    roots and Undo and Redo must continue to work.
  - Jump out must reveal the former view root in its previous context
    so that folding cannot make the return path unusable.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.core.undo {
    class "<plain>**=**</plain> UndoHandler" as H {
      + <plain>**=**</plain> undo(): void
      + <plain>**=**</plain> rollback(): void
      + <plain>**=**</plain> redo(): void
    }
    class "<plain>**±**</plain> CompoundActor" as C {
      + <plain>**±**</plain> undo(): void
      + <plain>**=**</plain> act(): void
    }
    class "<plain>**±**</plain> SelectionActor" as S {
      ~ <plain>**+**</plain> prepareViewForSelection(): void
      + <plain>**=**</plain> undo(): void
      + <plain>**=**</plain> act(): void
    }
    H --> C : replay edits
    C --> S : prepare view
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant "Undo, rollback or Redo" as U
  participant "Map view" as V
  participant "Map" as M
  opt Undo or rollback
    U -> V : Jump out as needed for available targets
    U -> M : Undo the edit
    M --> U : Deleted nodes are now available
  end
  U -> M : Resolve saved selection in the current tree
  loop Any eligible target outside the view root
    U -> V : Jump out one level
    V --> U : Previous view root or map root
  end
  U -> V : Restore selection
  opt Redo only
    U -> M : Replay the edit
  end
  @enduml
  ```

  - Use one navigation rule in the active view of the same map. Skip
    navigation without a saved selection or view. Resolve saved IDs in
    order. Consider only nodes still in the map tree that selection
    restoration accepts under the current filter. A root contains
    itself and its descendants. Check all targets, not just the first.
  - Use the existing saved node IDs. Do not store a view root, navigation
    history or view-specific folding state in the undo history. Keep the
    current root if it contains the targets, even after a manual Jump out.
  - While any target lies outside, use the existing Jump out operation
    through `IMapViewManager.usePreviousViewRoot()` and check the new
    view root. Stop at the first fitting context or the map root.
    Do not invent intermediate roots or consume older history. Do not
    restore the saved selection early or add an undoable edit.
  - When P becomes the view root, it remains selectable and appears
    unfolded even if Undo folds it in the model. When P is below the
    restored root, it can visibly fold before being selected.
  - Undo and rollback both use `CompoundActor.undo()`. Prepare the view
    for the group's leading selection before reversing the edits.
    Preserve the existing replay order within nested groups.
  - Keep the final navigation check in the shared selection restoration
    logic. Resolve the IDs again: a missing or detached node cannot
    trigger early navigation but a node restored by reversing the edit
    now counts. On Redo this check runs before the edit.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class "<plain>**±**</plain> NodeView" as N {
        + <plain>**=**</plain> getNode(): NodeModel
        + <plain>**=**</plain> setFolded(folded: boolean): void
        + <plain>**=**</plain> isFolded(): boolean
      }
      class "<plain>**=**</plain> MapView" as V {
        + <plain>**=**</plain> getRoot(): NodeView
        + <plain>**=**</plain> usePreviousViewRoot(): void
      }
    }
    package features.map {
      class "<plain>**=**</plain> NodeModel" as M {
        + <plain>**=**</plain> isDescendantOf(node: NodeModel): boolean
      }
    }
    N --> V : own view's current root
    N -right-> M : check ancestry
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant "Map" as M
  participant "View with c3 as root" as V
  participant "Previous context" as C
  M -> V : Fold P or a higher ancestor
  V -> V : Keep the path to c3 open
  opt Undo or Redo leaves c3 as root
    M -> V : Change folding again
    V -> V : Preserve the same path
  end
  V -> C : Jump out
  C --> V : Previous root with c3 visible under P
  @enduml
  ```

  - Check each fold independently of selection. If the current view
    root is a descendant of the node in the model, keep that ancestor
    open in this view and retain its children. Do not rely on the
    temporary Swing parent. Keep forced refreshes for hidden children
    and encryption intact.
  - Preserve ordinary folds outside that path, the current root's own
    folding rules and the existing handling of already detached roots.
    Never write a compensating unfold to the model. Explicit Jump out
    still takes just one step.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `SelectionActorTest`
      - **+** `selectionInsideTheViewKeepsItsRoot`: The root itself
        and its descendants require no navigation on Undo or Redo.
      - **+** `unavailableTargetsDoNotTriggerEarlyNavigation`: A saved ID
        missing from the map or pointing into a detached subtree does
        not cause a Jump out. Neither does a filtered-out target.
      - **+** `inactiveMapDoesNotChangeTheCurrentView`: Undo and Redo
        on another map must not switch maps or change the view root.
    - **+** `CompoundActorTest`
      - **+** `nestedEditsKeepTheirReplayOrder`: With nested groups,
        verify each edit runs once, in reverse order for Undo and
        forward order for Redo, including groups without a selection.
    - **+** `MapViewAncestorFoldingTest`
      - **+** `rollbackRestoresTheParentSelectionLikeUndo`: Unfold P in
        a transaction with P selected under B, then Jump in at c3.
        Roll back. Check that the view returns to B before P folds,
        then P is selected and folded under B.
      - **+** `undoAndRedoAfterJumpOutKeepTheBroaderView`: Edit a
        descendant inside a branch, Jump out, then undo and redo the
        edit. The descendant is selected under the broader root.
        Neither replay jumps in or adds a navigation history entry.
      - **+** `undoDeletionFindsTheNearestViewAfterRestoringTheNode`:
        Jump into A, delete a selected child of B inside A, then Jump
        in at B and at a sibling. Undo must restore the child before
        leaving the sibling, stop at B and select the restored child.
        Check that A remains the next Jump out destination.
      - **+** `redoStopsAtTheNearestViewBeforeReplayingTheEdit`:
        Undo an edit to P. Jump into A, then B, then c3 below P in B.
        Redo. Verify B is the view root and P is selected when the
        edit runs, with A still available on Jump out.
      - **+** `onlyAncestorsOfTheViewRootResistFolding`: With c3 as
        root, change folding on P and an unselected branch below c3
        in one edit. Check both model changes. Only P must stay open
        in this view. Verify both states after Undo and Redo.
      - **+** `undoStopsAtTheNearestViewContainingTheSelection`:
        Jump into A, then B, then c3. With P under B, Undo stops at
        B and retains A for the next Jump out. With a saved selection
        spanning two branches of A, Undo stops at A and restores both
        nodes. Check that the edit is undone only once.
      - **+** `undoCanSelectThePreviousViewRoot`: Unfold P, Jump in
        at P and then c3. Undo stops at P, selected and open as root
        but folded in the model. Jump out shows P folded under its
        parent, without losing or duplicating P.
      - **+** `undoUnfoldingRestoresTheParentSelection`: Start with P
        folded as in #3124. Select P, unfold it, select c3, Jump in and
        invoke Undo. Check that the map root is restored before P folds,
        then P is selected. P must be folded in both model and view,
        with no children displayed and no exception. Redo must show
        all four children once in their original order.
      - **+** `jumpOutShowsTheFormerRootOnceUnderItsParent`: Jump into
        c1, c2, c3 or c4. Fold P while inside the chosen child. Check
        that P stays open in this view before Jump out. Exercise Jump
        out and verify all four children in order, the former root in
        view and no duplicate child or missing subtree.
      - **+** `nestedJumpOutPreservesThePathThroughAHigherAncestor`:
        Jump into a branch, then into c3 below P. Fold an ancestor
        between the branch and P. Jump out twice, checking the restored
        context and visibility of the former root at each step.
      - **+** `foldingProtectionIsLocalToTheView`: Use two views of
        the same map with different roots. A fold of P must still take
        effect in the model and in the view applying it outside c3.
        A sibling branch remains foldable.
      - **+** `jumpOutWorksAfterUndoAndRedoOfAnAncestorFold`: With
        c3 selected as view root, fold P by script. Undo and redo the
        fold, checking the model and view after each action. Jump out
        must show c3 under P without changing the model's folded state.
    - **=** `MapViewJumpOutContextRestorationTest`
      - **=** `usePreviousViewRootRevealsOldRootPathOnMapRootFallback`:
        A detached root remains reachable without a history entry.
      - **=** `usePreviousViewRootRestoresPreviousRootFromModelHistory`:
        Jump out still restores the previous root from history.
