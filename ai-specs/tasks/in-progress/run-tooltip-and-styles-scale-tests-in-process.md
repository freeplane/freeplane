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

- **Status:** backlog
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
  full-width selector button layouts working.
