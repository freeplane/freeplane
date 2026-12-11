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

## Subtask: Show assignments and inspect or copy style contents
- **Status:** backlog
- **Scope:** Show clouds, style icons and assignment sources. Expand a row
  to inspect its contents and use its menu to copy to the selected nodes.
- **Motivation:** Inspecting a style should not require applying it or
  making every style row taller.
- **Scenario:** A selected node uses `One` explicitly, `=Blue` conditionally
  and `Level 1` automatically. Each applicable row shows how its style was
  assigned. `One` also shows its own `1` icon. While `One` remains applied,
  expanding `WithDetailsAttributesNote` reveals what could be copied to
  the node. Selecting another node updates the assignment indications
  without changing which styles are expanded.
- **Constraints:** Expansion changes the row, not the map node or its style.
- **Analysis:**
  - Draw the cloud behind and around the style in both states. Expose a
    narrow band on the left, top and bottom and more of the outline on the
    right so that both color and shape are visible. Use existing vertical
    padding, keep the left edge visible, and do not increase row height for
    the cloud. The outline must distinguish `ARC`, `STAR`, `RECT` and
    `ROUND_RECT`, not just show a strip of color.
  - Use four distinct assignment-source icons instead of words: explicit,
    node conditional, map conditional and automatic level. Show at most
    one per style row, for the first source that adds it in Freeplane's
    style order, because a repeated style has no additional effect. Show
    none if none of these sources assigns the style. Keep the indication
    visible when minimized; marking an applicable row does not select it.
  - Show the style's own icons before its name in both states, separately
    from the assignment-source icon. When space is insufficient, divide
    the width remaining for icons and name in proportion to their full
    widths. Draw whole icons, give unused icon width back to the name,
    and shorten the name with an ellipsis. Preserve at least one icon and
    the start of the name when both fit. Expansion reveals the full set.
  - Use the minimized-node mark when there is something to reveal,
    including style icons that do not fit. Allow explicit expansion and
    minimization independently of selection so that inspecting a style
    does not apply it. Selecting a map node does neither automatically.
  - Enable **Minimize other styles when expanding a style** by default so
    that explicitly expanding a style minimizes the others. When disabled,
    leave other expanded styles open for comparison.
  - Show which of details, attributes and note are present with their
    corresponding icons in the expanded row. Show their actual contents:
    details text, attribute names and values, and note text, not just icons.
  - Cap each of those three sections independently at six times that
    style's minimized row height. Short content uses only the space it
    needs. Show complete attribute rows only. For each clipped section,
    make its full contents available in a node-style tooltip; unclipped
    sections do not need that tooltip.
  - Put **Attributes from style** and **Copy extensions from style node**
    in the existing row menu. Copy from that row's style to the selected
    map nodes without applying the style. Leave the existing Edit menu
    actions unchanged: each uses the destination node's first style.

[comment]: https://github.com/freeplane/freeplane/discussions/3080#discussioncomment-20192405
