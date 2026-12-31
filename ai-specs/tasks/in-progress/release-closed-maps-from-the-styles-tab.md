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

- **Status:** backlog
- **Scope:** Defer preview work while the tool panel is closed or another
  tab is selected. Verify that showing the Styles tab refreshes it once
  from the latest map, selection and available width, without replaying
  intermediate changes.
- **Motivation:** Reusing the component prevents accumulation but does not
  avoid repeatedly preparing previews that are not displayed.
- **Constraints:** Build on the renderer fix. Release previous map references
  immediately, even when no map remains. Preserve expansion for surviving
  styles and manual scrolling when Follow selection does not call for a
  scroll. Account for queued updates and a viewport not yet laid out.
