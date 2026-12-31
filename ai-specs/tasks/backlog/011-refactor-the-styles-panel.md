# Task: Refactor the Styles panel

- **Task Identifier:** 2026-12-31-styles-panel
- **Scope:** Extract row rendering, style menus, preview updates and list
  interaction from `StylesPanel` into package-private classes in
  `stylespane`. Leave panel composition, application event handling and
  coordination in `StylesPanel`. Verify each extraction independently.
- **Motivation:** The 1,770-line panel combines drawing, keyboard and mouse
  input, map updates and style actions. Its inner classes can read and
  change panel state without declaring which parts they need.
- **Constraints:** Preserve behavior, public APIs and preferences. Keep one
  component per list, replace the renderer to invalidate row heights and
  clear obsolete map references without waiting for paint. Defer preview
  work while hidden. Preserve Follow selection, scaling, accessibility
  and hit testing. Do not pass the entire panel to an extracted class
  or expose its fields. No Format panel changes.
- **Briefing:** The `freeplane` module's `MModeControllerFactory` installs
  the Styles tab and registers its listeners. The package already contains
  separate classes for style looks, row metrics, layout and painting.
  Keep each extraction usable without the later ones.

## Subtask: Separate style row rendering from the panel

- **Status:** backlog
- **Scope:** Extract `StyleRow`, `StyleRowRenderer` and `StyleRowComponent`.
  Verify rendering, measurement and interaction with the list.
- **Motivation:** The row state reads the whole panel during construction.
  The renderer and component depend on their enclosing panel.
- **Constraints:** Keep formatted content and its cache in the component,
  not in the row state or renderer.
- **Briefing:** Swing asks the renderer for a component both to measure
  cells and to paint them. `StyleList` also configures that component for
  pointer input, tooltips and scrolling. These uses must agree on geometry.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "Styles tab" {
    class StylesPanel
    class StyleList {
      + getToolTipText(event: MouseEvent): String
    }
    class StyleRowRenderer {
      ~ StyleRowRenderer(styleRowComponent: StyleRowComponent)
      + getListCellRendererComponent(\nlist: JList<? extends StyleListItem>,\nvalue: StyleListItem,\nindex: int,\nisSelected: boolean,\ncellHasFocus: boolean\n)\n: Component
    }
    class StyleRow {
      ~ StyleRow(\npanel: StylesPanel,\nitem: StyleListItem,\nindex: int,\nisSelected: boolean\n)
    }
    class StyleRowComponent {
      + getPreferredSize(): Dimension
      # paintComponent(graphics: Graphics)
    }
    class PreviewLayout
    class PreviewSection
    class ScaledStyleIcon
    StylesPanel *-- StyleList : owns
    StyleList --> StyleRowRenderer : replaces
    StyleList *-- StyleRowComponent : reuses
    StyleRowRenderer --> StyleRow : creates
    StylesPanel <-right- StyleRow : reads state
    StyleRowRenderer --> StyleRowComponent : configures
    StyleRowComponent --> PreviewLayout : computes
    StyleRowComponent --> PreviewSection : caches
    StyleRowComponent --> ScaledStyleIcon : scales icons
    StyleList --> PreviewLayout : uses
  }
  @enduml
  ```

  All other types shown are nested in `StylesPanel`. The panel owns both
  the expanded definitions and rendering resources such as icon caches.
  `StyleRowComponent` reads these through the enclosing instance.

  ```plantuml
  @startuml sequence
  participant StyleList
  participant StyleRowRenderer
  participant StyleRow
  participant StyleRowComponent
  StyleList -> StyleRowRenderer : request cell
  alt Tab showing
    StyleRowRenderer -> StyleRow : read panel and list state
    StyleRowRenderer -> StyleRowComponent : configure(styleRow)
  else Tab hidden
    StyleRowRenderer -> StyleRowRenderer : mark panel measurement pending
  end
  StyleRowRenderer --> StyleList : same component
  opt Tooltip over a visible style
    StyleList -> StyleRowComponent : lay out controls and contents
    StyleRowComponent --> StyleList : PreviewLayout with sections
  end
  @enduml
  ```

  Swing can pass `isSelected=false` when measuring the current style.
  The current marker and controls use the list selection instead. Focus
  and hover have their own indices. The list needs the minimized height
  to reveal a preview, but the tooltip needs full section bounds and HTML.

  The existing tests exercise rows through the installed renderer and
  rendered controls without naming the private classes. No change to
  test access is needed. The README and architecture decisions contain
  no Styles row contract. No project glossary or living document list
  was found.
- **Analysis:**
  - Use package-private row classes so that their dependencies are
    explicit without adding public API.
  - Keep preview helpers private and static inside `StyleRowComponent`
    because the list needs layout results, not the cached content.

- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "stylespane" {
    class "<plain>**±**</plain> StylesPanel" as Panel
    class "<plain>**±**</plain> StyleList" as List
    class "<plain>**±**</plain> StyleRowRenderer" as Renderer {
      ~ <plain>**±**</plain> StyleRowRenderer(\nstyleRowComponent: StyleRowComponent,\nstyleRowProvider: StyleRowProvider\n)
      + <plain>**±**</plain> getListCellRendererComponent(\nlist: JList<? extends StyleListItem>,\nvalue: StyleListItem,\nindex: int,\nisSelected: boolean,\ncellHasFocus: boolean\n)\n: Component
    }
    interface "<plain>**+**</plain> StyleRowProvider" as Provider {
      + <plain>**+**</plain> styleRowFor(\nitem: StyleListItem,\nindex: int,\nisSelected: boolean\n)\n: StyleRow
    }
    class "<plain>**±**</plain> StyleRow" as Row {
      ~ <plain>**±**</plain> header: String
      ~ <plain>**±**</plain> isBlank: boolean
      ~ <plain>**±**</plain> style: IStyle
      ~ <plain>**±**</plain> definition: NodeModel
      ~ <plain>**±**</plain> look: StyleLook
      ~ <plain>**±**</plain> isSelected: boolean
      ~ <plain>**±**</plain> isCurrent: boolean
      ~ <plain>**±**</plain> isFocused: boolean
      ~ <plain>**±**</plain> canAssign: boolean
      ~ <plain>**+**</plain> isExpanded: boolean
      ~ <plain>**±**</plain> assignmentSource: StyleAssignmentSource
      ~ <plain>**±**</plain> modifications: int
      ~ <plain>**±**</plain> hovered: Target
      ~ <plain>**±**</plain> StyleRow(\nitem: StyleListItem,\ndefinition: NodeModel,\nlook: StyleLook,\nisSelected: boolean,\nisCurrent: boolean,\nisFocused: boolean,\ncanAssign: boolean,\nisExpanded: boolean,\nassignmentSource: StyleAssignmentSource,\nmodifications: int,\nhovered: Target\n)
    }
    class "<plain>**±**</plain> StyleRowComponent" as Component
    Panel *-- List : owns
    Panel .right.> Provider : supplies callback
    List --> Renderer : installs
    List *-- Component : owns one
    Renderer --> Provider : requests row
    Provider ..> Row : returns
    Renderer --> Component : configures
    Component --> Row : holds styleRow
  }
  @enduml
  ```

  Move the three row classes to their own files. Keep `StyleList` in
  the panel for now. Nest the functional interface `StyleRowProvider`
  in `StyleRowRenderer`. Supply the same panel method reference at
  initial installation and each renderer replacement. It reads current
  state on demand, never a captured map, definition or selection.

  Construct an immutable snapshot with final fields. Derive the heading,
  blank state and style from the item. Resolve the definition and look
  only for a style. Preserve the separate Swing selection flag, current
  style, keyboard focus, assignment source, modification count and hover
  rules. Pass expansion as a boolean for that definition, not the set of
  expanded definitions. No component, controller or panel in `StyleRow`.

  ```plantuml
  @startuml
  set separator none
  package "stylespane" {
    class "<plain>**±**</plain> StyleList" as List {
      + <plain>**±**</plain> getToolTipText(event: MouseEvent): String
    }
    class "<plain>**±**</plain> StyleRowComponent" as Component {
      ~ <plain>**+**</plain> StyleRowComponent(\nlist: JList<StyleListItem>,\nrowMetrics: StyleRowMetrics,\nbadge: StyleModificationMarker,\nmodeController: ModeController,\nmapUrl: Supplier<URL>\n)
      ~ <plain>**±**</plain> configure(styleRow: StyleRow)
      ~ <plain>**±**</plain> clearPreview()
      ~ <plain>**+**</plain> controls(width: int): StyleRowLayout
      ~ <plain>**+**</plain> clippedSectionAt(width: int, inCell: Point): SectionTooltip
      + <plain>**=**</plain> getPreferredSize(): Dimension
      # <plain>**=**</plain> paintComponent(graphics: Graphics)
    }
    class "<plain>**=**</plain> StyleRowLayout" as Controls
    class "<plain>**+**</plain> SectionTooltip" as Tooltip {
      ~ <plain>**+**</plain> bounds: Rectangle
      ~ <plain>**+**</plain> html: String
    }
    class "<plain>**±**</plain> PreviewLayout" as Layout
    class "<plain>**±**</plain> PreviewSection" as Section
    class "<plain>**±**</plain> ScaledStyleIcon" as Icon
    List --> Component : queries geometry
    Component --> Controls : returns controls
    Component --> Tooltip : returns clipped content
    Component *-- Layout : computes
    Component *-- Section : caches
    Component *-- Icon : scales
  }
  @enduml
  ```

  Move `PreviewLayout`, `PreviewSection` and `ScaledStyleIcon` inside
  `StyleRowComponent` as private static classes. Move the row painters,
  rendering dimensions, accelerator and assignment source formatting,
  icons and their caches with them. Use the live list for width, font
  and colors, the mode for text transformation and the current map URL
  for relative links. Share the same row metrics and modification marker
  for painting and hit testing.

  Keep `SectionTooltip` a static, package-private result nested in
  `StyleRowComponent`. Return only cell-relative bounds and full HTML,
  never the editor pane or the cached section. Return null outside a
  clipped section. Keep tooltip priority, positioning and creation in
  `StyleList`. For hover, clicks and scrolling, use the same control
  layout as painting, without formatting expanded content. Use the
  control layout's edge height to reveal just the minimized preview.

  ```plantuml
  @startuml sequence
  participant StyleList
  participant StyleRowRenderer
  participant StylesPanel
  participant StyleRowComponent
  StyleList -> StyleRowRenderer : request cell
  StyleRowRenderer -> StylesPanel : styleRowFor via StyleRowProvider
  alt Tab showing
    StylesPanel --> StyleRowRenderer : fresh StyleRow
    StyleRowRenderer -> StyleRowComponent : configure(styleRow)
  else Tab hidden
    StylesPanel -> StylesPanel : mark measurement pending
    StylesPanel --> StyleRowRenderer : null
  end
  StyleRowRenderer --> StyleList : same component
  opt Visible tooltip outside the controls and badge
    StyleList -> StyleRowComponent : clippedSectionAt(width, inCell)
    StyleRowComponent --> StyleList : SectionTooltip or null
  end
  @enduml
  ```

  When the provider returns null, leave the already cleared component
  untouched. Never bind a renderer to it. Keep the `styleRow` field and
  the expanded preview cache in the component. A new row replaces only
  the snapshot and accessible name. Reuse formatted sections for the
  same definition and width. Clear the cache on hide, map change and
  measurement invalidation.
  Retain the current scheduling and scroll behavior.

  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **=** `StylesPanelPreviewTest`
      - **=** `reusesOneRowComponentBetweenPaints`: Renderer replacements
        invalidate heights without accumulating components.
      - **=** `doesNotCarryStyleDataIntoAHeading`: Reconfiguring the
        same component restores the heading's name, size and pixels.
      - **=** `keepsExpandedDetailsSeparateAcrossRows`: Expanded rows
        keep distinct content and heights without reformatting on repaint.
      - **=** `updatesExpandedDetailsAtTheSameWidth`: Editing details
        invalidates the cached content and changes row height.
      - **=** `clearsTheLastPreviewWhenTheMapCloses`: The last component
        becomes empty and loses its accessible name without another paint.
      - **=** `expandsBelowTheBorderWithoutMovingTheRowControls`:
        Expanded content does not move controls or accept style clicks.
      - **=** `limitsEachSectionUsingTheStylesMinimizedHeight`: Details,
        attributes and notes clip at the correct height; the attribute
        tooltip includes the rows beyond the visible area.
      - **=** `showsFormattedDetailsAndNoteInTheExpandedRow`: Transformed
        text appears in order with no tooltip for unclipped content.
      - **=** `scrollsWideContentInAClippedPreviewSection`: Hover on
        rendered details opens the scrollable tooltip at the pointer.
    - **=** `StylesPanelAssignmentTest`
      - **=** `stylesListExposesTheAccessibleRoleAndNameOfAStyleRow`:
        The list exposes the row's accessible role and style name.
      - **=** `showsAllFourAssignmentSourcesWithoutSelectingOtherRows`:
        Distinct icons and accessible labels leave only the current
        style selected and framed.
      - **=** `hoveringShowsSolidRectangleWithoutTakingKeyboardFocus`:
        Hover changes the frame without changing selection or focus.
      - **=** `revealsHiddenFocusedStyleBeforeAssigning`: Enter reveals
        the focused preview before assigning its style.
    - **=** `StylesPanelVisibilityTest`
      - **=** `refreshesExpandedDetailsOnceWhenTheToolPanelReopens`:
        A hidden renderer request does no formatting or assignment
        lookup. Reopening shows the latest selection and wrapped details.
      - **=** `clearsClosedMapRowsBeforeTheTabReturns`: Neither the list
        nor the shared component displays stale data after closure.
    - **=** `StylesPanelDisplayScaleTest`
      - **=** `scalesStylesTabAndFormatBadge`: At scales 1 and 1.5,
        verify row height, text, frame and clicks on rendered controls.

## Subtask: Separate the style menu and its actions

- **Status:** backlog
- **Scope:** Extract `StyleMenu` for the style row context menu and its
  actions. Verify enablement, action targets and effects for the menu
  row and the selected nodes.
- **Motivation:** Menu construction, copying, selection and template updates
  obscure the panel's responsibility for coordinating the list.
- **Constraints:** Preserve confirmation dialogs, undo behavior and the
  distinction between the menu row and the current style. Keep assignment
  shared with keyboard and mouse actions.

## Subtask: Separate the timing of preview updates

- **Status:** backlog
- **Scope:** Extract `StylePreviewUpdates` to track visibility, pending work
  and obsolete callbacks. Verify when updates run, including tab switches,
  resizes and map closure.
- **Motivation:** The rules for combining updates and rejecting stale work
  span panel events, list sizing and renderer calls.
- **Constraints:** Do not retain events or old maps. Keep cleanup immediate
  and apply only the work still needed when the tab is shown.

## Subtask: Separate Styles list interaction from panel coordination

- **Status:** backlog
- **Scope:** Extract `StyleList` with keyboard navigation, focus, pointer
  interaction, tooltips and row measurement. Verify rendered controls,
  navigation, assignment and scrolling.
- **Motivation:** Input handling is split between the panel and its inner
  list even when the state and geometry belong to one list.
- **Constraints:** Preserve focus and hover independently of selection.
  Keep listener lifetimes tied to their owner. Reuse the row, menu and
  preview update boundaries rather than duplicating their behavior.
