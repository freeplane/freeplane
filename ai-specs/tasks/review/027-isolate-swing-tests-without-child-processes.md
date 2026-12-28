# Task: Isolate Swing tests without child processes

- **Task Identifier:** 2026-12-28-swing-isolation
- **Scope:** Remove the remaining test-launched Java processes from
  the regular test suite on `1.13.x`. Check headless startup as part of
  building the real mind map menu. Cover the menu unit tests, node
  rendering and the real windows used by subsequent tests.
  Limit production refactoring to what is needed for test isolation.
  Do not change application behavior, packaging or Gradle worker settings.
- **Motivation:** In the macOS run at `0fee86791c`, 29 of 1,222 tests in
  `:freeplane:test` timed out acquiring focus. The same 29 passed in a
  focused run of 91 tests. A test must not need a fresh process or a
  particular predecessor to exercise its intended behavior.
- **Scenario:** A menu is built, a note is painted at two display scales,
  and a bookmark receives focus before hover opens a tooltip, just as
  when run alone. Reversing the order or failing an assertion in an
  earlier test leaves the next test with its own initial state.
- **Constraints:**
  - Use the existing Gradle test worker. No child JVM, custom class
    loader, worker restart, forced activation, longer timeout, retry,
    skip or required test order.
  - Do not require first class loading or refactor production code
    solely to verify startup. Keep real focus, rendered text, images
    and link hit testing. Do not substitute synthetic focus events for
    keyboard focus.
  - Keep display scale distinct from map zoom. Supply any `UIScaler`
    through a constructor only. Keep the Java 8 source target.
- **Briefing:** The `freeplane` module uses Swing in a shared test worker.
  Headless Freeplane startup is an application mode, not a headless JVM.
  Tests can therefore start Freeplane without a frame and still exercise
  real windows in the same process.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package main.headlessmode {
      class FreeplaneHeadlessStarter {
        + createController(): Controller
        + createModeControllers(controller: Controller): void
        + createFrame(): void
        + stop(): void
      }
      class HeadlessUIController {
        + shutdown(): void
      }
    }
    package features.mode {
      class Controller {
        {static} + getCurrentController(): Controller
        {static} + setCurrentController(controller: Controller): void
      }
    }
    package core.util.logging.internal {
      class LogInitializer {
        {static} + createLogger(): void
      }
    }
  }
  FreeplaneHeadlessStarter ..> Controller : installs
  FreeplaneHeadlessStarter ..> LogInitializer : configures logging
  FreeplaneHeadlessStarter --> HeadlessUIController : owns
  @enduml
  ```

  ```plantuml
  @startuml
  participant FreeplaneHeadlessStarter as Starter
  participant ApplicationResourceController as Resources
  participant Controller
  participant LogInitializer as Logging
  participant HeadlessUIController as View
  Starter -> Resources : read preferences and select locale
  Starter -> Controller : setCurrentController(controller)
  Starter -> Logging : createLogger()
  Starter -> View : construct without selecting a theme
  Starter -> Controller : select mode and signal startup
  opt stop()
    Starter -> View : shutdown()
  end
  @enduml
  ```

  - Commit `bfeefdfd58` moved look and feel initialization out of
    `FrameController` class loading. The explicit graphical entry point
    `FrameController.setLookAndFeel` now triggers it.
  - `HeadlessFreeplaneRunnerTest` launches one JVM to observe first
    startup. Four menu classes also initialize `HeadlessFreeplaneRunner`
    statically in the worker. A direct second construction would skip
    startup. The static initializer can call `System.exit(1)`.
  - Logging can replace the output streams, root handlers and default
    uncaught exception handler. Freeplane caches its user directory.
    The headless executor is static. Stopping it does not restore the
    worker's state and leaves it shut down for the next controller
    loaded by the same class loader.
  - `MenuBuilderAcceptanceTest` uses the real mode to build the menu
    from XML. The three builder tests already supply actions, resources
    or input listeners locally. All four rely on the same startup block.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package api {
      enum LengthUnit {
        + px
        + pt
        + factor(): double
        {static} + setScalingFactor(newFactor: double): void
      }
      interface PhysicalUnit {
        + factor(): double
      }
      class Quantity {
        + toBaseUnitsRounded(): int
      }
    }
    package core.ui.components {
      class UITools {
        {static} + FONT_SCALE_FACTOR: float
        {static} + DEFAULT_SCALER: UIScaler
      }
      package html {
        class ScaledEditorKit {
          + createDefaultDocument(c: JLabel): Document
        }
        class ScaledStyleSheet {
          + getFont(attributes: AttributeSet): Font
        }
      }
    }
  }
  UITools ..> LengthUnit : initializes physical units
  LengthUnit ..|> PhysicalUnit
  Quantity ..> PhysicalUnit : converts widths
  ScaledEditorKit ..> UITools : derives body font
  ScaledEditorKit ..> ScaledStyleSheet : creates
  ScaledStyleSheet ..> UITools : reads default scale
  @enduml
  ```

  ```plantuml
  @startuml
  participant ZoomableLabelUI as Label
  participant ScaledHTML as HTML
  participant ScaledEditorKit as Kit
  participant ScaledStyleSheet as Styles
  participant UITools as Scale
  Label -> HTML : updateRenderer(label, text)
  HTML -> Kit : createDefaultDocument(label)
  Kit -> Styles : create with label font resolver
  Styles -> Scale : read font scale for text
  Kit -> Scale : read font scale for body rule
  HTML --> Label : rendered document
  @enduml
  ```

  - `NodeHtmlLayoutTest` launches four JVMs: two rendering cases at
    1× and 1.5×. Each sets the default before `UITools` initializes and
    sets the shared unit factors. The label-specific document path does
    not use the tooltip editor kit's explicit font scale.
  - The first focus timeout followed the startup check. Thirteen had
    occurred before the node layout checks. Three failures reported no
    focused window or focus owner. Timing does not establish which
    process, test or desktop event caused the focus loss.
  - The two launchers are the only direct Java launches found in
    `src/test`. The script plugin's separate `docletTest` task invokes
    the JDK's `javadoc` tool. It belongs to `check`, not `test`.
  - `README.md`, `ai-specs/how-to-build.md` and the architecture decisions
    do not define a Swing test lifecycle. There is no project glossary
    or living document list.
- **Analysis:**
  - Keep one task because isolation is only demonstrated when the
    affected tests share a worker and work in either order.
  - Remove the launchers rather than working around lost focus so that
    the checks exercise the same environment as their neighbors.
  - Check Swing defaults around the menu acceptance test's real startup
    because the contract concerns observable changes to Swing, not
    which test loads a class first.
  - Keep the three builder unit tests independent of startup because
    they exercise individual components, not application integration.
- **Design:**

  ```plantuml
  @startuml
  participant "Gradle test worker" as Worker
  participant "Swing event queue" as Swing
  participant FreeplaneHeadlessStarter as Starter
  participant Controller
  participant PhaseProcessor as Menu
  participant "Window under test" as Window
  Worker -> Swing : capture defaults and start observing changes
  Worker -> Starter : createController()
  Starter -> Controller : install headless services
  Worker -> Starter : createModeControllers(controller)
  Worker -> Starter : createFrame() without requesting exit
  Worker -> Swing : drain events and verify startup invariants
  Worker -> Menu : build the mind map menu from XML
  group Always, including failed setup or assertion
    Worker -> Starter : stop started services
    Worker -> Swing : release owned resources and drain pending work
    Worker -> Worker : restore prior state and check for leaks
  end
  Worker -> Swing : start independent focus check
  Swing -> Window : show and request normal keyboard focus
  Window --> Swing : focus acquired before interaction
  @enduml
  ```

  - Remove both process launchers, classpath assembly, test entry
    points, temporary logs, exit codes and completion markers.
    Propagate startup and rendering failures to the calling test with
    their original cause. Cleanup errors must not mask that cause.
  - Delete `HeadlessFreeplaneRunnerTest`. Replace static startup in
    `HeadlessFreeplaneRunner` with an explicit lifetime owned by
    `MenuBuilderAcceptanceTest`. Move the work from its static initializer
    and class setup into the test. Use a temporary Freeplane user
    directory, normal non-exit options and default filter conditions.
    Never change the worker's display mode.
  - Initialize Swing before constructing the starter. Compare the
    installed look and feel by identity, `EditorPane.font` by value and
    Freeplane's `UIManager` listener set by membership. Observe every
    `lookAndFeel` event during startup so even a temporary switch fails.
    Check before menu construction and cleanup. Remove the observer in
    all cases. Do not start Freeplane a second time for these checks.
  - Remove the static startup blocks from `JMenuItemBuilderTest`,
    `JToolbarComponentBuilderTest` and `MenuBuildProcessFactoryTest`.
    Supply their component dependencies locally; do not rely on the
    acceptance test having run.
  - Preserve the exact prior controller, system properties (including
    absence), locale, streams, logging handlers, exception handler and
    thread context class loader. Release only resources created during
    the case. Remove its observers, stop its timers and dispose its
    windows on the Swing event dispatch thread. Do not repair a theme
    change by reinstalling the previous look and feel.
  - Give each scale fresh node, label and map state. Exercise the
    production HTML renderer, font resolution, unit conversions, layout,
    painting and hit testing on the event dispatch thread. Do not change
    the worker's shared scaling defaults or replace production conversions
    with expected values calculated in a test.
  - Verify each affected class independently and exercise both orders
    in a display-enabled worker. Use an explicit ordered suite for
    verification only, not the order of Gradle filters. Surround the
    menu acceptance and rendering cases with actual focus checks. Run
    the builder unit tests before and after the acceptance case and
    repeat the scale cases in reverse. Compare the observed
    order and results, then rerun the full Gradle test suite on Java 21
    on `1.13.x`. Check that all modules ran and that all 29 previously
    failing cases reached their original assertions.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **-** `HeadlessFreeplaneRunnerTest`
      - **-** `startingFreeplaneLeavesSwingDefaultsUnchanged`: remove
        the separate process and first-load requirement. The four
        Swing assertions move to `MenuBuilderAcceptanceTest.test`.
    - **±** `MenuBuilderAcceptanceTest`
      - **±** `test`: after real headless startup and pending Swing events,
        require zero look and feel switches, the same installed instance,
        equal `EditorPane.font` and unchanged Freeplane listeners. Build
        the real mind map menu from XML with the active mode and require
        a populated menu. Check restoration of the worker's controller,
        properties (including absence), locale, streams, logging and
        exception handlers, context loader, listeners and displayable
        windows in cleanup, including when setup or an assertion fails.
        Preserve the original failure.
    - **±** `JMenuItemBuilderTest`
      - **=** `paintsDisabledIconsAcrossMenuBuilders`: disabled icons
        render at 125% and hidden icons stay hidden without startup.
    - **±** `JToolbarComponentBuilderTest`
      - **=** `createsToolbarButtonWithAction`: the toolbar owns the
        button and the button retains the supplied action.
    - **±** `MenuBuildProcessFactoryTest`
      - **=** `ifProcessOnPopupIsSet_delayesActionProcessing`: building
        a deferred submenu does not request its action.
    - **±** `NodeHtmlLayoutTest`
      - **±** `paintsNoteBackgroundOutsideIconArea`: at 1× and 1.5×
        display scale and 1× and 1.5× zoom, opaque and translucent fills
        start after the scaled icon, inside the gap, and reach the right
        and bottom edges. A link pixel hits the URL; a point outside
        does not.
      - **±** `keepsRenderedLinksClickableAtDifferentScales`: at both
        display scales and 0.75×, 1× and 1.5× zoom, 240 points become
        240 or 360 logical pixels, while 240 pixels remain 240 before
        zoom. Check line starts, text bounds and hits on and outside
        the painted link with and without the wider image. Preserve
        the image size tolerance and position below the text.
      - **+** `keepsDisplayScaleLocalToEachRendering`: compare the
        rendered font at both scales, repeat the first scale and require
        identical geometry. Check that the worker's default scaler and
        unit factors remain unchanged, including on assertion failure.
    - **=** `BookmarkTooltipTest`
      - **=** `scrollsAWideNoteAboveTheBookmark`: acquire focus and
        scroll to the far image edge above the bookmark.
    - **=** `StylesPanelAssignmentTest`
      - **=** `clickingPanelFocusesAndRevealsCurrentStyle`: start with
        focus outside the panel and reveal the current style on click.
    - **=** `StylesPanelLocalModificationTest`
      - **=** `showsTooltipDirectlyAboveBadge`: focus the list and
        verify tooltip placement relative to the badge.
    - **=** `StylesPanelPreviewTest`
      - **=** `expandsBelowTheBorderWithoutMovingTheRowControls`: expand
        the preview without shifting controls.
      - **=** `scrollsWideContentInAClippedPreviewSection`: reach the
        clipped content by scrolling after hover.
    - **=** `NodeTooltipTest`
      - **=** `keepsFocusOnHoverAndAllowsCopyingSelectedTextOnClick`:
        hover preserves focus and clicking permits selection and copy.
    - **=** `AttributeTooltipTest`
      - **=** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`:
        the final character is reachable by vertical scrolling alone.
