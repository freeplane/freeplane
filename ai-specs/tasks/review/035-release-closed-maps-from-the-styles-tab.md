# Task: Release closed maps from the Styles tab

- **Ticket:** [#3128](https://github.com/freeplane/freeplane/issues/3128)
- **Scope:** Reuse one Swing component for the Styles list, not the
  renderer or its state. Release obsolete map references without waiting
  for a paint. Defer unnecessary updates while the Styles tab is hidden.
- **Motivation:** Opening and closing maps with the tool panel closed or
  another tab selected can leave every closed map in memory. The list
  also updates previews that nobody can see.
- **Constraints:** Preserve style assignment, expansion, row heights and
  Follow selection. Do not depend on Swing's internal container structure
  or change how the Maps menu manages its entries.

## Subtask: Release obsolete style data while reusing one row component

- **Status:** review
- **Scope:** Keep preview formatting, measurement, painting and caching
  in the reusable component. Separate the renderer and immutable row data
  from it. Verify that repeated measurements without painting neither
  accumulate components nor reuse stale data.
- **Motivation:** A hidden list may be measured many times before Swing
  paints it. The fix must work even if the list is never painted again.
- **Scenario:** With another tab selected, open and close several maps.
  The Styles tab must not keep the closed maps alive. On returning to it,
  expand a style and edit its details. The preview and its height must
  reflect the edit even if the list width did not change.
- **Briefing:** Start in `StylesPanel.java` in the `freeplane` module's
  `stylespane` package. Swing caches row dimensions. Freeplane separately
  caches formatted content for expanded styles. Replacing the renderer
  currently invalidates both caches but also creates a new component.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "Styles tab" {
    class StylesPanel {
      - model: DefaultListModel<StyleListItem>
      - expandedStyles: Set<NodeModel>
      - refreshLooks()
      - reloadStyles()
      - layoutFor(\nindex: int,\nwidth: int,\nincludeContents: boolean\n)\n: PreviewLayout
    }
    class StyleList {
      - remeasureRows()
      + setBounds(x: int, y: int, width: int, height: int)
    }
    class StyleRow {
      - header: String
      - blank: boolean
      - definition: NodeModel
      - style: IStyle
      - look: StyleLook
      - selected: boolean
      - current: boolean
      - focused: boolean
      - canAssign: boolean
      - assignmentSource: StyleAssignmentSource
      - modifications: int
      - hovered: Target
      - sectionWidth: int
      - currentFrameColor: Color
      - expandedSections: Map<NodeModel, List<PreviewSection>>
      + getListCellRendererComponent(\nlist: JList<? extends StyleListItem>,\nvalue: StyleListItem,\nindex: int,\nisSelected: boolean,\ncellHasFocus: boolean\n)\n: Component
      + getPreferredSize(): Dimension
      # paintComponent(graphics: Graphics)
    }
    class JComponent
    interface "ListCellRenderer<StyleListItem>" as Renderer
    class CellRendererPane
    StyleRow --|> JComponent
    StyleRow ..|> Renderer
    StylesPanel *-- StyleList : list
    StyleList --> StyleRow : current renderer
    StyleList *-- CellRendererPane : Swing child
    CellRendererPane --> "0..*" StyleRow : measured components
  }
  @enduml
  ```

  `MModeControllerFactory` registers the panel for node and map events
  independently of tab visibility. A definition belongs to a style map,
  which can share the parent map's `AttributeRegistry`. That registry
  points back to the parent map. A `StyleNode` also holds a node directly.

  ```plantuml
  @startuml sequence
  participant StylesPanel
  participant StyleList
  participant BasicListUI
  participant CellRendererPane
  loop Refresh followed by a size query without painting
    StylesPanel -> StyleList : remeasureRows()
    StyleList -> StyleList : setCellRenderer(new StyleRow())
    StyleList -> BasicListUI : cellRenderer changed
    BasicListUI -> BasicListUI : invalidate row dimensions
    StyleList -> BasicListUI : getCellBounds(...)
    BasicListUI -> CellRendererPane : add current renderer
    BasicListUI -> BasicListUI : measure preferred sizes
  end
  opt List painted later
    BasicListUI -> CellRendererPane : removeAll()
  end
  @enduml
  ```

  - In Java 21, `BasicListUI.updateLayoutState` measures variable-height
    cells. A refresh need not cause an immediate measurement. Adding the
    same component to its current `CellRendererPane` has no effect.
  - Expansion and width changes also call `remeasureRows()`. Within one
    component, `expandedSections` caches formatted details, attributes
    and notes by style definition. A width change clears the cache.
    At the same width, a refresh currently discards it by replacing the
    component.
  - `layoutFor` asks the renderer for a component and uses that component's
    layout for hit testing and tooltips. `StylesPanelTestSupport.renderer`
    uses the same contract. Neither requires the renderer itself to be
    a component.
  - `StylesPanelPreviewTest` exercises real list bounds and offscreen
    rendering but does not check component reuse or a same-width edit
    to an already expanded style. Its fixture uses one map for both the
    styles and the selected node, not the real map ownership chain.
  - `README.md` and the architecture decisions do not specify this
    behavior. No project glossary was found.
- **Analysis:**
  - Reuse the component because Swing's measurement pane retains the
    component returned for each cell until painting.
  - Replace the renderer on refresh so that Swing invalidates row heights.
  - Create immutable state for each row so that a header, separator or
    different style cannot inherit fields from the preceding row.
  - Keep the preview cache in the component because it formats, measures
    and paints content for multiple expanded styles. Clear it on refresh
    so that obsolete definitions are released even without another paint.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "Styles tab" {
    class "<plain>**±**</plain> StylesPanel" as Panel {
      - <plain>**=**</plain> model: DefaultListModel<StyleListItem>
      - <plain>**=**</plain> expandedStyles: Set<NodeModel>
      - <plain>**=**</plain> refreshLooks()
      - <plain>**=**</plain> reloadStyles()
      - <plain>**±**</plain> layoutFor(\nindex: int,\nwidth: int,\nincludeContents: boolean\n)\n: PreviewLayout
    }
    class "<plain>**±**</plain> StyleList" as Rows {
      - <plain>**+**</plain> styleRowComponent: StyleRowComponent
      - <plain>**±**</plain> remeasureRows()
      + <plain>**=**</plain> setBounds(x: int, y: int, width: int, height: int)
    }
    class "<plain>**±**</plain> StyleRowComponent" as Row {
      - <plain>**=**</plain> sectionWidth: int
      - <plain>**=**</plain> currentFrameColor: Color
      - <plain>**=**</plain> expandedSections: Map<NodeModel, List<PreviewSection>>
      + <plain>**-**</plain> getListCellRendererComponent(\nlist: JList<? extends StyleListItem>,\nvalue: StyleListItem,\nindex: int,\nisSelected: boolean,\ncellHasFocus: boolean\n)\n: Component
      - <plain>**+**</plain> clearPreview()
      + <plain>**±**</plain> getPreferredSize(): Dimension
    }
    class "<plain>**+**</plain> StyleRowRenderer" as Renderer {
      - <plain>**+**</plain> styleRowComponent: StyleRowComponent
      + <plain>**+**</plain> getListCellRendererComponent(\nlist: JList<? extends StyleListItem>,\nvalue: StyleListItem,\nindex: int,\nisSelected: boolean,\ncellHasFocus: boolean\n)\n: Component
    }
    class "<plain>**=**</plain> JComponent" as Component
    interface "<plain>**=**</plain> ListCellRenderer<StyleListItem>" as Contract
    Panel *-- Rows : list
    Rows *-- "1" Row : styleRowComponent
    Rows --> Renderer : current renderer
    Renderer --> Row : configures and returns
    Renderer ..|> Contract
    Row --|> Component
  }
  @enduml
  ```

  Rename the existing `StyleRow` component to `StyleRowComponent`.
  Update the cast in `layoutFor` to use the returned component's new type.
  Keep the list, component and renderer private inside `StylesPanel`.
  Use the same installation path at construction and remeasurement.
  Keep the existing model and refresh triggers, including expansion
  and width changes. Do not manipulate Swing's renderer pane.

  ```plantuml
  @startuml
  set separator none
  package "Styles tab" {
    class "<plain>**±**</plain> StyleRowComponent" as Row {
      - <plain>**-**</plain> header: String
      - <plain>**-**</plain> blank: boolean
      - <plain>**-**</plain> definition: NodeModel
      - <plain>**-**</plain> style: IStyle
      - <plain>**-**</plain> look: StyleLook
      - <plain>**-**</plain> selected: boolean
      - <plain>**-**</plain> current: boolean
      - <plain>**-**</plain> focused: boolean
      - <plain>**-**</plain> canAssign: boolean
      - <plain>**-**</plain> assignmentSource: StyleAssignmentSource
      - <plain>**-**</plain> modifications: int
      - <plain>**-**</plain> hovered: Target
      - <plain>**+**</plain> styleRow: StyleRow
      - <plain>**+**</plain> configure(styleRow: StyleRow)
      # <plain>**±**</plain> paintComponent(graphics: Graphics)
    }
    class "<plain>**+**</plain> StyleRow" as State {
      - <plain>**+**</plain> header: String
      - <plain>**+**</plain> isBlank: boolean
      - <plain>**+**</plain> definition: NodeModel
      - <plain>**+**</plain> style: IStyle
      - <plain>**+**</plain> look: StyleLook
      - <plain>**+**</plain> isSelected: boolean
      - <plain>**+**</plain> isCurrent: boolean
      - <plain>**+**</plain> isFocused: boolean
      - <plain>**+**</plain> canAssign: boolean
      - <plain>**+**</plain> assignmentSource: StyleAssignmentSource
      - <plain>**+**</plain> modifications: int
      - <plain>**+**</plain> hovered: Target
    }
    class "<plain>**+**</plain> StyleRowRenderer" as Renderer
    Row --> "0..1" State : current cell
    Renderer ..> State : creates
  }
  @enduml
  ```

  Use the name `StyleRow` for the immutable data for one cell. Make it
  a private static nested class with final fields. Capture references
  to map nodes, not copies. Keep Swing's selection argument distinct
  from the current style. Swing measures with selection off, but the
  current style still needs its controls. Derive focus, hover, assignment
  source and modification count as before. Headers and separators carry
  no style or definition.

  The renderer creates the row data and passes only `styleRow` to the
  component. Neither the renderer nor the row stores formatted content
  or a reference to the preview cache.

  ```plantuml
  @startuml sequence
  participant StyleList
  participant StyleRowRenderer
  participant StyleRowComponent
  participant BasicListUI
  StyleList -> StyleRowComponent : clearPreview()
  StyleRowComponent -> StyleRowComponent : discard current row and cached previews
  StyleList -> StyleRowRenderer : new StyleRowRenderer(styleRowComponent)
  StyleList -> StyleList : setCellRenderer(new renderer)
  StyleList -> BasicListUI : cellRenderer changed
  BasicListUI -> BasicListUI : invalidate row dimensions
  opt Later measurement
    loop Each cell
      BasicListUI -> StyleRowRenderer : getListCellRendererComponent(...)
      StyleRowRenderer -> StyleRowRenderer : create StyleRow for this cell
      StyleRowRenderer -> StyleRowComponent : configure(styleRow)
      StyleRowRenderer --> BasicListUI : same component
      BasicListUI -> StyleRowComponent : getPreferredSize()
      opt Expanded content needed
        StyleRowComponent -> StyleRowComponent : reuse or measure sections for this definition
      end
    end
  end
  @enduml
  ```

  - On every refresh, even at unchanged width or with an empty model,
    clear `styleRow`, the accessible name and all `expandedSections`
    entries. Reset `sectionWidth` and `currentFrameColor` to their initial
    values. Until configured, the component paints nothing and reports
    zero preferred size.
  - Configuring another cell changes the row and its accessible name,
    not the cache. Use the existing map keyed by style definition to
    share measured sections across sizing, painting and tooltip lookup.
    Clear the map when the content width changes. Keep hit testing on
    the same layout. The component never looks up the renderer.
  - Preserve the panel's expansion choices independently of cached
    sections. On map changes keep only surviving definitions and update
    the primary node, style and assignment sources. Clear those references
    when there is no selection. Preserve Follow selection and the order
    of pending scroll requests.
  - **Living documents:** None affected

- **Test specification:**
  - **Automated tests:**
    - **±** `StylesPanelPreviewTest`
      - **+** `reusesOneRowComponentBetweenPaints`: With a real Swing
        list offscreen, query a style's bounds before and after repeated
        selections, node changes and width changes without painting.
        Each refresh supplies a different renderer, but every renderer
        returns the original component. Check the actual style row, not
        just the section heading.
      - **+** `updatesExpandedDetailsAtTheSameWidth`: Expand a style,
        replace short details with longer text of a different color,
        and notify the panel. At unchanged width the row grows and
        paints the new text instead of the old text.
      - **+** `keepsExpandedDetailsSeparateAcrossRows`: Disable
        `minimizeOtherStylesWhenExpanding`. Expand two styles with
        different detail colors and heights. Measure both and paint
        them in reverse order. Each shows only its own details at
        its measured height. At unchanged width, switching rows and
        painting must not transform the already measured details again.
      - **+** `clearsTheLastPreviewWhenTheMapCloses`: Configure a styled
        row with expanded content and a nonempty accessible name, then
        switch to no map and no selection. Without painting the list,
        verify it is empty and the retained component has no accessible
        name and zero preferred size. Paint it offscreen at the former
        size and check that it draws nothing.
      - **+** `doesNotCarryStyleDataIntoAHeading`: Configure a current
        style and then a heading on the same component. Verify the
        heading's name, height and appearance match those obtained
        before configuring the style.
      - **=** `keepsPreviewFormattingWhenSelectionChanges`: Node changes
        preserve style formatting; a style font change alters row height.
      - **=** `remembersExpansionWhenAllStyleIconsTemporarilyFit`: Width
        changes preserve expansion and restore the original preview.
      - **=** `keepsTheExpandedStyleWhenSelectingAnotherNode`: The new
        selection does not replace the expanded style's details.
    - **=** `StylesPanelAssignmentTest`
      - **=** `stylesListExposesTheAccessibleRoleAndNameOfAStyleRow`:
        A configured style exposes its role and name.
      - **=** `preservesManualScrollingOnUnrelatedRefreshes`: Node and
        map refreshes leave manual scrolling intact.
    - **=** `StylesPanelDisplayScaleTest`
      - **=** `scalesStylesTabAndFormatBadge`: At scales 1 and 1.5,
        check measured height, rendered text, frame and clicks on
        rendered controls.
  - **Manual tests:**
    - Check actual retention separately from component identity. With
      one map open, open and close eight more in succession, first with
      the tool panel closed and then with another tab selected. Before
      showing Styles, inspect live maps after collection. The count must
      not grow with closed maps. Distinguish the last map held by the
      Maps menu from any reference through the Styles list. Repeat after
      expanding a style and closing its map. Check that neither
      `styleRow` nor the keys or values of `expandedSections` retain the
      old map. The single-map fixture cannot establish which objects
      keep a real closed map alive.

## Subtask: Defer preview updates while the Styles tab is hidden

- **Status:** review
- **Scope:** Defer preview work while the tool panel is closed or another
  tab is selected. Verify that showing the Styles tab refreshes it once
  from the latest map, selection and available width, without replaying
  intermediate changes.
- **Motivation:** Reusing the component prevents accumulation but does not
  avoid repeatedly preparing previews that are not displayed.
- **Scenario:** Expand a style and switch to another tab. Edit its details,
  change the selected node several times and resize the tool panel. Return
  to Styles. The expanded preview fits the new width and the current style
  matches the last selection. Closing the tool panel has the same effect
  as switching tabs. If the map closes meanwhile, reopening Styles shows
  only the new map's styles, or an empty list if no map remains.
- **Constraints:** Build on the renderer fix. Release previous map references
  immediately, even when no map remains. Preserve expansion for surviving
  styles and manual scrolling when Follow selection does not call for a
  scroll. Account for queued updates and a viewport not yet laid out.
- **Briefing:** In the `freeplane` module, `StylesPanel` receives map and
  selection events independently of the tool panel. Swing can ask for
  row sizes without painting. The reusable `StyleRowComponent` from the
  first subtask lets the panel discard a preview without requesting new
  row heights.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "Styles tab" {
    class MModeControllerFactory
    class StylesPanel {
      + StylesPanel(modeController: ModeController)
      + onSelect(node: NodeModel)
      + onDeselect(node: NodeModel)
      + nodeChanged(event: NodeChangeEvent)
      + mapChanged(event: MapChangeEvent)
      + afterMapChange(oldMap: MapModel, newMap: MapModel)
    }
    class StyleList {
      + setBounds(x: int, y: int, width: int, height: int)
    }
    class StyleRowRenderer {
      + getListCellRendererComponent(\nlist: JList<? extends StyleListItem>,\nvalue: StyleListItem,\nindex: int,\nisSelected: boolean,\ncellHasFocus: boolean\n)\n: Component
    }
    class StyleRowComponent
    MModeControllerFactory --> StylesPanel : registers listeners
    StylesPanel *-- StyleList : owns
    StyleList --> StyleRowRenderer : replaces to invalidate heights
    StyleList *-- StyleRowComponent : keeps one
    StyleRowRenderer -right-> StyleRowComponent : configures
  }
  @enduml
  ```

  `OneTouchCollapseResizer` hides the containing tabbed pane. The selected
  tab can remain visible in its own right while its parent is hidden.
  `TagPanelManager` already observes changes in whether a panel is showing
  through its entire hierarchy.

  ```plantuml
  @startuml sequence
  participant StylesPanel
  participant StyleList
  participant SwingUtilities
  group Even with the Styles tab hidden
    alt Construction or map switch
      StylesPanel -> StylesPanel : reloadStyles()
    else Style definitions changed
      StylesPanel -> SwingUtilities : invokeLater
      SwingUtilities -> StylesPanel : reloadStyles()
    end
    StylesPanel -> StylesPanel : refreshLooks()
    StylesPanel -> StyleList : remeasureRows()
    loop Each selection or node change
      StylesPanel -> StylesPanel : refreshLooks()
      StylesPanel -> StyleList : remeasureRows()
    end
    opt List width changes
      StyleList -> StyleList : remeasureRows()
    end
  end
  @enduml
  ```

  Deselection and ordinary changes to the active map also queue updates.
  Follow selection compares the primary node by identity and its style
  by equality. A queued scroll can run with an old, nonzero viewport
  height even after the tab is hidden.

  The list model, expanded definitions, primary node and style, assignment
  sources and last preview can all refer to a map. Clearing the preview
  alone does not clear the panel.

  `StylesPanelTestSupport.styleList` and
  `StyleAssignmentTestFixture.openStylesPanel` prepare offscreen tests
  without showing a window. Those tests currently rely on eager loading.
  The README does not describe this behavior. No applicable ADR, project
  glossary or living document list was found.
- **Analysis:**
  - Defer preview work, not map cleanup, so that closing a map never
    requires a later visit to Styles to release it.
  - Use the last selection and width because intermediate states were
    never displayed.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "Styles tab" {
    class "<plain>**=**</plain> MModeControllerFactory" as Factory
    class "<plain>**±**</plain> StylesPanel" as Panel {
      + <plain>**=**</plain> StylesPanel(modeController: ModeController)
      ~ <plain>**+**</plain> showingChanged(isShowing: boolean)
      + <plain>**±**</plain> onSelect(node: NodeModel)
      + <plain>**±**</plain> onDeselect(node: NodeModel)
      + <plain>**±**</plain> nodeChanged(event: NodeChangeEvent)
      + <plain>**±**</plain> mapChanged(event: MapChangeEvent)
      + <plain>**±**</plain> afterMapChange(oldMap: MapModel, newMap: MapModel)
    }
    class "<plain>**±**</plain> StyleList" as List {
      + <plain>**±**</plain> setBounds(x: int, y: int, width: int, height: int)
    }
    class "<plain>**±**</plain> StyleRowRenderer" as Renderer {
      + <plain>**±**</plain> getListCellRendererComponent(\nlist: JList<? extends StyleListItem>,\nvalue: StyleListItem,\nindex: int,\nisSelected: boolean,\ncellHasFocus: boolean\n)\n: Component
    }
    class "<plain>**=**</plain> StyleRowComponent" as Component
    Factory --> Panel : registers listeners
    Panel *-- List : controls preview updates
    List --> Renderer : replaces when showing
    List *-- Component : keeps one
    Renderer -right-> Component : configures only\nwhen showing
  }
  @enduml
  ```

  In the shared constructor, start with an empty model and a pending
  reload. Install the initial renderer without requesting measurement.
  On `HierarchyEvent.SHOWING_CHANGED`, pass the panel's `isShowing()`
  result to `showingChanged`. Ignore repeated values. Keep the existing
  map and node listeners registered.

  ```plantuml
  @startuml sequence
  participant "Swing hierarchy" as Swing
  participant StylesPanel
  participant StyleList
  participant StyleRowComponent
  Swing -> StylesPanel : Styles tab hidden
  StylesPanel -> StyleRowComponent : clearPreview()
  loop While hidden
    alt Active map replaced or closed
      StylesPanel -> StyleList : clear selection and model
      StylesPanel -> StylesPanel : release old map data now
      StylesPanel -> StylesPanel : remember reload
    else Styles changed
      StylesPanel -> StylesPanel : remember reload
    else Selection, node or ordinary map change
      StylesPanel -> StylesPanel : remember refresh
    else Width changed
      StyleList -> StylesPanel : remember measurement
    end
  end
  Swing -> StylesPanel : Styles tab showing
  alt Reload or refresh pending
    opt Reload pending
      StylesPanel -> StyleList : rebuild from current map
    end
    StylesPanel -> StylesPanel : refreshLooks() for latest selection
    StylesPanel -> StyleList : remeasureRows()
  else Only measurement pending
    StylesPanel -> StyleList : remeasureRows()
  end
  opt Follow selection pending and viewport ready
    StylesPanel -> StyleList : reveal current style
  end
  @enduml
  ```

  - **While hidden:** Record only the work needed, never the events or
    their map or node arguments. A reload includes a refresh, which
    includes measurement. Do not query styles or assignment sources,
    replace the renderer, schedule preview work or scroll. If Swing
    requests a cell anyway, return the cleared component without creating
    a `StyleRow` and mark measurement pending. Keep the existing filter
    for ordinary changes, including node moves, insertions and deletions:
    ignore changes outside the active map even while hidden.
  - **Map change:** When the map identity changes, also clear expanded
    definitions, primary node and style, assignment sources, hover and
    focus indices, pending scroll and cached preview immediately. Do not
    retain the old map for comparison. A same-map reload keeps expansion
    for definitions still present. With no map, leave the list empty
    and unselected, even if a selection event is still queued.
  - **Queued updates:** Keep the existing immediate and deferred timing
    while showing.
    Record deferred requests before posting them. On hide, fold any
    outstanding requests into the pending work. A callback posted before
    hiding must do nothing even if the tab has since reopened. Apply
    the same rule to callbacks superseded by a map switch.
  - **On showing:** Consume the pending work once on the event dispatch
    thread before painting. Read the current map and selection then.
    Reuse the existing reload path, not a reload followed by another
    refresh. Skip refresh if nothing is pending. Measure at the current
    list width; a later layout change to a different width still
    invalidates heights normally.
  - **Follow selection:** Compare with the last displayed primary node
    and style, not intermediate selections. Reveal a valid current style
    only for an effective change with Follow selection enabled or an
    outstanding request. Recheck visibility and selection before scrolling.
    Keep the request until the viewport has positive dimensions, retrying
    on show or resize. Cancel it if no valid row remains or Follow
    selection is off. When no scroll is due, preserve the manual scroll
    position within the new bounds.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `StylesPanelVisibilityTest`
      - **+** `loadsStylesOnlyWhenTheTabFirstShows`: Start with a
        different tab selected. Change selection and list width twice.
        Check no style enumeration or renderer replacement. Select Styles
        and verify one enumeration, one invalidation at fixed width and
        the correct current row. Switching away and back without changes
        must not repeat the work.
      - **+** `refreshesExpandedDetailsOnceWhenTheToolPanelReopens`:
        Expand a row, hide the ancestor, edit details and change width
        and selection repeatedly. Even a hidden cell size request must
        not format details. Check unchanged renderer and no assignment
        lookup while hidden. Reopen at the final width and verify one
        invalidation, the selected row and rendered, wrapped new details.
      - **+** `remeasuresOnlyForTheLastHiddenWidth`: Hide an expanded
        style, change the list width twice and report an ordinary change
        in another map. Reopen at the narrower width. Verify a single
        invalidation and taller wrapped details without a style reload
        or assignment lookup.
      - **+** `doesNotReplayQueuedChangesAfterSwitchingTabs`: Queue
        deselection and style changes, switch tabs, change the styles
        again and return before the callbacks run. After draining the
        queue, verify one rebuild with the latest styles, retained
        expansion only for surviving definitions and no extra refresh.
      - **+** `clearsClosedMapRowsBeforeTheTabReturns`: Configure an
        expanded row and queue a refresh. Hide Styles and close the map.
        Immediately check the empty model, cleared selection and blank
        component with zero size and no accessible name. Drain callbacks
        while hidden and show with no map. The list must stay empty.
      - **+** `showsOnlyTheLastMapOpenedWhileHidden`: Switch maps while
        hidden. Verify no intermediate style enumeration. On return,
        check only the last map's rows and assignment sources, with no
        expansion inherited by a same-named style.
      - **+** `followsTheLastSelectionAfterLayout`: Hide before a queued
        scroll, change selection again and drain callbacks. Check no
        scroll while hidden or on return with a zero-height viewport.
        Supply a usable viewport and verify the last style becomes
        visible. Further resizes must not undo manual scrolling.
      - **+** `keepsManualScrollingWhenTheSelectionReturnsToTheSameNode`:
        With Follow selection enabled, scroll away, hide, change selection
        and return to the original node and style before showing. The
        viewport position must not change.
      - **+** `keepsManualScrollingWhenHiddenSelectionChangesAreNotFollowed`:
        With Follow selection off, change to a distant style while
        hidden. On return the selection changes but the viewport stays put.

      Use a real offscreen tabbed pane with a lightweight ancestor to
      exercise tab selection and ancestor visibility. Supply geometry
      explicitly. Count style reads and renderer changes at fixed width,
      not paints. Check rows through the list and its rendered controls.
      Use the event dispatch thread, detach the hierarchy and drain
      callbacks before restoring fixture state, including on failure.

    - **=** `StylesPanelPreviewTest`
      - **=** `reusesOneRowComponentBetweenPaints`: Visible selection,
        node and width changes still invalidate heights immediately
        without replacing the component.
      - **=** `clearsTheLastPreviewWhenTheMapCloses`: Closing the visible
        map still clears the last preview without another paint.
      - **=** `updatesExpandedDetailsAtTheSameWidth`: Editing visible
        details updates both the rendered content and the row height.
    - **=** `StylesPanelAssignmentTest`
      - **=** `followsChangesToThePrimaryNodeOrItsCurrentStyle`: Follow
        changes to either the node or style without moving keyboard focus.
      - **=** `revealsTheCurrentStyleAfterTheViewportIsLaidOut`: Initial
        selection is revealed when the viewport gets a usable size.
      - **=** `preservesManualScrollingOnUnrelatedRefreshes`: An unchanged
        primary selection and subsequent deselection preserve the offset.
      - **=** `preservesScrollPositionWhenFollowSelectionIsDisabled`:
        Changing selection does not scroll to the distant row.
    - **=** `StylesPanelDisplayScaleTest`
      - **=** `scalesStylesTabAndFormatBadge`: At scales 1 and 1.5, check
        row heights, rendered text and clicks on the rendered controls.

    For existing visible-panel tests, send the initial showing notification
    in the two offscreen setup helpers identified in Research. Keep list
    lookup separate from that notification for the visibility tests.
  - **Manual tests:**
    - Repeat the first subtask's live-map retention check before showing
      Styles. Inspect the panel's selection, expansion, assignment sources
      and pending callbacks as well as the component. Empty rows alone
      cannot establish that these references were released.
- **Implementation notes:**
  - **Tradeoffs:** A hidden viewport can reset its scroll position when
    Swing asks the cleared component for row sizes during a resize. The
    panel saves the vertical offset rather than retaining preview data
    to preserve the old geometry. Follow selection takes precedence
    over restoring the offset.
