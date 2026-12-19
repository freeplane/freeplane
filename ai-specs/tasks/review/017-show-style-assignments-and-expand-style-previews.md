# Task: Show style assignments and expand style previews

- **Task Identifier:** 2026-12-11-style-previews
- **Scope:** Fix the border preview in the Styles tab. Show clouds, style
  icons and assignment sources. Allow inspection of a style's contents and
  copying from that style without applying it to the selected nodes.
- **Motivation:** The [discussion example][comment] shows a dotted yellow
  border on the map node `One` but a solid green border in its preview.
  The Styles tab also omits information needed to identify and inspect
  styles. Showing all their contents at once would make the panel taller.
- **Constraints:** Preserve each minimized row's existing height, not a
  uniform height across styles. Preserve the edge preview and existing row
  controls.

## Subtask: Match the preview border to the node border
- **Status:** review
- **Scope:** Correct border color and dash in the Styles tab without
  changing map rendering, the edge preview, or row dimensions.
- **Motivation:** The edge of `One` previews correctly but its border does
  not, even though the border uses that edge's color and dash.
- **Scenario:** `One` has a 5 px dotted yellow border. `Two` has a 5 px
  solid blue border independent of its edge. Both previews must preserve
  that distinction.
- **Briefing:** The Styles tab paints its own preview; it does not draw a
  map node view. The two paths read the same style properties but do not
  resolve or paint the border in the same way.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.features.styles.mindmapmode.stylespane" {
    class StyleLookReader {
      + readPreview(\nMapModel map,\nIStyle style,\nNodeModel node\n)\n: StyleLook
    }
    class StyleLook {
      +border: Color
      +borderWidth: float
      +edge: StyleEdge
      + StyleLook(\nColor background,\nColor foreground,\nColor border,\nFont font,\nNodeStyleShape shape,\nStyleEdge edge,\nfloat borderWidth\n)
    }
    class StyleEdge {
      +color: Color
      +dash: Dash
    }
    class StyleLookPainter {
      {static} + paintBackground(\nGraphics2D g,\nStyleLook look,\nint x,\nint y,\nint width,\nint height,\nfloat scale\n)\n: void
    }
    StyleLookReader --> StyleLook : constructs
    StyleLook --> StyleEdge : edge sample
    StyleLookPainter --> StyleLook : paints border
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant StylesPanel
  participant StyleLookReader
  participant EdgeController
  participant NodeStyleController
  participant StyleLookPainter
  StylesPanel -> StyleLookReader : readPreview for the row's style
  StyleLookReader -> EdgeController : getColor / getDash (FOR_PREVIEW)
  StyleLookReader -> NodeStyleController : getBorderColor (FOR_PREVIEW)
  StyleLookReader -> StyleLookReader : prefer border color unless null
  StyleLookReader --> StylesPanel : StyleLook
  StylesPanel -> StyleLookPainter : paintBackground with solid BasicStroke
  @enduml
  ```

  - In the attached `styles-tab-macmarrum.mm`, `One` sets border width to
    `5 px` and `BORDER_COLOR_LIKE_EDGE` to `true`. Its edge is `#ffff00`
    with `DASH="CLOSE_DOTS"`. `One` does not set `BORDER_DASH_LIKE_EDGE`;
    the default style sets it to `true`. Level 1 supplies a separate green
    border color (`#52d273`, alpha 182). `Two` sets both match flags to
    `false` and has its own `#0099ff` border color.
  - **Color:** `StyleLookReader.read` does not consult
    `getBorderColorMatchesEdgeColor`. It substitutes the edge color only
    for a null border color, but `NodeStyleController.getBorderColor`
    already returns a style color or `EdgeController.STANDARD_EDGE_COLOR`.
    An inherited border color therefore wins even when the match flag is
    true. `MainView.updateBorder` and `getBorderColor` honor the flag.
  - **Dash:** The preview reads the edge dash for the edge sample but
    neither resolves an independent border dash nor checks the border
    dash match flag. `StyleLookPainter.paintBackground` always uses
    `new BasicStroke(borderWidth)`, which is solid. On the map,
    `MainView.updateBorder` selects the edge dash or border dash according
    to the flag; `ShapedPainter` paints that pattern. Consequently an
    explicit non-solid border dash is also lost in the preview, even
    when it should not match the edge.
  - **Width:** The preview already consults `getBorderWidthMatchesEdgeWidth`.
    The attachment specifies a 5 px border independent of edge width;
    neither the width setting nor the edge sample explains this defect.
  - Both branches of `StyleLookReader.readPreview` delegate to `read`.
    `StylesPanel` paints the resulting `StyleLook` with
    `UITools.FONT_SCALE_FACTOR`. `UITools.createStroke` already applies
    that factor to dash lengths; the supplied stroke width is already
    scaled. Only the reader and `StyleLookPainterTest` construct
    `StyleLook`.
  - `StylesPanelPreviewTest` uses real style controllers and paints rows
    into an image but does not check the painted border pattern.
    `StyleLookPainterTest` checks solid outlines, fork underlines and
    width limits. `StylesPanelDisplayScaleTest` checks the rendered row
    at display factors 1 and 1.5. Its blue border fixture and the
    preview test's magenta fixture set a separate border color without
    setting the color match flag. Without a configured flag the
    controller defaults to matching the edge color.
  - Evidence: attachment XML, published screenshot and current Java source.
    No interactive reproduction or automated regression run was performed.
  - `README.md` has no Styles tab behavior specification. There is no
    project glossary or living document governing this preview.
- **Analysis:**
  - Show line-as-edge and color-as-edge on the preview border so that it
    matches the map node, including the dotted yellow border of `One`.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.features.styles.mindmapmode.stylespane" {
    class "<plain>**±**</plain> StyleLookReader" as StyleLookReader {
      + <plain>**=**</plain> readPreview(\nMapModel map,\nIStyle style,\nNodeModel node\n)\n: StyleLook
    }
    class "<plain>**±**</plain> StyleLook" as StyleLook {
      + <plain>**=**</plain> border: Color
      + <plain>**+**</plain> borderDash: Dash
      + <plain>**=**</plain> borderWidth: float
      + <plain>**=**</plain> edge: StyleEdge
      + <plain>**±**</plain> StyleLook(\nColor background,\nColor foreground,\nColor border,\nFont font,\nNodeStyleShape shape,\nStyleEdge edge,\nfloat borderWidth,\nDash borderDash\n)
    }
    class "<plain>**=**</plain> StyleEdge" as StyleEdge {
      + <plain>**=**</plain> color: Color
      + <plain>**=**</plain> dash: Dash
    }
    class "<plain>**±**</plain> StyleLookPainter" as StyleLookPainter {
      {static} + <plain>**±**</plain> paintBackground(\nGraphics2D g,\nStyleLook look,\nint x,\nint y,\nint width,\nint height,\nfloat scale\n)\n: void
    }
    StyleLookReader --> StyleLook : constructs
    StyleLook --> StyleEdge : edge sample
    StyleLookPainter --> StyleLook : paints border
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant StylesPanel
  participant StyleLookReader
  participant NodeStyleController
  participant StyleLookPainter
  StylesPanel -> StyleLookReader : readPreview for the row's style
  StyleLookReader -> NodeStyleController : read color and dash match flags (FOR_PREVIEW)
  StyleLookReader -> StyleLookReader : resolve color and dash independently
  StyleLookReader --> StylesPanel : StyleLook
  StylesPanel -> StyleLookPainter : paint border or fork underline
  StyleLookPainter -> StyleLookPainter : One: dotted yellow\nTwo: solid blue
  @enduml
  ```

  - For both preview paths (with or without a selected node), use the
    already resolved edge color when `getBorderColorMatchesEdgeColor`
    is true; otherwise use `getBorderColor`. Independently, use the
    already resolved edge dash when `getBorderDashMatchesEdgeDash` is
    true; otherwise use `getBorderDash`. Read all four with `FOR_PREVIEW`.
  - Use the existing solid stroke for a solid dash. For a non-solid dash,
    use `UITools.createStroke` with the existing painted width, the dash
    pattern, and a miter join. Apply the stroke to the outline or fork
    underline. Keep the existing width calculation, geometry and edge
    sample unchanged. Rendering the preview does not apply the style.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `StylesPanelPreviewTest`
      - **+** `paintsDottedYellowBorderWhenColorAndDashMatchEdge`: paint a
        rectangular Styles tab row with a yellow `CLOSE_DOTS` edge, a
        competing green border color and an inherited dash match flag.
        Assert yellow paint and gaps along the top border, outside the
        edge sample, and no green paint there.
      - **+** `resolvesBorderColorAndDashIndependently`: with no selected
        node, check that a border matching only the edge color keeps its
        own dash, and a border matching only the edge dash keeps its own
        color. Use distinguishable colors and dash patterns.
      - **±** `resolvesEachDrawnShapeBorderAndEdgeProperty`: explicitly
        disable matching the edge color in the magenta border fixture;
        retain the shape, independent color, width and edge assertions.
    - **±** `StyleLookPainterTest`
      - **+** `paintsGapsInDashedForkUnderline`: a fork with a non-solid
        border dash paints both border color and unpainted gaps along
        its underline.
      - **±** `drawsBorderAroundShape`: supply a solid dash to the
        updated `StyleLook` constructor; retain the outline assertion.
      - **±** `forkOnlyUnderlinesWithBorderColor`: supply a solid dash;
        retain the underline and transparent interior assertions.
      - **±** `forkUnderlineFollowsBorderWidth`: supply a solid dash;
        retain the painted width assertions.
      - **±** `limitsPaintedBorderWidth`: supply a solid dash; retain the
        width limits. Supply a solid dash in the shared fixture without
        changing the remaining assertions.
    - **±** `StylesPanelDisplayScaleTest`
      - **±** `scalesStylesTabAndFormatBadge`: make the existing blue
        border explicitly independent of its edge. Retain the current
        assertions. At both display factors, also paint a rectangular
        row with an explicit border dash distinct from its edge dash
        and check that the painted border dash length scales once.
  - **Manual tests:**
    - Open the discussion attachment in Freeplane and compare `One` and
      `Two` in the Styles tab with their borders on the map.

## Subtask: Show assignment-source icons in the Styles tab
- **Status:** review
- **Scope:** Replace the assignment-source text with distinct icons on
  applicable rows. Do not change style assignment or row controls.
- **Motivation:** The selected row alone cannot show all applicable
  styles or distinguish node conditional from map conditional styles.
- **Scenario:** A selected node uses `One` explicitly, `=Blue`
  conditionally and `Level 1` automatically. Each applicable row shows
  its assignment source. If a map conditional rule adds style A and a rule
  on A adds style B, both rows show the map conditional icon. By contrast,
  a node conditional rule applies only to the node that carries it.
  Selecting another node updates the indications without selecting every
  marked row.
- **Glossary:**
  - **Assignment source:** what started the chain that first added the
    style for the selected node.
    - A rule on an intervening style does not start a new source.
  - **Node conditional:** a conditional rule carried by a node and applied
    only to that same node.
    - A rule evaluated on the selected node because a map rule added
      a style is not a node conditional assignment on the selected node.

  ```mermaid
  flowchart LR
    map[Map conditional rule] -->|adds| a[Style A]
    a -->|its rule adds| b[Style B]
    a -->|shows| icon[Map conditional icon]
    b -->|shows| icon
  ```

- **Briefing:** The Styles tab paints Swing list rows. The style order for
  the primary selected node determines assignment; the separate preview
  order determines how a candidate style would look if applied.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.features.styles" {
    class LogicalStyleController {
      + getFirstStyle(node: NodeModel): IStyle
      + getStyles(\nnode: NodeModel,\noption: StyleOption\n)\n: List<IStyle>
      + add(\nnode: NodeModel,\ncurrentValue: Collection<IStyle>,\nstyle: IStyle\n)
    }
    class AutomaticLayoutController
    package "mindmapmode.stylespane" {
      class StylesPanel
      class StyleRowLayout {
        ~style: Rectangle
        ~targetAt(point: Point): Target
      }
    }
    AutomaticLayoutController --> LogicalStyleController : adds applicable level style
    StylesPanel --> LogicalStyleController : reads styles and conditional styles
    StylesPanel --> StyleRowLayout : draws and locates controls
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant StylesPanel
  participant LogicalStyleController
  participant StyleLookReader
  participant StyleRowLayout
  StylesPanel -> LogicalStyleController : getFirstStyle for the primary selected node
  StylesPanel -> StylesPanel : select that row
  StylesPanel -> StyleLookReader : readPreview for each rendered style
  StylesPanel -> StylesPanel : read assignment source only for selected row
  StylesPanel -> StyleRowLayout : targetAt for mouse press
  StyleRowLayout --> StylesPanel : STYLE, ASSIGN_AND_REMOVE or MENU
  @enduml
  ```

  - The current row can show `Explicit` or `Conditional`; the latter does
    not distinguish node and map rules. `getStyles` returns ordered style
    identities, not their sources. `LogicalStyleController.add` expands
    conditional rules on a style node before resuming the outer chain and
    stops at a repeated style. `AutomaticLayoutController` checks whether
    automatic layout applies to leaves before adding a level style.
  - The two existing conditional-style action icons differ: the node
    icon shows a rounded node with a gear; the map icon shows a page
    with a gear. They already use the configured accent color.
  - Conditional rules can belong to a style node, not only to the
    selected map node or its map. `getConditionalMapStyles` includes
    styles added recursively by styles in a matching map rule;
    `getConditionalNodeStyles` includes styles added recursively by
    the explicitly assigned style, but removes that explicit style.
  - `getStyles` caches actual styles for one node. Preview reads use a
    separate order. The panel repaints on selection and style changes.
    `StylesPanelAssignmentTest` checks the current row's accessible name
    and selection rectangle; it does not check icons on other rows.
    The root README does not specify Styles tab behavior; there is no
    project glossary or relevant ADR.
- **Analysis:**
  - Use four distinct assignment-source icons instead of words: explicit,
    node conditional, map conditional and automatic level. Show at most
    one per style row, for the first source that adds it in Freeplane's
    style order, because a repeated style has no additional effect. Show
    none if none of these sources assigns the style. Keep the indication
    visible when minimized; marking an applicable row does not select it.
  - Keep the source that started the chain for styles added recursively.
    Use node conditional only when the chain starts with a rule that
    applies only to the node carrying it.
  - Use a star for explicit assignment. Use a question mark inside a
    rounded rectangle or oval for node
    conditional and a question mark without an outline for map conditional.
    Use bars for automatic level.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.features.styles" {
    enum "<plain>**+**</plain> StyleAssignmentSource" as Source {
      <plain>**+**</plain> EXPLICIT
      <plain>**+**</plain> NODE_CONDITIONAL
      <plain>**+**</plain> MAP_CONDITIONAL
      <plain>**+**</plain> AUTOMATIC_LEVEL
    }
    class "<plain>**±**</plain> LogicalStyleController" as LSC {
      + <plain>**=**</plain> getFirstStyle(node: NodeModel): IStyle
      + <plain>**±**</plain> getStyles(\nnode: NodeModel,\noption: StyleOption\n)\n: List<IStyle>
      + <plain>**+**</plain> getAssignmentSources(\nnode: NodeModel\n)\n: Map<IStyle, StyleAssignmentSource>
      + <plain>**±**</plain> add(\nnode: NodeModel,\ncurrentValue: Collection<IStyle>,\nstyle: IStyle,\nsource: StyleAssignmentSource\n)
    }
    class "<plain>**±**</plain> AutomaticLayoutController" as Auto
    package "mindmapmode.stylespane" {
      class "<plain>**±**</plain> StylesPanel" as Panel
      class "<plain>**=**</plain> StyleRowLayout" as Layout {
        ~ <plain>**=**</plain> style: Rectangle
        ~ <plain>**=**</plain> targetAt(point: Point): Target
      }
    }
    Auto --> LSC : supplies automatic level source
    LSC --> Source : records first addition
    Panel --> LSC : reads actual assignments
    Panel --> Layout : keeps row and click bounds
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant StylesPanel
  participant LogicalStyleController
  participant AutomaticLayoutController
  StylesPanel -> LogicalStyleController : actual assignments for primary selected node
  alt actual style order not cached for node
    LogicalStyleController -> LogicalStyleController : explicit, then node conditional, then map conditional
    LogicalStyleController -> LogicalStyleController : map rule adds A; A adds B with same source
    LogicalStyleController -> AutomaticLayoutController : evaluate existing automatic level handler
    AutomaticLayoutController --> LogicalStyleController : add applicable level style, if any
    LogicalStyleController -> LogicalStyleController : add default; keep first source for each style
  end
  LogicalStyleController --> StylesPanel : style to first assignment source
  StylesPanel -> StylesPanel : paint icon on each applicable row; select only first style
  @enduml
  ```

  - Carry the originating source through recursive style additions.
    Record it on the first successful addition only. A map conditional
    chain stays map conditional through every nested rule. Start a node
    conditional chain only from the selected node's own conditional
    rules. Do not infer the source from membership in
    `getConditionalNodeStyles`: it includes styles reached through the
    explicit style as well. A fallback to the default style is not one
    of the four sources. If an earlier source actually assigns the
    default style, show that source instead. The synthetic node and
    selection styles are not assignment sources.
  - Record sources in the same traversal and cache as the actual style
    order. Pass the source from each existing handler into the existing
    recursive add operation; record only additions to the actual order,
    never to a candidate preview. Keep the existing handler order, cycle
    termination and cache invalidation. Return a read-only source map;
    do not evaluate rules per painted row. No map format change.
  - Use the primary selected map node, not the union of selected nodes.
    Refresh the icons on selection and style changes. With no selected
    node, paint no assignment-source icons. Selection and the current
    style rectangle continue to follow the first style only.
  - Paint a five-point star for explicit assignment and the same
    question mark for both conditional sources. Enclose the question mark
    in a rounded rectangle for node conditional only. Paint three
    horizontal bars of decreasing width for automatic level. The four
    sources are data identities, not four assignment algorithms. Map them
    to `styleAssignmentExplicit.svg`, `styleAssignmentNodeConditional.svg`,
    `styleAssignmentMapConditional.svg` and `styleAssignmentLevel.svg` in
    the editor's `images` directory. Load at display size with the existing
    SVG icon factory. Do not change the conditional-style action icons.
  - Put the icon at the right of the preview where the source text was.
    Reserve its width before clipping the style name. Center the icon
    vertically inside the painted border and left of the local modification
    marker, allowing for the shape inset. Fit the whole icon to the
    available interior, up to 14 scaled pixels; do not enlarge the row.
    Keep the existing height calculation, including its text-height
    allowance for the current row. Do not add that allowance to newly
    marked rows. Painting an icon changes no click target.
  - Replace the painted source text, not the accessible source name.
    Expose the specific source in the row's accessible name. The icon is
    an indication, not a new button. Keep the existing assignment click,
    keyboard bindings, row menu and local modification marker. Reuse
    `styles_panel.current_style_explicit`, `actual_node_styles`,
    `actual_map_styles` and `automatic_layout` for the accessible names.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `StylesPanelAssignmentTest`
      - **±** `showsPrimaryNodeBecomingExplicitWithoutMovingCurrentMarker`:
        check the map conditional icon and accessible name before clicking
        the preview, and the explicit icon and accessible name afterwards.
        Retain the current marker, selection and multi-node assertions.
      - **+** `showsAllFourAssignmentSourcesWithoutSelectingOtherRows`:
        render four distinct applicable styles, one per source,
        plus an unassigned row. Check the four icon images on their
        respective rows: the explicit star, the outlined and unoutlined
        question marks, and the level bars. Check that the unassigned row has no
        icon and only the first style has the selection rectangle.
      - **+** `keepsMapConditionalIconForStylesAddedByAMapConditionalStyle`:
        a map rule adds A and a rule on A adds B. Both rendered rows show
        the map conditional icon, not the node conditional icon.
      - **+** `showsNodeConditionalIconOnlyOnTheCarryingNodesAssignments`:
        give one node a matching conditional rule. Select it, then a
        sibling without the rule. The style row shows the node conditional
        icon only for the first node; neither selection applies the style.
      - **+** `refreshesAssignmentSourcesWhenThePrimaryNodeChanges`:
        switch to a node with different assignments, then clear the
        selection. Check that icons from the previous node disappear.
      - **+** `keepsFirstAssignmentSourceWhenLaterRulesAddTheSameStyle`:
        exercise explicit before node conditional, node conditional before
        map conditional, and map conditional before automatic level. Check
        that each repeated style shows only its first source's icon.
      - **+** `showsNoSourceForDefaultFallbackOrInactiveLevelStyle`:
        with automatic layout excluding leaves, select a leaf with no
        assignment. Its default row is selected but has no icon; the level
        row is unmarked. Explicitly assigning the default shows the star.
    - **±** `StylesPanelDisplayScaleTest`
      - **±** `scalesStylesTabAndFormatBadge`: at factors 1 and 1.5 check
        the whole star on a narrow row with a thick border and a local
        modification marker. Check that it clears both, row heights match
        the previous rules, and clicks still reach the rendered controls.
    - **=** `LogicalStyleControllerPreviewTest`
      - **=** `usesThePreviewOrderOnlyForPreviewReadsOfTheSelectedNode`:
        retain separation of actual and candidate styles.
- **Implementation notes:**
  - **Interpretations:**
    - If no icon fits inside the border and clear of the local
      modification marker, the accessible name still exposes the source.
  - **Tradeoffs:**
    - The panel retains the primary node's assignment sources between
      refreshes. Reading a row preview can cache an ancestor's actual
      style order instead, so reading the controller for each row could
      repeat conditional rule evaluation.

## Subtask: Expand style previews to inspect their contents
- **Status:** review
- **Scope:** Show clouds and the style's own icons in the Styles tab.
  Expand a style row to inspect hidden icons, details, attributes and note.
  Scroll the expanded row into view.
- **Motivation:** Inspecting a style should not require applying it or
  making every style row taller.
- **Scenario:** `One` shows its own `1` icon. While `One` remains applied,
  clicking the expansion mark between the edge sample and style border
  of `WithDetailsAttributesNote` reveals what could be copied to the
  node. If the expanded row extends below the viewport, the Styles tab
  scrolls to show the whole row. If the row is taller than the viewport,
  its top aligns with the top of the viewport. In a narrow tab, a
  minimized row may show only two of five icons before the name. The
  expanded row keeps those two in place and shows the other three below
  the border. Selecting another node does not change which rows are
  expanded.
- **Glossary:**
  - **Minimized row:** the existing single-line style preview. Its own
    height, not a common list height, is the basis for section limits.
  - **Expanded row:** the same preview with the remaining style icons
    and available contents below it. Expansion is not style assignment.

  ```mermaid
  flowchart LR
    m[Minimized row] -->|expand| e[Expanded row]
    e -->|minimize| m
    e -->|reveals| i[Remaining style icons]
    e -->|reveals| c[Details, attributes and note]
  ```

- **Constraints:** Expansion changes the row and can scroll the Styles
  tab. It does not change the selected map nodes or their styles.
- **Briefing:** The Styles tab is a variable-height Swing list in a
  scroll pane. A single renderer paints its rows; the list handles clicks
  and tooltips. A row previews appearance on the primary selected node,
  but the contents being inspected belong to the style node itself.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.features.styles.mindmapmode.stylespane" {
    class StylesPanel
    class "StylesPanel.StyleRow" as Row {
      + getPreferredSize(): Dimension
    }
    class StyleLookReader {
      + readPreview(\nmap: MapModel,\nstyle: IStyle,\nnode: NodeModel\n)\n: StyleLook
    }
    class StyleLook {
      + background: Color
      + shape: NodeStyleShape
      + edge: StyleEdge
    }
    class StyleRowLayout {
      ~ edge: Rectangle
      ~ style: Rectangle
      ~ targetAt(point: Point): Target
    }
    StylesPanel *-- Row
    Row --> StyleLookReader : reads candidate appearance
    StyleLookReader --> StyleLook : resolves colors, shape and edge
    Row --> StyleRowLayout : places painted controls
    StylesPanel --> StyleRowLayout : locates clicks
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant "StylesPanel.StyleRow" as Row
  participant StyleLookReader
  participant StyleRowLayout
  participant StylesPanel
  participant MLogicalStyleController
  Row -> StyleLookReader : read preview for row style and selected node
  StyleLookReader --> Row : StyleLook
  Row -> StyleRowLayout : lay out at full cell height
  Row -> Row : paint edge, border, name and controls
  StylesPanel -> StyleRowLayout : locate mouse press within cell
  StyleRowLayout --> StylesPanel : STYLE for name or edge
  StylesPanel -> MLogicalStyleController : assign row style to selected nodes
  @enduml
  ```

  - `StyleLookReader` already blends the cloud color into the preview
    background; `StyleLook` does not carry the cloud shape. The map uses
    `FoldingMark.SHORTENED` for the minimized-node mark. The list tracks
    viewport width, suppresses horizontal scrolling and has no expansion
    state. The scroll pane adds its vertical scrollbar as needed.
    Pressing the style name or edge sample assigns the style; Enter
    assigns the focused style.
  - `StyleRowLayout` places the edge, border, name and existing controls
    using one cell height. `StyleRow` paints the edge and border from
    those bounds. Increasing only the cell height would also stretch
    the edge preview and move the controls.
  - A style node's `getIcons()` returns its own icons in order.
    `IconController.getIcons(node, option)` collects icons across styles
    and does not isolate the icons belonging to the previewed style.
  - Map node tooltips do not reduce details and notes to plain text.
    `TextController` and `NoteController` transform the stored contents
    and pass the result to `HtmlUtils.objectToHtml`. It preserves HTML,
    converts plain text, and handles icons and rendered images. Whether
    the map shows those tooltips also depends on whether the node is
    minimized or its details or note are hidden.
    `AttributeController` builds a tooltip table from names and transformed
    values; `FreeplaneTooltip` displays node tooltip HTML. The Styles tab
    instead needs a tooltip when its own section is clipped.
  - `CloudView` uses a map `NodeView`, its zoom and subtree coordinates.
    A list cell has none of these. `StylesPanelPreviewTest` already
    verifies background blending, not the exposed cloud outline.
  - The root README links to external documentation but does not describe
    the Styles tab. No project glossary or relevant ADR was found.
- **Analysis:**
  - Draw the cloud behind and around the style in both states. Expose a
    narrow band on the left, top and bottom and more of the outline on the
    right so that both color and shape are visible. Use existing vertical
    padding, keep the left edge visible, and do not increase row height for
    the cloud. The outline must distinguish `ARC`, `STAR`, `RECT` and
    `ROUND_RECT`, not just show a strip of color.
  - Show the style's own icons before its name in both states, separately
    from the assignment-source icon. When space is insufficient, divide
    the width remaining for icons and name in proportion to their full
    widths. Draw whole icons, give unused icon width back to the name,
    and shorten the name with an ellipsis. Preserve at least one icon and
    the start of the name when both fit.
  - On expansion, keep the visible icons before the name. Show only the
    remaining icons below the border, in order, wrapping before details,
    attributes and note. This reveals the full set without duplication.
  - Show the minimized-node mark only when expansion reveals content:
    details, attributes, a note, or style icons that do not fit in the
    minimized row. Point it down when minimized and up in the same place
    when expanded. Omit it in either state if there is nothing to reveal.
  - Put the expansion mark between the edge sample and the style border
    so that it is separate from both assignment click targets. Clicking
    the mark expands or minimizes only the preview, without assigning
    its style. Selecting a map node does neither automatically.
  - Scroll to the whole expanded row, not only its note, so the preview
    and contents can be inspected together. When it cannot all fit, show
    the row from the top.
  - Remember explicit expansion across width changes. If widening an
    icons-only row makes every icon fit, hide the mark. If narrowing it
    hides icons again, show the full set and the upward mark without
    another click.
  - Put **Minimize other styles when expanding a style** in Preferences →
    Appearance beside **Format panel size**, not in the Styles menu.
    Enable it by default. When disabled, leave other expanded styles open
    for comparison.
  - Show which of details, attributes and note are present with their
    corresponding icons in the expanded row. Show their actual contents:
    details text, attribute names and values, and note text, not just icons.
  - Put details, attributes and note below the preview border in the
    same row so that expansion leaves the border, edge sample and row
    controls at their minimized height and position.
  - Cap each of those three sections independently at six times that
    style's minimized row height. Short content uses only the space it
    needs. Show complete attribute rows only. For each clipped section,
    make its full contents available in a node-style tooltip; unclipped
    sections do not need that tooltip.
  - Preserve details and note formatting in both the expanded row and
    the tooltip so that formatting is visible even when the section fits.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.features.styles.mindmapmode.stylespane" {
    class "<plain>**±**</plain> StylesPanel" as Panel
    class "<plain>**±**</plain> StylesPanel.StyleList" as List {
      + <plain>**±**</plain> getToolTipText(event: MouseEvent): String
      + <plain>**+**</plain> createToolTip(): JToolTip
    }
    class "<plain>**±**</plain> StylesPanel.StyleRow" as Row {
      + <plain>**±**</plain> getPreferredSize(): Dimension
    }
    class "<plain>**±**</plain> StyleRowLayout" as Layout {
      ~ <plain>**+**</plain> expansionMark: Rectangle
      ~ <plain>**±**</plain> targetAt(point: Point): Target
    }
    enum "<plain>**±**</plain> StyleRowLayout.Target" as Target {
      <plain>**+**</plain> EXPANSION_MARK
    }
    class "<plain>**±**</plain> StyleLookReader" as Reader {
      + <plain>**±**</plain> readPreview(\nmap: MapModel,\nstyle: IStyle,\nnode: NodeModel\n)\n: StyleLook
    }
    class "<plain>**±**</plain> StyleLook" as Look {
      + <plain>**+**</plain> cloudColor: Color
      + <plain>**+**</plain> cloudShape: CloudShape
    }
    class "<plain>**±**</plain> StyleLookPainter" as Painter {
      {static} ~ <plain>**+**</plain> paintCloud(\ng: Graphics2D,\nlook: StyleLook,\nbounds: Rectangle\n)\n: void
    }
    Panel *-- List
    Panel *-- Row
    List --> Layout : hover and click bounds
    Row --> Layout : measure and paint
    Layout --> Target
    Row --> Reader : preview appearance
    Reader --> Look
    Row --> Painter
    Painter --> Look
  }
  @enduml
  ```

  ```plantuml
  @startuml
  actor User
  participant StylesPanel
  participant StyleRowLayout
  participant "Styles tab viewport" as Viewport
  User -> StylesPanel : click expansion mark between edge sample and style border
  StylesPanel -> StyleRowLayout : locate press within row
  StyleRowLayout --> StylesPanel : expansion mark
  StylesPanel -> StylesPanel : remember expanded row; apply preference to other rows
  StylesPanel -> StyleRowLayout : measure at viewport width and minimized height
  StyleRowLayout --> StylesPanel : unchanged preview; remaining icons and sections below
  StylesPanel -> StylesPanel : remeasure rows and lay out the scroll pane
  StylesPanel -> Viewport : reveal expanded row from its final bounds
  Viewport --> User : whole row if it fits; top of row otherwise
  StylesPanel --> User : leave the applied style unchanged
  User -> StylesPanel : hover clipped section
  StylesPanel --> User : full formatted section in node-style tooltip
  @enduml
  ```

  - Resolve the cloud together with the existing preview background: use
    the candidate cloud with a selected node, the style node's cloud
    without one. Ancestor clouds contribute to background blending, not
    additional outlines. Paint a scaled preview of its outline behind
    the node, narrow on the left, top and bottom. On the right, reserve
    20 scaled pixels, capped at half the preview width measured before
    reserving the expansion mark. Use arcs for `ARC`, points for `STAR`,
    and square or rounded corners for `RECT` or `ROUND_RECT`;
    paint no outline without a cloud. Paint the edge sample over the
    cloud. Leave map painting unchanged.
  - Use the row style node's own icons in stored order, not icons from
    the selected node. Fit whole icons within the existing preview
    height. Reserve the existing controls, assignment-source icon, local
    modification marker and any expansion mark before laying out name
    and icons. Divide the remaining width in proportion to the full name
    and icon widths. Fit an ordered prefix of whole icons, give its unused
    width to the name and ellipsize the name if necessary. Keep one icon
    and the start of the name whenever both fit.
  - Determine whether expansion would reveal content using the minimized
    layout at the current width. First measure without reserving room for
    a mark: the mark must not itself hide the icon that would justify it.
    If there is no content to reveal, paint no triangle and provide no
    expansion click target, and reserve no space for it. Otherwise put
    the downward (minimized) or upward (expanded) triangle immediately
    after the edge sample and before the style border, outside the cloud
    and style border. Reserve 12 scaled pixels for the mark and a
    4-scaled-pixel gap before the border from the available preview
    width. At narrower widths, use only the preview width left after
    reserving the cloud band. Do not overlap the edge sample or controls.
    Keep the edge sample and right-side controls in place. Remeasure the
    name and icons with the remaining width. Use the same bounds to
    paint and hit-test the triangle in both states. Keep clicks on the
    style name and edge sample as assignment clicks. Keep explicit
    expansion state in the panel, keyed by the style definition, not
    the list index or selected node. Do not write expansion state to
    a style or map. A resize remeasures the row; it neither changes
    that state nor minimizes other rows.
  - Lay out the preview border, edge sample and existing row controls
    using the style's minimized row height, not the expanded cell height.
    Keep the same icons before the name. Starting at the first icon that
    did not fit, lay out the remaining icons below the border, wrapping
    whole icons in their original order. Put details, attributes and note
    after the last icon line. The area below the border is part of the
    same list row but is not a style assignment click target.
  - For details and note, transform the content on the row's style node
    as the corresponding node tooltip does. Convert the result with
    `HtmlUtils.objectToHtml`. Use the same formatted content for the row
    and its tooltip: clip the rendered section, not the HTML string.
    Decide whether to show the tooltip from clipping in the Styles tab,
    independently of whether that content is hidden on the map.
  - Show a presence icon next to each nonempty section. Read attribute
    names and values from the style node's `NodeAttributeTableModel` in
    table order; display the values as the attribute tooltip does. Measure
    each section at the available width. Cap each at six times the row's
    minimized height, without padding short sections to the limit. End
    the attributes section at the last complete row that fits. For any
    clipped section, return just its full HTML in a `FreeplaneTooltip`
    using the map URL as base; preserve existing control tooltips.
  - Use the same width-dependent layout for cell height, paint, hover and
    click bounds. Recompute on viewport width and style changes; refresh
    all affected cell heights after toggling. After an explicit expansion,
    use the expanded row's bounds after layout at the resulting viewport
    width, including any scrollbar or other rows minimized by the
    preference. Request vertical scrolling of the row from its top for
    at most the viewport height. Leave the viewport position unchanged if
    that area is already visible. Do not request this scroll on minimize,
    selection changes or resize alone. Do not select or apply a style on
    expansion, change keyboard assignments or modify the map.
  - Add the boolean `minimizeOtherStylesWhenExpanding` immediately after
    `styleEditorPanelSize` in `preferences.xml`, with default `true` in
    `freeplane.properties` and the agreed English preference label. On
    explicit expansion, minimize the other rows only if the preference is
    enabled. Its English key is `OptionPanel.minimizeOtherStylesWhenExpanding`.
    Do not add a Styles menu entry.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `StylesPanelPreviewTest`
      - **+** `showsEachCloudOutlineWithoutHidingTheEdge`: paint `ARC`,
        `STAR`, `RECT`, `ROUND_RECT` and a style without a cloud in both
        states. Check the 20-scaled-pixel right band at a width that
        accommodates it, the outline of each shape, the exposed color
        on the other three sides, unchanged minimized heights and
        a visible edge sample. Cover selected-node and no-selection reads.
      - **+** `sharesPreviewWidthBetweenStyleIconsAndName`: use different
        icon widths and a long name. Check all icons when space permits,
        proportional allocation when it does not, return of unused width
        to the ellipsized name, and a whole icon plus the start of the
        name when both fit. Distinguish the style icons from local icons
        on the selected node and from the assignment-source icon.
      - **+** `showsTheExpansionMarkOnlyWhenExpansionRevealsContent`:
        give a style no details, attributes or note. At a width where its
        own icons just fit without a mark, verify that it has no mark,
        no expansion target and no gap reserved for the mark. Narrow
        the row until an icon is hidden; check
        that the downward mark appears. Widen it again and verify that
        the mark disappears.
      - **+** `wrapsOnlyTheRemainingStyleIconsBelowTheBorder`: give a
        style five distinguishable icons and details. Size the row so
        that two icons fit before the name. Expand it: the first two and
        the name stay in place; the last three appear once each, in order,
        below the border and before details. Also exercise a width and
        icon count that require more than one line below the border.
      - **+** `remembersExpansionWhenAllStyleIconsTemporarilyFit`: expand
        a narrow icons-only row. Widen it until all icons fit on the
        minimized row and check that there is no mark or expansion target.
        Narrow it again without clicking; check that all icons remain
        visible and the upward mark returns.
      - **+** `togglesThePreviewWithoutAssigningTheStyle`: click the
        downward mark on an unassigned style with content. Check that it
        is between the painted edge sample and the style border, and
        that the contents appear and an upward mark replaces it at the
        same spot.
        Click again to minimize. Neither click changes the assigned style.
      - **+** `scrollsTheExpandedRowFullyIntoView`: with a laid-out Styles
        tab scroll pane, click the painted mark on a row near the bottom
        of the viewport. The row fits when expanded but extends below the
        initial viewport. Check that the viewport contains the whole row
        using its final bounds and that the applied style does not change.
      - **+** `alignsATallExpandedRowWithTheTopOfTheViewport`: click the
        painted mark on a row that expands beyond the viewport height.
        Start with an expanded row above it and enable the preference to
        minimize other rows. Check that the new expanded row's top, after
        the earlier row minimizes, aligns with the top of the viewport.
      - **+** `keepsTheViewportPositionWhenTheExpandedRowIsAlreadyVisible`:
        start at a nonzero scroll position where a row will fit without
        moving the viewport. Click its painted mark and check that the
        whole expanded row is visible and the scroll position is unchanged.
      - **+** `minimizesOtherStylesWhenExpandingUnlessDisabled`: expand
        two styles in succession with the default preference; only the
        second stays expanded. Disable the preference and expand the first
        again; both stay expanded and the assigned style does not change.
      - **+** `keepsTheExpandedStyleWhenSelectingAnotherNode`: select a
        node with a different assignment. Verify that only the current
        style and assignment indications follow it; the previously
        expanded row still shows its style node's contents.
      - **+** `limitsEachSectionUsingTheStylesMinimizedHeight`: use styles
        with different font heights, long contents and short contents.
        Check independent six-height limits, no blank space added to
        short sections, correct presence icons, and omission of absent
        sections. Check that the last visible attribute row is complete
        and its tooltip includes all names and values in order.
      - **+** `expandsBelowTheBorderWithoutMovingTheRowControls`: compare
        the preview before and after expanding a style with details,
        attributes and a note. Verify that the cell grows below the
        border. The border, edge sample and existing row controls keep
        their size and position within the row. Clicking the contents
        below the border does not assign the style.
      - **+** `showsFormattedDetailsAndNoteInTheExpandedRow`: expand a
        style with short formatted details and a formatted note. Check
        their formatting in the painted row; neither needs a tooltip.
      - **+** `showsTheFullFormattedSectionWhenTheRowClipsIt`: for both
        details and note, check that the row shows formatted content up
        to its height limit and hovering the clipped section exposes its
        formatted ending, which is not visible in the row.
    - **±** `StylesPanelDisplayScaleTest`
      - **±** `scalesStylesTabAndFormatBadge`: at 1× and 1.5×, click the
        painted triangle to expand and minimize a narrow row. Check that
        the whole assignment-source icon, local modification marker and
        edge sample remain separate. Verify that clicks on the edge
        sample and style name still assign the style.
  - **Manual tests:**
    - Compare the four cloud outlines at the narrow tab width: the right
      band should let a reader distinguish the shapes, not just colors.
- **Implementation notes:**
  - **Tradeoffs:**
    - Lay out the viewport again when the scrollbar changes the list
      width, so Swing does not limit the scroll using a list height
      measured at the previous width.
    - Keep the edge sample clickable when a narrow row leaves room for
      the expansion mark but not the border, since the mark itself
      does not assign the style.
    - Read list selection during measurement because Swing passes
      `isSelected=false` when it measures cells. Otherwise space used
      by the local modification marker can change which icons wrap
      after the cell height has already been calculated. Keep the
      text-height allowance tied to the renderer's `isSelected`
      argument so it does not change the displayed row height.
    - Use `NodeTooltipManager` so clipped sections can be scrolled in
      the tooltip. Exempt the Styles tab from the map tooltip visibility
      preference.

## Subtask: Copy from a style using its row menu
- **Status:** review
- **Scope:** Copy attributes or extensions from the row's style to the
  selected map nodes using the existing style row menu.
- **Motivation:** Copy a style's contents without applying or expanding
  that style first.
- **Scenario:** Two selected nodes have different styles. Open the row
  menu of a third, minimized style. **Copy attributes from style node**
  appends its attributes to both nodes. **Copy extensions from style node**
  also copies its details and note when present. The selection, explicit
  style assignments, and preview expansion state do not change.
- **Briefing:** The `freeplane` module builds the Swing popup in
  `StylesPanel`. `MAttributeController` and `MLogicalStyleController`
  provide the copy operations used by the Edit menu.
- **Research:**

  ```plantuml
  @startuml
  actor User
  participant StylesPanel
  participant AddStyleAttributes
  participant CopyStyleExtensionsAction
  participant LogicalStyleController
  participant MapStyleModel
  participant MAttributeController
  participant MLogicalStyleController
  alt Style row menu
    User -> StylesPanel : Open the menu on a style row
    StylesPanel --> User : Row menu without copy items
  else Edit menu
    alt Attributes from style
      User -> AddStyleAttributes : Choose menu item
      loop Each selected map node
        AddStyleAttributes -> LogicalStyleController : getFirstStyle(node)
        LogicalStyleController --> AddStyleAttributes : Node's first style
        AddStyleAttributes -> MapStyleModel : getStyleNode(first style)
        MapStyleModel --> AddStyleAttributes : Style node or null
        opt Style node exists
          AddStyleAttributes -> MAttributeController : copyAttributesToNode(style node, node)
        end
      end
    else Copy extensions from style node
      User -> CopyStyleExtensionsAction : Choose menu item
      loop Each selected map node
        CopyStyleExtensionsAction -> MLogicalStyleController : getFirstStyle(node)
        MLogicalStyleController --> CopyStyleExtensionsAction : Node's first style
        CopyStyleExtensionsAction -> MLogicalStyleController : copyStyleExtensions(first style, node)
      end
    end
  end
  @enduml
  ```

  - `AddStyleAttributes` checks for a style node, not for attribute rows.
    `copyStyleExtensions` uses the destination's map to resolve the style
    node and reuses `copyAttributesToNode`. The copy methods already use
    the attribute, details, and note edit paths.
  - `MapStyleModel.getStyleNode` looks up the requested style;
    `getStyleNodeSafe` can return the default style instead.
  - `Resources_en.properties` and the editor translations already provide
    `AddStyleAttributes.text` and `CopyStyleExtensionsAction.text`.
    `Resources_ja.properties` also has an `AddStyleAttributes.tooltip`
    that describes copying from the style applied to each selected node.
  - `StylesPanelSelectionTest` and `StylesPanelStyleUpdateTest` exercise
    actual menu items using `StylesPanelTestSupport.menuItem`.
    `StyleAssignmentTestFixture` supplies real map nodes and multi-selection.
  - The root `README.md` links to external docs but does not specify Styles
    tab behavior. No project glossary or relevant ADR applies.
- **Analysis:**
  - Copy from the row's style, not from each destination node's first
    style, so that copying does not require applying the row's style.
    The existing Edit menu actions continue to use each node's first style.
  - Give the row menu its own **Copy attributes from style node** label
    so that the item says what it copies and where it copies from. Keep
    **Attributes from style** in the Edit menu and reuse the translated
    **Copy extensions from style node** label in the row menu.
  - Do not bind the Edit menu actions or reuse the attribute tooltip in
    the row menu because they refer to the destination node's first style.
- **Design:**

  ```plantuml
  @startuml
  actor User
  participant StylesPanel
  participant MapController
  participant MapStyleModel
  participant MAttributeController
  participant MLogicalStyleController
  User -> StylesPanel : Open the menu on a style row
  StylesPanel --> User : Show the two copy items for that row
  User -> StylesPanel : Choose a copy item
  StylesPanel -> MapController : getSelectedNodes()
  MapController --> StylesPanel : Selected map nodes
  StylesPanel -> MapStyleModel : getStyleNode(row style)
  MapStyleModel --> StylesPanel : Row's style node or null
  opt Selected nodes and row's style node exist
    loop Each map node selected when the item was chosen
      alt Copy attributes from style node
        StylesPanel -> MAttributeController : copyAttributesToNode(row's style node, node)
      else Copy extensions from style node
        StylesPanel -> MLogicalStyleController : copyStyleExtensions(row style, node)
        MLogicalStyleController -> MAttributeController : copyAttributesToNode(row's style node, node)
      end
    end
  end
  @enduml
  ```

  - In `StylesPanel.createStyleMenu`, add the items after the two style
    selection items and before the template update item. Keep both ways
    to open the existing row menu: the row menu button and the context
    click. Keep the existing items and their relative order.
  - Add `styles_panel.copy_attributes_from_style_node` with the exact
    English value `Copy attributes from style node` in the viewer's
    `Resources_en.properties`. Use it for the row menu item only. Leave
    `AddStyleAttributes.text` unchanged in the Edit menu and still use
    `CopyStyleExtensionsAction.text` for the other row menu item. Leave
    existing translations unchanged. Do not register a new action or bind
    a shortcut. Keep the existing Edit menu registrations.
  - Disable both items when no map nodes are selected or the row's style
    node cannot be resolved in the current map. At activation, take a
    snapshot of the current selection and check the exact style again.
    If either is missing, do nothing; never substitute the default style.
    A style node with no copyable contents can be used and makes no edit.
  - Append attributes in source order using the existing attribute
    registry and edit rules. The attributes-only item leaves details and
    note untouched. The extensions item passes non-null source details
    and note text to the existing setters; null source text leaves the
    corresponding destination field untouched. Do not copy icons, core
    text, formatting, or style assignments. Use the existing undoable edit
    paths; do not write to the source style or to unselected map nodes.
    Do not change the selection, expand, or minimize a row. The copied
    contents can still affect which conditional styles match a node.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `StylesPanelCopyTest`
      - **+** `appendsAttributesFromTheRowStyleToAllSelectedNodes`:
        Check that the row menu item reads
        `styles_panel.copy_attributes_from_style_node` and its English text
        is **Copy attributes from style node**. Click the item. Verify
        that the row's attributes follow existing attributes
        in both selected nodes, even when their first styles differ from the
        row's style and from each other. Details, note, explicit style
        assignments, selection, the source style, and an unselected node
        stay unchanged.
      - **+** `copiesExtensionsWithoutApplyingOrExpandingTheRowStyle`:
        Click the item with the existing translated label on a minimized
        row. Verify appended attributes and replaced details and note on
        both selected nodes, preserving the source text's HTML. Core text,
        icons, formatting, explicit style assignments, selection, the
        source style, and the minimized row height stay unchanged. An
        unselected node receives no attributes, details, or note.
      - **+** `leavesDestinationDetailsAndNoteWhenAbsentFromTheStyle`:
        Copy extensions from a style with neither details nor note. Verify
        that the destination keeps both while receiving the row's attributes.
      - **+** `copiesToTheNodesSelectedWhenTheItemIsChosen`:
        Change the selection after creating the menu. Click the copy item
        and verify that only the nodes now selected receive the copy.
      - **+** `disablesCopyItemsWithoutSelectedNodes`: Both copy items
        are present but disabled when the map selection is empty. If the
        selection is cleared after the menu opens, clicking either item
        makes no edit.
      - **+** `makesNoEditWhenTheRowStyleHasNoCopyableContents`:
        Both copy items are enabled for a resolvable style with no
        attributes, details, or note. Clicking either leaves the selected
        nodes unchanged.
      - **+** `doesNotCopyFromTheDefaultStyleWhenTheRowStyleIsMissing`:
        A row whose style no longer resolves has disabled copy items when
        the menu opens. If the style disappears after the menu opens,
        clicking either item makes no edit, even with a populated default
        style.
      - **+** `undoRestoresContentsAfterCopyingExtensions`: Click the
        extensions item and undo the copy. Verify that the destination
        attributes, details, and note return to their prior state.

[comment]: https://github.com/freeplane/freeplane/discussions/3080#discussioncomment-20192405
