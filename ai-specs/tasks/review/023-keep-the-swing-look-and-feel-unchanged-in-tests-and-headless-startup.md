# Task: Keep the Swing look and feel unchanged in tests and headless startup

- **Task Identifier:** 2026-12-26-look-and-feel
- **Scope:** Eliminate look and feel changes by Freeplane's headless
  startup and by the `freeplane` module's tests. Keep the look and feel
  already installed in the test JVM.
- **Motivation:** On Windows, running menu and icon tests before
  `AttributeTooltipTest` changed the tooltip font from Dialog 12 to
  Tahoma 9. The text then fit in 77 pixels and the scrolling assertion
  failed. The longer tooltip sample still leaves other tests exposed
  to shared Swing defaults.
- **Scenario:** A menu test starts Freeplane without opening a window.
  A later test displays a tooltip with the same editor font it would
  have used before the menu test. Starting the graphical application
  still applies the configured look and feel and keyboard shortcuts.
- **Constraints:** Preserve graphical application behavior. Do not rely on
  test order, reset global state through reflection, or start a separate
  JVM solely to install a look and feel.
- **Briefing:** The desktop, applet and headless controllers share
  `FrameController`. Swing keeps defaults across test classes in a
  Gradle worker. The two subtasks address independent sources of changes
  to those defaults and can be verified in either order.
- **Research:** `README.md`, `ai-specs/how-to-build.md` and the existing
  architecture decisions do not prescribe Swing initialization or
  test themes. No project glossary or living document list was found.
- **Analysis:**
  - Use the installed look and feel because even restoring the previous
    object can trigger callbacks that rewrite font defaults.
  - Keep checks of Freeplane behavior independent of theme palettes so
    that tests can share a JVM without installing a theme.

## Subtask: Keep look and feel initialization in graphical startup

- **Status:** review
- **Scope:** Refactor `FrameController` so graphical startup owns system
  key binding capture and registration of the look and feel listener.
  Verify that starting `HeadlessFreeplaneRunner` leaves the installed
  look and feel and editor font unchanged and adds no such listener,
  even in a JVM with a display.
- **Motivation:** Loading a shared superclass currently changes the
  appearance of unrelated Swing controls before any window opens.
- **Constraints:** Preserve system keyboard bindings, font scaling and
  configured theme selection for desktop and applet startup. Later theme
  changes must continue to work without registering duplicate listeners.
  A check of `GraphicsEnvironment.isHeadless()` alone misses the menu
  tests running in a graphical JVM.
- **Briefing:** `FreeplaneGUIStarter` selects the theme before creating the
  desktop frame. `FreeplaneApplet` selects it before creating its view.
  Only the desktop also listens for preference changes.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package main.headlessmode {
      class FreeplaneHeadlessStarter {
        + createController(): Controller
      }
      class HeadlessUIController
    }
    package features.ui {
      abstract class FrameController {
        {static} + setLookAndFeel(lookAndFeel: String): void
      }
      class OSKeyBindingManager {
        {static} + initialize(): void
        {static} + applyToCurrentLookAndFeel(): void
      }
    }
  }
  FreeplaneHeadlessStarter ..> HeadlessUIController : creates
  HeadlessUIController --|> FrameController
  FrameController ..> OSKeyBindingManager : initializes on class load
  @enduml
  ```

  ```plantuml
  @startuml
  participant FreeplaneHeadlessStarter as Starter
  participant HeadlessUIController as Headless
  participant FrameController as Frame
  participant OSKeyBindingManager as Keys
  participant UIManager as Swing
  Starter -> Headless : construct
  group First initialization of the superclass
    Headless -> Frame : initialize class
    Frame -> Keys : initialize()
    Keys -> Swing : install system look and feel
    Keys -> Swing : capture defaults for keyboard bindings
    Frame -> Swing : register change listener
  end
  opt A later look and feel change
    Swing -> Frame : lookAndFeel event
    Frame -> Keys : applyToCurrentLookAndFeel()
    Frame -> Swing : scale default fonts
  end
  @enduml
  ```

  - `HeadlessFreeplaneRunner` starts once per class loader. Another menu
    test can start it before a regression check observes the first load.
    Its startup error handler can terminate the test worker.
  - The system defaults are captured before listener registration. The
    capture itself must not trigger Freeplane's font adjustments.
- **Analysis:**
  - Use the first explicit theme selection as the boundary because both
    graphical entry points already call it and headless startup does not.
  - Observe first startup in a fresh process because class initialization
    cannot be repeated reliably within a shared test worker.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package main {
      package application {
        class "<plain>**=**</plain> FreeplaneGUIStarter" as Desktop {
          + <plain>**=**</plain> createController(): Controller
        }
      }
      package applet {
        class "<plain>**=**</plain> FreeplaneApplet" as Applet {
          + <plain>**=**</plain> init(): void
        }
      }
      package headlessmode {
        class "<plain>**=**</plain> HeadlessUIController" as Headless
      }
    }
    package features.ui {
      abstract class "<plain>**±**</plain> FrameController" as Frame {
        {static} + <plain>**±**</plain> setLookAndFeel(lookAndFeel: String): void
      }
      class "<plain>**=**</plain> OSKeyBindingManager" as Keys {
        {static} + <plain>**=**</plain> initialize(): void
        {static} + <plain>**=**</plain> applyToCurrentLookAndFeel(): void
      }
    }
  }
  Desktop ..> Frame : selects theme
  Applet ..> Frame : selects theme
  Headless --|> Frame
  Frame ..> Keys : captures and applies bindings
  @enduml
  ```

  ```plantuml
  @startuml
  participant "Desktop or applet" as UI
  participant FrameController as Frame
  participant OSKeyBindingManager as Keys
  participant UIManager as Swing
  UI -> Frame : setLookAndFeel(lookAndFeel)
  group Once on first selection
    Frame -> Swing : getInstalledLookAndFeels()
    Frame -> Keys : initialize()
    Keys -> Swing : install system look and feel and capture defaults
    Frame -> Swing : register change listener
  end
  Frame -> Swing : select requested look and feel
  Swing -> Frame : lookAndFeel event
  Frame -> Keys : applyToCurrentLookAndFeel()
  Frame -> Swing : apply UI defaults and font scaling
  @enduml
  ```

  - Remove the static initialization block from `FrameController`.
    Guard the one-time setup against repeated and concurrent entry.
    Complete it before resolving the theme, including the recursive
    Darcula alias. Keep existing selection, fallback and error handling.
    Preserve the existing listener's response to subsequent changes.
  - Constructing a headless controller must leave the current look and
    feel, editor font and Freeplane listener registrations intact. Keep
    its existing Swing components and menu services.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `HeadlessFreeplaneRunnerTest`
      - **+** `startingFreeplaneLeavesSwingDefaultsUnchanged`:
        start a fresh Java process with the test classpath and the
        worker's display mode, using the existing scale test launch
        pattern. Initialize Swing first. Record the look and feel
        instance, `EditorPane.font` and existing Freeplane property
        listeners on `UIManager`. Observe `lookAndFeel` events while
        constructing `HeadlessFreeplaneRunner` for the first time.
        After dispatching pending events, require zero switches, the
        same instance, equal font and no new Freeplane listener.
        Remove the observer in cleanup. Require a completion marker
        and successful exit, with captured diagnostics and a timeout
        as in `StylesPanelDisplayScaleTest`. Include a display-enabled
        run so a headless-only guard cannot pass undetected.
    - **=** `MenuBuilderAcceptanceTest`
      - **=** `test`: controller and menu creation complete and the case
        executes in the Gradle worker.
    - **=** `AttributeTooltipTest`
      - **=** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`:
        the escaped value stays within the width limit and the last
        character remains reachable by vertical scrolling.
  - **Manual tests:**
    - Check the desktop and applet startup paths for theme selection
      before view creation. On the desktop check editor shortcuts
      and font scale. Change the desktop theme twice and check that
      shortcuts still work and font scaling does not accumulate. At
      a debugger breakpoint in the listener, verify one invocation
      per look and feel event. These checks exercise real graphical
      theme changes excluded from unit tests.

## Subtask: Exercise Freeplane controls with the installed look and feel

- **Status:** review
- **Scope:** Remove direct look and feel switches and the shared
  `withLookAndFeel` helpers in `SVGIconTestSupport` and
  `DisabledButtonIconTest`. Remove checks that only verify theme colors
  or appearance. Retain unit tests for Freeplane behavior, including
  preferences search, popup placement, style markers, icon sizing,
  caching and display scaling, using the installed look and feel.
- **Motivation:** Restoring the previous look and feel fires another
  Swing change event. Listeners can change shared defaults even when
  the original look and feel object is restored.
- **Constraints:** Keep this change in test code. Avoid adding production
  abstractions solely to reproduce a recording look and feel. Check
  preferences button sizing in the active layout and retain the existing
  scale checks in `StylesPanelDisplayScaleTest` without forcing FlatLaf.
- **Briefing:** The preferences and popup tests create real windows.
  Icon tests also paint into buffered images. Both use the same Swing
  defaults. Display scale tests start child processes to initialize
  scale-dependent constants before loading UI classes.
- **Research:**

  ```plantuml
  @startuml
  participant "Swing control" as Control
  participant DisabledButtonIcon as Icon
  participant CachingIcon as Source
  participant IconRaster as Raster
  participant LookAndFeel as Theme
  Control -> Icon : paintIcon
  opt Cache miss at a non-unit scale
    opt Source supports caching
      Icon -> Source : getCachedImage(scaleX, scaleY)
    end
    opt No matching image at rounded-up device size
      Icon -> Raster : render source at paint scale
    end
    Icon -> Theme : request ordinary or selected disabled artwork
  end
  Icon -> Control : paint available artwork or apply fallback
  @enduml
  ```

  - `DisabledButtonIconTest.RecordingLookAndFeel` observes source sizes
    and returns artificial artwork. Four other test classes reuse its
    installation helper. `SVGIconTestSupport` also swaps the theme and
    resets the static SVG color mapping through reflection. Its resource
    setup supplies the toolbar height to unrelated map view tests.
  - `OptionPanel` places the search button in the tab strip under
    FlatLaf and a separate bar elsewhere. Search and navigate Preferences
    specifies the FlatLaf case. Both layouts expose the same button.
    `FrameResynchronizer` operates on the frame and leaves popup creation
    to Swing.
- **Analysis:**
  - Check source painting and control behavior because the installed
    theme determines the final disabled image and may supply none.
  - Keep geometry and application-owned artwork checks because they
    can detect regressions without prescribing a theme's colors.
- **Design:**

  ```plantuml
  @startuml
  participant "Swing control" as Control
  participant DisabledButtonIcon as Icon
  participant "Source icon" as Source
  participant "Installed look and feel" as Theme
  Control -> Icon : paint disabled slot at 125%
  Icon -> Source : render on cache miss at 125%
  Icon -> Theme : request disabled artwork
  alt Artwork available
    Icon -> Icon : paint cached artwork at device resolution
  else No artwork and ordinary button
    Icon -> Source : paint original artwork
  else No artwork and menu item
    Icon -> Icon : leave icon area empty
  end
  @enduml
  ```

  - Change only test sources. Remove both `withLookAndFeel` helpers,
    `RecordingLookAndFeel`, the test setter, theme-specific parameters
    and imports, and the reflective SVG replacement-cache reset. Keep
    icon resource setup, SVG document cleanup, controller restoration,
    event dispatch and window disposal. Never install, restore or mock
    a look and feel, mutate Swing color defaults or depend on test order.
  - Keep the existing painting utilities. In `DisabledButtonIconTest`,
    replace the recording theme with a reusable `RecordingIcon` that
    records paint transforms and counts. Identify offscreen source
    renders by their zero origin and use a translated destination for
    direct paints. When a factory converts the input to an image,
    check its resulting dimensions before assigning the recording
    source to the created control. Exercise the disabled slots at a
    known origin when theme-specific insets affect whole-control
    images. Keep rendered control checks for factory wiring. Use the
    installed theme's own result for a reference image where needed.
    Distinguish source rasterization from a direct fallback paint.
  - Preserve the scale subprocesses and the existing display guards.
    Derive layout expectations from the installed control metrics.
    Do not skip a test based on the theme. Remove comparisons against a
    particular palette, forced theme transitions and artificial null
    responses. Retain fixed colors used as test inputs or SVG artwork.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `PreferencesSearchTest` — remove FlatLaf setup and restoration.
      Restore the previous controller whenever setup changed it, even
      if its previous value was null. Keep cleanup safe on a skipped
      headless run. Exercise all ten cases with the installed layout.
      - **=** `searchPreferencesButtonKeepsItsPreferredSize`: widening
        the dialog leaves the button at its preferred size. This replaces
        the earlier requirement to select FlatLaf for this check.
      - **=** `searchPreferencesTitleMatchesButtonText`: the title
        matches the button.
      - **=** `searchFromPreferencesShowsOnlyPreferences`: results stay
        scoped to preferences.
      - **=** `enterShowsPreferenceInSameDialogWithPendingEdits`: Enter
        navigates without discarding pending changes.
      - **=** `doubleClickShowsPreferenceInSameDialog`: double-click
        selects and highlights the preference in the existing dialog.
      - **=** `enterWithoutSelectedPreferenceDoesNotNavigate`: Enter
        requires an actionable result.
      - **=** `dismissingSearchReturnsWithoutNavigating`: dismissal
        leaves the active preferences tab unchanged.
      - **=** `okAppliesCloseAfterExecuteEditWhileSearchIsOpen`: OK
        saves the edit and closes both dialogs.
      - **=** `cancelClosesBothDialogsWithoutApplyingPendingEdits`:
        Cancel discards pending changes.
      - **=** `wholeWordsOnlyAffectsSearchOpenedFromPreferences`:
        whole-word filtering stays local to the preferences search.
    - **±** `FrameResynchronizerPopupFactoryTest`
      - **±** `install_preservesLookAndFeelPopupSelectionAndCoordinates`:
        parameterize only lightweight enabled and disabled. Compare
        window class, position and shared popup factory before and after
        installation. Keep the separate-window check when disabled.
    - **±** `SVGIconAccentColorTest`
      - **-** `resolvesTheSameColorAsSvgRendering`: drop the FlatLaf
        and forced light and dark palette comparisons.
      - **±** `preservesColorsWithoutAReplacement`: an unmapped color
        passes through unchanged.
    - **±** `StylesTabIconTest`
      - **±** `rendersBlueEllipseOverMagentaRoundedRectangleOnTransparentBackground`:
        keep 16-pixel overlap, fill and transparency checks.
      - **-** `usesForegroundBordersAndKeepsBothNodeFillsInLightAndDarkThemes`:
        remove the theme matrix. Retain shape coverage below.
      - **+** `keepsBothNodeFillsAndTheRoundedCorner`: verify both
        fills, visible outlines and transparent corner at 72 pixels.
    - **±** `AssignAndRemoveStyleIconTest`
      - **±** `rendersFrontPaletteAndRevertAtRowIconSize`: check the
        17-pixel dimensions. Use opacity to check the visible outline,
        dot, curve and gaps independently of the selected palette.
    - **±** `StylesPanelCurrentStyleMarkerTest`
      - **-** `drawsCurrentStyleRectangleInTheResolvedAccentColor`:
        drop the accent comparison. Keep the marker check below.
      - **+** `outlinesOnlyTheCurrentStyle`: compare the same row
        before and after moving the current style. Check all four
        edges and the unchanged background just inside and outside.
    - **±** `StylesPanelDisplayScaleTest`
      - **±** `scalesStylesTabAndFormatBadge`: keep both scale factors
        (1 and 1.5), rendered text, strokes, badges, hover targets,
        clicks and resulting style changes without installing FlatLaf.
    - **±** `DisabledButtonIconTest`
      - **±** `reusesTheDisabledImageWhenReturningToAMonitorScale`:
        paint at 1, 1.25, 2 and 1.25 again. Keep logical dimensions,
        check identical repeated output and one source rasterization
        per non-unit scale.
      - **-** `repaintsDisabledArtworkAfterTheSourceOrLookAndFeelChanges`:
        retire the forced theme change. Keep source invalidation below.
      - **+** `repaintsDisabledArtworkAfterTheSourceChanges`: replacing
        the source at the same scale updates size and paints fresh
        artwork. Include a same-size replacement to isolate identity.
      - **±** `usesTheSelectedIconAndRespectsExplicitDisabledArtwork`:
        check selected, ordinary and explicit disabled sources by
        their distinct dimensions and paint calls.
      - **±** `preservesTheExistingRenderingAtUnitScale`: compare
        installed and standard buttons and menu items at 1× under the
        active theme, including an item without an icon.
      - **±** `reusesTheSourceRasterAtTheSameScale`: prepaint a 16-pixel
        source at 1.25×. The matching 20-pixel raster avoids a second
        source render.
      - **±** `rendersTheSourceWhenTheCachedRasterDoesNotMatch`: the
        18-pixel cached image of a 15-pixel source cannot supply the
        required 19 pixels. Verify fresh renders at 1.25× and 2× and
        preservation of the original source cache.
    - **±** `ToolbarComponentProviderTest`
      - **±** `rendersDisabledUndoFromTheSvgAt125Percent`: compare the
        enabled SVG and disabled rendering with a 20-pixel reference
        from the active theme at 125%. Use the source if no disabled
        artwork is supplied.
      - **±** `paintsDisabledIconsAcrossToolbarFactories`: exercise
        large, toggle, dropdown, menu action and toolbar buttons at
        125%. Verify logical dimensions and scaled source rendering.
    - **±** `EntryPopupMenuFactoryTest`
      - **±** `paintsDisabledPopupIconsAtTheCurrentScale`: the created
        popup item rasterizes its 16-pixel icon at 125%.
    - **±** `JMenuItemBuilderTest`
      - **±** `paintsDisabledIconsAcrossMenuBuilders`: exercise action,
        checkbox, radio and submenu icons at 125%. Hidden icons cause
        no paint.
    - **±** `TranslatedElementFactoryTest`
      - **±** `paintsIconsAssignedBeforeAndAfterCreatingTranslatedControls`:
        the initial button icon and later menu icon render at 125%
        with logical sizes 16 and 12 respectively.
- **Implementation notes:**
  - **Tradeoffs:**
    - The marker test gives its list the same background for selected
      and unselected rows. This isolates the outline when comparing
      the same row before and after the assignment changes. Swing's
      shared color defaults remain untouched.
