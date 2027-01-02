# Task: Run tooltip and Styles scale tests in process

- **Task Identifier:** 2026-12-28-swing-tests
- **Scope:** Run the node tooltip wrapping and Styles display-scale
  checks in the Gradle test JVM at 1× and 1.5×. Supply the dimensions
  and scale used for rendering explicitly. Preserve the existing
  application defaults and the behavior of the controls.
- **Motivation:** The two checks start four graphical child JVMs. On
  macOS, each check passed but left later tests unable to acquire
  keyboard focus. The children also repeat JVM and fixture startup.
- **Scenario:** A tooltip wraps text at the available width. A Styles
  row keeps its painted controls aligned with their click targets.
  Changing the scale for one rendering does not affect a subsequent
  rendering or prevent the next window from receiving keyboard focus.
- **Constraints:** Keep Java 8 compatibility. Do not change global
  scaling, the installed look and feel, focus policy, timeouts or test
  ordering. Keep the tests with real windows. Do not change unrelated
  subprocess tests, build settings or the font worktree.
- **Briefing:** The `freeplane` module uses Swing. `UITools.FONT_SCALE_FACTOR`
  is fixed at class initialization. `LengthUnit` has shared conversion
  factors. Neither should be reset to switch scales in a running test.
- **Research:** On `1.13.x` at `d083abadc6` with the three local test
  corrections and Zulu 21.0.13, 21 of 91 tests failed waiting for focus.
  All 89 cases outside the two scale checks passed together. Running
  each scale check separately between focus-dependent tests reproduced
  the failure after it. The operating system's exact focus transfer
  was not recorded.
- **Analysis:**
  - Pass scale and dimensions to the affected controls because the
    rendering checks do not need a fresh desktop application.
  - Keep the tooltip and Styles changes independent so that each can
    be verified against its own focus regression and baseline.
  - Keep the three local test corrections because clipping, arrow
    geometry and popup ownership are independent of scale isolation.

## Subtask: Run node tooltip wrapping checks without child processes

- **Status:** review
- **Scope:** Render the same combined and reference HTML in process
  with explicit screen dimensions and font scale. Remove the child
  launcher from `NodeTooltipTest`. Preserve the real popup tests.
- **Motivation:** In a three-test run, the wrapping check took 7.16 s.
  The preceding hover and copy check passed, but the next popup test
  timed out before hover. Verifying line breaks should not affect
  application focus.
- **Constraints:** Preserve the public tooltip constructor, image
  handling, text formatting, map state and screen limits. Do not change
  the Styles scale test in this increment.
- **Briefing:** The tooltip window and the HTML it displays have
  separate responsibilities. Swing can lay out the document without
  showing a window. The display scale applies to its fonts, not to
  the map zoom or to a width already expressed in pixels.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class "FreeplaneTooltip" as Tip {
        + FreeplaneTooltip(\n    graphicsConfiguration: GraphicsConfiguration,\n    contentType: String,\n    honorDisplayProperties: boolean\n)
        + setTipText(tipText: String): void
      }
      class "TextualTooltipRendererFactory" as Text {
        ~ TextualTooltipRendererFactory(\n    contentType: String,\n    baseUrl: URL,\n    tipText: String,\n    component: JComponent,\n    orientation: ComponentOrientation,\n    limit: Dimension,\n    honorDisplayProperties: boolean\n)
        ~ getTooltipRenderer(): JComponent
      }
    }
    package core.ui.components.html {
      class "SynchronousScaledEditorKit" as Sync {
        {static} + createForTooltip(availableWidth: int): ScaledEditorKit
      }
      class "ScaledEditorKit" as Kit {
        # ScaledEditorKit()
        + createDefaultDocument(): Document
      }
      class "ScaledStyleSheet" as Sheet {
        + ScaledStyleSheet()
      }
    }
  }
  Tip --> Text : limits
  Text --> Sync : text width
  Sync --|> Kit
  Kit --> Sheet : one per document
  @enduml
  ```

  ```plantuml
  @startuml
  participant FreeplaneTooltip as Tip
  participant UITools as UI
  participant TextualTooltipRendererFactory as Text
  participant SynchronousScaledEditorKit as Kit
  participant ScaledStyleSheet as Sheet
  Tip -> UI : getScreenBounds(configuration)
  UI --> Tip : usable screen width
  Tip -> Text : HTML with capped dimensions
  Text -> Kit : createForTooltip(availableWidth)
  Kit -> Sheet : create document styles
  Sheet -> UI : read FONT_SCALE_FACTOR
  @enduml
  ```

  - `NodeTooltipTest.wrapsAllSectionsAtTheAvailableTooltipWidth`
    rebuilds the classpath and starts a JVM per scale. Its main method
    repeats the fixture setup and teardown provided by JUnit. The test
    changes the default scale before class initialization and also sets
    the shared unit factors. Its popup limits are 700 by 500 pixels.
  - `TooltipTestSupport.render` queries the default screen. The text
    renderer already accepts a pixel limit. `ScaledStyleSheet(float)`
    already supports an explicit scale. The tooltip is the only caller
    of `createForTooltip`. Labels use a separate document path.
  - The task Wrap paragraphs at the available tooltip width requires
    both scales, both triggers and comparisons against independently
    formatted text. The task Keep the Swing look and feel unchanged in
    tests and headless startup rules out switching themes for tests.
  - The README, build guide and architecture decisions specify no
    additional tooltip contract. No project glossary or living document
    list was found.
- **Analysis:**
  - Keep screen measurement lazy because a component may not yet have
    a graphics configuration when the tooltip is constructed.
  - Give each HTML document its own scaled styles so that two tooltips
    can coexist at different scales without changing the shared rules.
  - Check font size independently because two equally mis-scaled
    documents could still wrap at identical positions.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class "<plain>**±**</plain> FreeplaneTooltip" as Tip {
        + <plain>**±**</plain> FreeplaneTooltip(\n    graphicsConfiguration: GraphicsConfiguration,\n    contentType: String,\n    honorDisplayProperties: boolean\n)
        ~ <plain>**+**</plain> FreeplaneTooltip(\n    contentType: String,\n    honorDisplayProperties: boolean,\n    screenBounds: Supplier<Rectangle>,\n    usableWidth: IntSupplier,\n    fontScale: float\n)
        + <plain>**±**</plain> setTipText(tipText: String): void
      }
      class "<plain>**±**</plain> TextualTooltipRendererFactory" as Text {
        ~ <plain>**±**</plain> TextualTooltipRendererFactory(\n    contentType: String,\n    baseUrl: URL,\n    tipText: String,\n    component: JComponent,\n    orientation: ComponentOrientation,\n    limit: Dimension,\n    honorDisplayProperties: boolean,\n    fontScale: float\n)
        ~ <plain>**=**</plain> getTooltipRenderer(): JComponent
      }
    }
    package core.ui.components.html {
      class "<plain>**±**</plain> SynchronousScaledEditorKit" as Sync {
        {static} + <plain>**±**</plain> createForTooltip(\n    availableWidth: int,\n    fontScale: float\n)\n: ScaledEditorKit
      }
      class "<plain>**±**</plain> ScaledEditorKit" as Kit {
        # <plain>**=**</plain> ScaledEditorKit()
        ~ <plain>**+**</plain> ScaledEditorKit(fontScale: float)
        + <plain>**±**</plain> createDefaultDocument(): Document
      }
      class "<plain>**=**</plain> ScaledStyleSheet" as Sheet {
        + <plain>**=**</plain> ScaledStyleSheet()
        + <plain>**=**</plain> ScaledStyleSheet(fontScaleFactor: float)
      }
    }
  }
  Tip --> Text : limits and scale
  Text --> Sync : text width and scale
  Sync --|> Kit
  Kit --> Sheet : one per document
  @enduml
  ```

  ```plantuml
  @startuml
  participant FreeplaneTooltip as Tip
  participant TextualTooltipRendererFactory as Text
  participant SynchronousScaledEditorKit as Kit
  participant ScaledStyleSheet as Sheet
  alt Supported image URI
    Tip -> Tip : cap image using full screen bounds
  else HTML
    Tip -> Text : HTML with capped dimensions and font scale
    Text -> Kit : createForTooltip(availableWidth, fontScale)
    Kit -> Sheet : create document styles with font scale
    Text -> Text : lay out at available width
  end
  @enduml
  ```

  - In `FreeplaneTooltip`, have the public constructor delegate to the
    package constructor. Supply the configuration's bounds and the
    usable width from `UITools.getScreenBounds` on demand, and the
    application's `UITools.FONT_SCALE_FACTOR`. Retain the suppliers,
    not a snapshot of the screen. Resolve only the inputs needed by
    the selected renderer when setting text.
  - Keep the current maximum width and height preferences. Cap text
    width at the usable width, image width at full width minus 80 and
    both heights at full height minus 80, all in Swing pixels. Keep
    existing URI fallback, link handling and popup placement. Do not
    rescale pixel limits, insets, scrollbars or the available width.
  - Replace the one-argument tooltip kit factory and its sole call.
    Keep the scale on the kit instance. Use the existing explicit-scale
    sheet constructor for its documents. For other kits keep default
    scale resolution at document creation. Leave shared base styles,
    label documents, non-HTML text and non-tooltip view factories alone.
  - Remove the wrapping test's child processes, classpath assembly,
    logging, main method and manual JUnit lifecycle. Use the existing
    fixture and Swing event thread. Create the map and providers once.
    Repeat the wrapping matrix at each scale, restoring the initial
    style widths and note icon setting before each pass. Keep the
    reference text independent of the generated HTML.
  - Compare the wrapping test's elapsed time with the recorded baseline
    on the same Mac and JDK. Repeat the three node tooltip cases together
    in one worker and record order and outcomes. Run the node, attribute
    and bookmark tooltip classes together without the independent Styles
    scale launcher. Report any remaining focus failures separately.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `NodeTooltipTest`
      - **±** `wrapsAllSectionsAtTheAvailableTooltipWidth`: use
        `TooltipTestSupport` to render with fixed bounds of 1200 by
        900 pixels, usable width 1100 and limits of 700 by 500 pixels.
        At scales 1 and 1.5 compare title, details and note line starts
        and alignment to separately styled reference text at that scale.
        Cover node and link triggers, zooms 75%, 100% and 150%, node
        widths above and below the limit, and explicit and absent style
        widths. Keep the checks for no horizontal scrolling, section
        order, styling, no width metadata, optional note icon, editor
        CSS, unchanged content and saved state.
      - **=** `keepsFocusOnHoverAndAllowsCopyingSelectedTextOnClick`:
        hover preserves focus; selecting and copying text works and
        closing the tooltip returns focus to the original component.
      - **=** `makesTooltipWindowFocusableOnFirstEnterOrMove`: the
        original window can take focus before hover. The separate
        popup permits text selection after the first enter or move.
    - **±** `FreeplaneTooltipTest`
      - **+** `keepsFontScaleLocalToEachTooltip`: render the same
        14 pt text at scales 1, 1.5 and 1 in one JVM. Check the actual
        HTML character fonts are 14, 21 and 14 respectively. Recheck
        the first tooltip after creating the others. Neither the global
        font scale nor point conversion changes.
      - **+** `limitsTextToTheSuppliedScreen`: with large preferences
        and overflowing content, use a smaller usable width than the
        full width. Check that the tooltip respects the supplied usable
        width and full height minus 80 at both scales.
      - **=** `usesTheSmallerOfConfiguredAndUsableScreenWidth`: the
        public constructor still uses the real display and preferences.
      - **=** `tooltipLimitsScalePointsButNotPixels`: point settings
        convert once; equivalent pixel limits give the same layout.
      - **=** `keepsImageUrisInTheImageViewer`: image dimensions still
        use the full screen minus the existing margin.
      - **=** `keepsTextAlignedWhenAnImageOrTableNeedsMoreWidth`:
        overflow does not change paragraph alignment or impose tooltip
        wrapping on labels and other editor panes.
    - **=** `AttributeTooltipTest`
      - **=** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`:
        the real table tooltip preserves literal text and wraps it.
    - **=** `BookmarkTooltipTest`
      - **=** `scrollsAWideNoteAboveTheBookmark`: scrolling a right-to-left
        bookmark tooltip reveals the far edge of its wide image.

## Subtask: Run Styles rendering and click checks without child processes

- **Status:** review
- **Scope:** Supply one scale to Styles row layout, painting, hit testing
  and the Format selector badge. Remove the launcher from
  `StylesPanelDisplayScaleTest`. Verify text, strokes, icons, alignment,
  hover, clicks and resulting style changes at both scales. Compare
  timings and repeat the focus checks. Once both changes are present,
  rerun the seven affected test classes together.
- **Motivation:** The Styles scale check took 6.84 s. In a separate
  reproduction the following badge tooltip test reported no focused
  window or focus owner.
- **Constraints:** Preserve point and pixel conversion. Do not scale
  Swing fonts or standard icons twice. Keep both separate-arrow and
  full-width selector button layouts working. Pass `UIScaler` only to
  constructors, never to methods, including factories and test helpers.
- **Briefing:** The Styles tab paints a preview, its controls and a badge
  showing how many local changes override the style. The Format selector
  shows the same count next to its arrow. Both badges open the local
  modifications menu. The list also uses the preview layout to decide
  which control a pointer event targets.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode {
    package stylespane {
      class StylesPanel {
        + StylesPanel(modeController: ModeController)
      }
      class StyleLookReader {
        + StyleLookReader()
        + readPreview(styleNode: NodeModel): StyleLook
      }
      class StyleRowLayout {
        {static} ~ ROW_INSET: int
        {static} ~ EDGE_WIDTH: int
        {static} ~ PADDING: int
        {static} ~ MENU_SIZE: int
        {static} ~ ASSIGN_AND_REMOVE_ICON_SIZE: int
        {static} ~ GAP: int
        {static} ~ ROW_VERTICAL_PADDING: int
        {static} ~ scaled(size: int): int
        ~ StyleRowLayout(\n    width: int,\n    height: int,\n    acceleratorWidth: int\n)
        ~ targetAt(point: Point): Target
      }
      class StyleModificationMarker {
        + StyleModificationMarker()
        {static} + SIZE: int
        {static} + boundsIn(style: Rectangle): Rectangle
        {static} + paint(\n    graphics: Graphics2D,\n    marker: Rectangle,\n    count: int,\n    baseFont: Font,\n    component: Component\n)\n: void
      }
    }
    package styleeditorpanel {
      class StyleBoxModificationLayer {
        - StyleBoxModificationLayer(nodeSupplier: Supplier<NodeModel>)
        {static} ~ wrap(\n    box: JComponent,\n    nodeSupplier: Supplier<NodeModel>\n)\n: JLayer<JComponent>
        {static} ~ markerBounds(layer: JLayer<?>): Rectangle
      }
    }
  }
  StylesPanel --> StyleRowLayout : control rectangles
  StylesPanel --> StyleLookReader : preview
  StylesPanel --> StyleModificationMarker : Styles badge
  StyleBoxModificationLayer --> StyleModificationMarker : Format badge
  @enduml
  ```

  - The seven row dimensions, the current style frame, badge diameter
    and selector arrow clearance are fixed at class initialization.
    The layout constructor accepts cell dimensions but no scale.
    Tests also use the static dimensions and scaling helper directly:
    18 lines in `StylesPanelAssignmentTest`, 22 in `StylesPanelPreviewTest`,
    six in `StyleRowLayoutTest` and four in `StylesPanelTestSupport`.
    The centered stroke assertion derives its expected thickness from
    the same global scale. `StylesPanelCurrentStyleMarkerTest` imports
    the scaling helper directly.
  - The selector uses a separate button's left edge when available.
    A button spanning the text gives no arrow location, so the selector
    reserves 22 scaled pixels at the right.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package features.styles.mindmapmode.stylespane {
      class "StyleEdgePainter" as Edge {
        + StyleEdgePainter()
        {static} + paint(\n    g: Graphics2D,\n    edge: StyleEdge,\n    shape: NodeStyleShape,\n    zoneX: int,\n    zoneWidth: int,\n    rowY: int,\n    rowHeight: int,\n    styleY: int,\n    styleHeight: int,\n    borderWidth: float\n)\n: void
      }
      class "StyleLookPainter" as Look {
        + StyleLookPainter()
        {static} ~ paintedBorderWidth(look: StyleLook, scale: float): float
        {static} + textInset(\n    shape: NodeStyleShape,\n    height: int,\n    scale: float\n)\n: int
        {static} ~ paintCloud(\n    g: Graphics2D,\n    look: StyleLook,\n    bounds: Rectangle\n)\n: void
        {static} + paintBackground(\n    g: Graphics2D,\n    look: StyleLook,\n    x: int,\n    y: int,\n    width: int,\n    height: int,\n    scale: float\n)\n: void
      }
    }
    package core.ui.components {
      class "UITools" as UI {
        {static} + scale(font: Font): Font
        {static} + createStroke(\n    width: float,\n    dash: int[],\n    join: int\n)\n: BasicStroke
      }
    }
  }
  Look --> Edge : fork attachment
  Look --> UI : border dashes
  Edge --> UI : display scale
  @enduml
  ```

  ```plantuml
  @startuml
  participant StylesPanel as Panel
  participant StyleLookReader as Reader
  participant StyleRowLayout as Row
  participant StyleEdgePainter as Edge
  participant StyleLookPainter as Look
  participant UITools as UI
  alt Paint a Styles row
    Panel -> Reader : readPreview(styleNode)
    Reader --> Panel : raw font, edge and converted border width
    Panel -> UI : scale(raw font)
    Panel -> Row : construct control rectangles
    Panel -> Edge : paint edge with globally scaled width and dashes
    Panel -> Look : paintBackground with display scale
    opt Dashed border
      Look -> UI : createStroke with global dash scaling
    end
  else Hover or click
    Panel -> Row : construct control rectangles
    Panel -> Row : targetAt(point)
    Row --> Panel : control or no target
  end
  @enduml
  ```

  - A border matching the edge uses the edge width times the display
    scale. A separate border uses `Quantity.toBaseUnits()`. The point
    conversion already includes the scale. Pixels are independent of it.
    The cloud corner radius uses the row scaling helper.
  - `UITools.scale(Font)` derives a font using its fractional size.
    `UITools.createStroke` scales the dash pattern, not the supplied
    width. Both read the scale established during class initialization.
    `StyleEdgePainter` scales its own dashes and uses a different miter
    limit (10 rather than 1). There is no independent scaler in the module.
  - `StylesPanelDisplayScaleTest.scalesStylesTabAndFormatBadge` sets
    the default font scale and unit conversion in a fresh JVM per scale.
    Each child runs row and badge checks separately on the Swing event
    thread. Both queue fixture cleanup after pending layout events.
    The panel and selector register callbacks with the static
    `LocalModificationTracker`. Closing the fixture restores the previous
    controller, not those registrations.
  - The original seven-class run took 6.837 s for this test alone.
    The 21 focus failures followed it: three in local modifications,
    two in previews, eight in node tooltips and eight in attributes.
    Omitting both launchers left 89 passing cases.
  - Existing scaling and preview tasks require painted results and
    clicks at both scales under the installed look and feel. The README,
    build guide and architecture decisions add no Styles contract.
    No project glossary or living document list was found.
- **Analysis:**
  - Keep row geometry, rendering, hit testing and removal of the child
    JVMs in one subtask so that the same checks verify the complete
    change at both scales.
  - Encapsulate the factor in an immutable `UIScaler` so that callers
    can share one scale. Bind it at construction so that layout, painting
    and hit testing cannot choose different scales on individual calls.
    Keep it independent of `UITools` initialization so that tests can
    exercise it without changing application defaults.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode.stylespane {
    class "<plain>**±**</plain> StylesPanel" as Panel {
      + <plain>**±**</plain> StylesPanel(modeController: ModeController)
      ~ <plain>**+**</plain> StylesPanel(\n    modeController: ModeController,\n    scaler: UIScaler\n)
    }
    class "<plain>**+**</plain> StyleRowMetrics" as Metrics {
      ~ <plain>**+**</plain> StyleRowMetrics()
      ~ <plain>**+**</plain> StyleRowMetrics(scaler: UIScaler)
      ~ <plain>**+**</plain> scaler: UIScaler
      ~ <plain>**+**</plain> rowInset: int
      ~ <plain>**+**</plain> edgeWidth: int
      ~ <plain>**+**</plain> padding: int
      ~ <plain>**+**</plain> menuSize: int
      ~ <plain>**+**</plain> assignAndRemoveIconSize: int
      ~ <plain>**+**</plain> gap: int
      ~ <plain>**+**</plain> rowVerticalPadding: int
      ~ <plain>**+**</plain> pixels(width: Quantity<LengthUnit>): float
    }
    class "<plain>**±**</plain> StyleRowLayout" as Row {
      {static} ~ <plain>**-**</plain> ROW_INSET: int
      {static} ~ <plain>**-**</plain> EDGE_WIDTH: int
      {static} ~ <plain>**-**</plain> PADDING: int
      {static} ~ <plain>**-**</plain> MENU_SIZE: int
      {static} ~ <plain>**-**</plain> ASSIGN_AND_REMOVE_ICON_SIZE: int
      {static} ~ <plain>**-**</plain> GAP: int
      {static} ~ <plain>**-**</plain> ROW_VERTICAL_PADDING: int
      {static} ~ <plain>**-**</plain> scaled(size: int): int
      ~ <plain>**±**</plain> StyleRowLayout(\n    width: int,\n    height: int,\n    acceleratorWidth: int,\n    metrics: StyleRowMetrics\n)
      ~ <plain>**=**</plain> targetAt(point: Point): Target
    }
    class "<plain>**±**</plain> StyleLookReader" as Reader {
      ~ <plain>**±**</plain> StyleLookReader(metrics: StyleRowMetrics)
      + <plain>**±**</plain> readPreview(styleNode: NodeModel): StyleLook
    }
  }
  Panel --> Metrics : owns
  Panel --> Row : control rectangles
  Row --> Metrics : spacing
  Panel --> Reader : preview
  Reader --> Metrics : border widths
  @enduml
  ```

  - Construct one immutable set of row metrics before creating the list
    or renderer. The public panel constructor uses default metrics with
    `UITools.DEFAULT_SCALER`. The package constructor builds metrics from
    the supplied `UIScaler`. Both use one panel initialization path.
    Keep the scaler in a final field wherever needed. Do not retain
    static scaled dimensions, setters or a second copy of the factor.
    Do not pass a numeric scale or a wrapper through methods instead.
  - Round each integer dimension separately as before. Use the same
    metrics for the list, header, button bar, frame, icons, expansion,
    accelerator, content spacing, tooltip clearance and pointer targets.
    The cell size and measured text widths are already in pixels.
  - Keep length conversion in the row metrics. Default metrics use
    `Quantity.toBaseUnits()`. Metrics with an explicit scaler keep pixels
    unchanged and convert physical lengths to points with `in(LengthUnit.pt)`
    before scaling once as a float. Use the float overload for raw edge
    widths and matching borders, even when the input is an integer.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package features.styles.mindmapmode.stylespane {
      class "<plain>**±**</plain> StyleEdgePainter" as Edge {
        + <plain>**±**</plain> StyleEdgePainter(scaler: UIScaler)
        + <plain>**±**</plain> paint(\n    g: Graphics2D,\n    edge: StyleEdge,\n    shape: NodeStyleShape,\n    zoneX: int,\n    zoneWidth: int,\n    rowY: int,\n    rowHeight: int,\n    styleY: int,\n    styleHeight: int,\n    borderWidth: float\n)\n: void
      }
      class "<plain>**±**</plain> StyleLookPainter" as Look {
        + <plain>**±**</plain> StyleLookPainter(scaler: UIScaler)
        ~ <plain>**±**</plain> paintedBorderWidth(look: StyleLook): float
        + <plain>**±**</plain> textInset(shape: NodeStyleShape, height: int): int
        ~ <plain>**±**</plain> paintCloud(\n    g: Graphics2D,\n    look: StyleLook,\n    bounds: Rectangle\n)\n: void
        + <plain>**±**</plain> paintBackground(\n    g: Graphics2D,\n    look: StyleLook,\n    x: int,\n    y: int,\n    width: int,\n    height: int\n)\n: void
      }
    }
    package core.ui.components {
      class "<plain>**+**</plain> UIScaler" as Scaler {
        - <plain>**+**</plain> scaleFactor: float
        + <plain>**+**</plain> UIScaler(scaleFactor: float)
        + <plain>**+**</plain> scale(size: int): int
        + <plain>**+**</plain> scale(size: float): float
        + <plain>**+**</plain> scale(font: Font): Font
        + <plain>**+**</plain> createStroke(\n    width: float,\n    dash: int[],\n    join: int\n)\n: BasicStroke
      }
      class "<plain>**±**</plain> UITools" as UI {
        {static} + <plain>**=**</plain> FONT_SCALE_FACTOR: float
        {static} + <plain>**+**</plain> DEFAULT_SCALER: UIScaler
        {static} + <plain>**±**</plain> scale(font: Font): Font
        {static} + <plain>**±**</plain> createStroke(\n    width: float,\n    dash: int[],\n    join: int\n)\n: BasicStroke
      }
    }
  }
  Look --> Edge : fork attachment
  Look --> Scaler : insets and borders
  Edge --> Scaler : width and dashes
  UI --> Scaler : delegates to default
  @enduml
  ```

  - Initialize the default scaler in `UITools` immediately after resolving
    `FONT_SCALE_FACTOR`. Delegate the existing font and stroke methods to
    it without adding overloads. Move their scaling arithmetic into
    `UIScaler`; it must not read `UITools`, preferences or global units.
  - Round integer dimensions with `Math.round`. Multiply floats without
    rounding. Derive a raw preview font from its fractional size without
    changing its other attributes. Leave Swing fonts, standard icons and
    the HTML editor kit alone. Size custom SVGs at creation, as before.
  - Construct the edge painter, look painter and badge once per panel
    with the same scaler as the row metrics. Reuse those instances for
    every row. Use instance methods for cloud corners, insets, line
    widths, width clamps and dashes. Keep scale-independent geometry
    helpers static. The stroke factory accepts a width already in
    pixels and scales only the dash lengths. Preserve null and empty
    patterns as solid strokes, butt caps, the supplied join, miter limit
    1 and zero phase. Keep the edge painter's own stroke construction
    and miter limit 10, scaling each dash as a float. Never scale a
    converted border width twice.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode {
    package stylespane {
      class "<plain>**±**</plain> StylesPanel" as Panel
      class "<plain>**±**</plain> StyleModificationMarker" as Badge {
        + <plain>**±**</plain> StyleModificationMarker(scaler: UIScaler)
        {static} + <plain>**-**</plain> SIZE: int
        + <plain>**+**</plain> size(): int
        + <plain>**±**</plain> boundsIn(style: Rectangle): Rectangle
        + <plain>**±**</plain> paint(\n    graphics: Graphics2D,\n    marker: Rectangle,\n    count: int,\n    baseFont: Font,\n    component: Component\n)\n: void
      }
    }
    package styleeditorpanel {
      class "<plain>**±**</plain> StyleBoxModificationLayer" as Layer {
        ~ <plain>**±**</plain> StyleBoxModificationLayer(\n    nodeSupplier: Supplier<NodeModel>,\n    scaler: UIScaler\n)
        {static} ~ <plain>**±**</plain> wrap(\n    box: JComponent,\n    nodeSupplier: Supplier<NodeModel>\n)\n: JLayer<JComponent>
        ~ <plain>**+**</plain> wrap(box: JComponent): JLayer<JComponent>
        ~ <plain>**±**</plain> markerBounds(layer: JLayer<?>): Rectangle
      }
    }
  }
  Panel --> Badge : owns Styles badge
  Layer --> Badge : owns Format badge
  @enduml
  ```

  - Keep the existing static selector factory signature. It constructs
    the layer with the node supplier and `UITools.DEFAULT_SCALER`, then
    calls the instance method `wrap(box)`. The layer constructor creates
    its own badge with the same scaler. Use the same instance to compute
    marker bounds for painting and pointer events after layout. Reserve at
    least 22 scaled pixels and leave a gap of two scaled pixels before
    a separate arrow. Keep the existing orientation and visibility rules.
    Both badges use `scaler.scale(14)` for diameter and `scaler.scale(9f)`
    for bold count text. Preserve count labels and contrast.

  ```plantuml
  @startuml
  participant StylesPanel as Panel
  participant StyleRowMetrics as Metrics
  participant StyleRowLayout as Row
  participant StyleLookPainter as Look
  participant StyleModificationMarker as Badge
  participant StyleBoxModificationLayer as Format
  group Construct once per panel
    Panel -> Metrics : new StyleRowMetrics(scaler)
    Panel -> Look : new StyleLookPainter(scaler)
    Panel -> Badge : new StyleModificationMarker(scaler)
  end
  Panel -> Row : lay out controls using panel metrics
  alt Paint Styles row
    Panel -> Look : paintBackground using stored scaler
    Panel -> Badge : paint count
  else Pointer over Styles row
    Panel -> Badge : boundsIn(style)
    Panel -> Row : targetAt(point) outside badge
  end
  group Format selector
    Format -> Badge : new StyleModificationMarker(scaler) at construction
    Format -> Format : markerBounds(layer) for painting and clicks
    Format -> Badge : size()
    Format -> Badge : paint count
  end
  @enduml
  ```

  - In the existing scale test, remove the launcher, classpath assembly,
    log, timeout, main method and global scale writes. Run the existing
    row and badge scenarios at 1× and 1.5× as separate Swing event-thread
    calls per scenario and scale. Create one `UIScaler` for each factor.
    Supply it through the constructors of `StyleAssignmentTestFixture`
    and a test-only `StyleSelectorTestSupport` in the selector package.
    Keep `openStylesPanel()` parameterless. Replace the static selector
    helper in `StyleBoxModificationLayerTest` with an instance helper
    that constructs the layer and wraps the box. Derive expected pixels
    and stroke thickness independently from the test inputs. Click the
    rendered targets.
  - In these offscreen scenarios only, scope a Mockito static mock of
    `LocalModificationTracker` to the event thread. Supply one modification
    for the selected node in the badge case and zero otherwise. Avoid
    publishing shared state or retaining listeners. Keep real assignment,
    expansion, scrolling and menu dispatch checks. Close each fixture
    after pending layout work and before the next scenario, including
    after failure. Wait for the last cleanup before returning to JUnit.
  - Migrate existing tests to the instance dimensions, painters and
    badges without weakening assertions. Use the constructed layer for
    selector bounds, not a separately scaled calculation. Keep
    real-window tests on the application constructors and real tracker.
  - Repeat the bookmark, scale and badge focus reproduction in one
    Gradle test worker. Record order and outcomes. Compare the scale
    test time with 6.837 s in the same seven-class run on this Mac and
    JDK: bookmark, Styles assignment, display scale, local modifications,
    preview, node and attribute tooltip tests. Report any remaining focus
    failures separately. Run affected scaler, layout, painter, badge,
    selector, menu and current-style tests as a separate focused check.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `UIScalerTest`
      - **+** `roundsOnlyIntegerDimensions`: at 1.5×, 3 becomes 5 while
        3.0f becomes 4.5f. A 1× instance still returns the original sizes.
      - **+** `preservesFontAttributesWhenScalingFractionalSizes`: a
        13.5 pt bold italic font becomes 20.25 pt at 1.5× without
        changing family, style or the original font.
      - **+** `scalesDashesWithoutRescalingStrokeWidth`: at 1.5× a
        2.5-pixel stroke stays 2.5 pixels wide. Dashes of 7 and 3 become
        10.5 and 4.5 without modifying the input. Check cap, join,
        miter limit and phase.
      - **+** `treatsMissingAndEmptyDashPatternsAsSolid`: null and empty
        patterns both produce solid strokes.
    - **±** `UIToolsDisplayScaleTest`
      - **+** `scalesFontsWithTheApplicationFactor`: the existing font
        method uses the application factor even after a different
        scaler has been used.
      - **+** `scalesOnlyDashesWithTheApplicationFactor`: the existing
        stroke method preserves width and applies the application
        factor to each dash.
    - **±** `StylesPanelDisplayScaleTest`
      - **±** `scalesStylesTabAndFormatBadge`: in the same worker at
        1× and 1.5×, compare the painted 24 pt name with independently
        rendered text. Check the viewport, row heights, 4 pt border,
        edge, independent dash patterns, focus and hover frames, menu
        and assignment targets. Click the painted assignment icon and
        verify the style changes and the overriding font size disappears.
        Keep the Follow selection icon, wrapping and scroll checks.
        Check the current row with an 8 pt border, the whole assignment
        star, badge sizes and count colors. Expand and collapse at the
        painted mark without moving the controls. Click both badges to
        open the menu for the selected node. The arrow remains usable.
        Click the edge in a narrow row and the name in a wider row to
        assign without expanding. Check the global font scale and point
        factor before and after each scale.
    - **+** `StyleRowMetricsTest`
      - **+** `keepsPointConversionLocalToEachScale`: 4 pt converts to
        4 and 6 pixels at 1× and 1.5×. Recheck the first instance after
        using the second. The default instance follows the application
        conversion before and after.
      - **+** `keepsPixelWidthsUnscaled`: 4 px remains 4 at both scales.
    - **±** `StyleRowLayoutTest`
      - **±** `placesMenuArrowAtRightEnd`: preserve the right inset.
      - **±** `identifiesMenuArrowAndStyleByPosition`: the menu and
        preview have distinct click targets.
      - **±** `identifiesAssignAndRemoveByPosition`: the assignment
        button excludes its neighbor and padding.
      - **±** `reservesRoomForAcceleratorBetweenStyleAndMenuArrow`:
        reserve the shortcut and gaps without making it clickable.
      - **±** `styleFillsAllRoomWhenThereIsNoAccelerator`: no extra gap.
      - **±** `clampsStyleWidthOnVeryNarrowRows`: stop at zero width.
      - **±** `reservesRoomForIncomingEdgeLeftOfStyle`: the edge ends
        where the preview starts.
    - **±** `StyleEdgePainterTest`
      - **=** `linearEdgeEndsAtBottomOfFork`: preserve fork attachment.
      - **=** `usesEdgeColor`: retain the preview edge color.
    - **±** `StyleLookPainterTest`
      - **=** `paintsGapsInDashedForkUnderline`: retain visible gaps.
      - **±** `insetsTextMoreForShapesThatCutCorners`: retain the
        shape-specific insets with a painter constructed at 1×.
      - **±** `limitsPaintedBorderWidth`: keep the width floor and cap.
    - **±** `StyleModificationMarkerTest`
      - **±** `placesMarkerOnTopRightCornerOfStyle`: check the diameter
        and placement against the preview corner.
    - **±** `StyleBoxModificationLayerTest`
      - **±** `markerStaysInsideBoxLeftOfArrow`: leave the arrow free.
      - **±** `markerFollowsSelectorLayoutChanges`: construct a layer
        at each scale. For each instance, move between a separate arrow
        and a full-width button and back. Check clearance and restored
        placement after each layout.
      - **±** `markerIsCenteredVertically`: center within the layer.
      - **±** `exposesZeroCountTooltipWithoutInterceptingTheSelector`:
        at zero changes let the click reach the selector.
    - **±** `LocalModificationMenuTest`
      - **±** `revertsOneListedPropertyOnAllSelectedNodes`: the Format
        badge still opens the menu and the chosen revert applies to
        every selected node.
    - **±** `StylesPanelCurrentStyleMarkerTest`
      - **=** `outlinesOnlyTheCurrentStyle`: the frame follows the style.
    - **±** `StylesPanelAssignmentTest`
      - **±** `focusRectangleEndsBeforeAssignAndRemoveButton`: keep
        the frame outside the button.
      - **±** `hoveringOutsideStyleAssignmentTargetsHidesSolidRectangle`:
        remove the hover frame off target.
    - **±** `StylesPanelPreviewTest`
      - **=** `resolvesEachDrawnShapeBorderAndEdgeProperty`: a matching
        border uses the scaled edge width, not the selected node's.
      - **±** `showsEachCloudOutlineWithoutHidingTheEdge`: keep the edge
        visible for each cloud.
      - **±** `expandsBelowTheBorderWithoutMovingTheRowControls`: focus
        the window and preserve control positions across expansion.
      - **=** `scrollsWideContentInAClippedPreviewSection`: focus the
        list, hover and scroll the wide preview content.
    - **±** `StylesPanelLocalModificationTest`
      - **=** `showsTooltipDirectlyAboveBadge`: the list acquires focus
        after the scale check and shows the tooltip above the badge.
      - **=** `showsTooltipDirectlyBelowBadgeWhenItDoesNotFitAbove`:
        show the tooltip below when necessary.
      - **=** `hidesBadgeTooltipWhileLocalModificationMenuIsOpen`:
        opening the menu suppresses the tooltip.
    - **=** `BookmarkTooltipTest`
      - **=** `scrollsAWideNoteAboveTheBookmark`: the window can take
        focus and reveal the far edge of the note before the scale check.
    - **=** `NodeTooltipTest`
      - **=** `makesTooltipWindowFocusableOnFirstEnterOrMove`: the popup
        becomes focusable and permits selection after the scale checks.
    - **=** `AttributeTooltipTest`
      - **=** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`: the
        window takes focus and the tooltip wraps the literal cell value.
