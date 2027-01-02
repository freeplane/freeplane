# Task: Keep browser automation out of regular builds

- **Task Identifier:** 2026-12-29-browser-automation
- **Scope:** Keep dynamic SVG browser automation out of regular builds.
  Review all 50 scenarios in `DynamicSvgBrowserTest`. Cover Freeplane
  logic in the regular suite. Aim for 4–6 independent, opt-in browser
  workflows, guided by distinct integration risks rather than a quota.
- **Motivation:** Browser windows took focus and intercepted keyboard
  input during a build, making the developer's desktop unusable. The
  Selenium fixture attempts a fresh session per scenario for Chrome,
  Firefox, Safari and Edge. Which of the 200 cases run depends on the
  installed drivers, not on the developer choosing to run browser tests.
- **Constraints:**
  - Neither ordinary builds nor automated verification may take focus,
    intercept desktop input or require an idle workstation. Do not rely
    on timing, focus restoration or the absence of installed drivers.
  - Refactor hard-to-test logic before writing replacement tests. Exercise
    the code shipped in the export, not a second implementation in tests.
  - Preserve export behavior and account for each existing check. Do not
    treat skipped tests as coverage or suppress unexpected failures.
- **Analysis:**
  - Group related interactions into one workflow because each new
    browser session repeats costly setup and export work.
  - Preserve distinct behavior rather than replacing tests one for one
    because existing tests may already cover the same decision.

## Subtask: Make browser execution an explicit choice

- **Status:** review
- **Scope:** Separate browser automation from `gradle build`,
  `gradle check` and regular test tasks, including the SVG module's
  `test` task. Keep non-browser tests running by default. Provide and
  document a separate invocation for headless Firefox only. Verify
  that regular tasks cannot launch browsers even when drivers are
  available. Never fall back to a visible browser.
- **Motivation:** Developers need a safe default build immediately,
  independently of how long it takes to replace individual scenarios.
- **Scenario:** A developer runs a build with browser drivers installed
  and continues typing in another application. No browser starts. Only
  a separate, deliberate request can run browser checks, and it cannot
  take over the developer's desktop.
- **Briefing:** The regular SVG tests also supply map fixtures and
  resources used to create the local HTML files for browser checks.
- **Research:**

  ```plantuml
  @startuml
  [build] --> [check]
  [check] --> [test]
  [test] --> [SVG test classpath]
  [SVG test classpath] --> [Selenium]
  [Selenium] --> [Local browser driver]
  @enduml
  ```

  The only Selenium imports in the SVG test sources are in
  `DynamicSvgBrowserTest`. Its setup looks for a driver on the process
  path before each scenario. It does not request headless operation.
  The fixture treats all driver startup exceptions as unmet prerequisites.
  The tests send keys and pointer actions and resize the browser window.
  The browser checks reuse helpers from the ordinary SVG test output.

  The script plugin supplies a precedent for a separate Gradle test
  source set, but connects it to `check`. The SVG browser task must not
  have that connection. The project build guide covers Gradle invocation;
  no README or architecture decision specifies a browser policy.
- **Analysis:**
  - Isolate browser sources and Selenium from the ordinary test
    classpath so that regular builds cannot discover browser tests.
  - Use headless Firefox only so that opting in does not start four
    browsers or open a visible window.
  - Move the existing scenarios unchanged in this first step so that
    build isolation can be verified independently of consolidation.
- **Design:**

  ```plantuml
  @startuml
  [build] --> [check]
  [check] --> [test]
  [test] --> [Regular SVG classes and resources]
  [browserTest] --> [Regular SVG classes and resources]
  [browserTest] --> [Browser classes and Selenium]
  [Browser classes and Selenium] --> [Headless Firefox]
  @enduml
  ```

  In `freeplane_plugin_svg`, move `DynamicSvgBrowserTest` into
  `src/browserTest/java` in the same package. Give the new source set
  access to the regular test output, dependencies and core resources.
  Move Selenium to `browserTestImplementation`. The separate Gradle
  `Test` task must discover only the browser source set's classes.
  Do not attach it to any regular lifecycle task.

  Remove the parameterized browser selection and other driver paths.
  In `openNativeExportInActualBrowser`, require an executable
  `geckodriver` on the path and pass `-headless` to Firefox. Keep
  certificate checks and existing cleanup. Report missing prerequisites
  clearly and let startup failures fail the explicit run rather than
  turning them into skipped cases.

  Verify the regular task graphs and classpaths without starting a
  browser. Compile the isolated sources and compare the scenario names
  before and after the move. Compilation does not count as a browser run.
  - **Living documents:** Update `ai-specs/how-to-build.md` for developers
    with the safe defaults, prerequisites and explicit invocation
    `gradle :freeplane_plugin_svg:browserTest`.
- **Test specification:**
  - **Automated tests:**
    - **=** `DynamicSvgDocumentTest`
      - **=** `writesOneSelfContainedUtf8HtmlFileFromCrlfTemplate`:
        ordinary tests still produce a self-contained export without
        access to Selenium.
    - **=** `ExportDynamicSvgTest`
      - **=** `registersHtmlExportWithoutReplacingExistingExports`:
        the ordinary suite retains the export fixtures and resources.
    - **±** `DynamicSvgBrowserTest`
      - **=** `opensLocallyWithInitialFolding`: the opt-in smoke case
        opens the local export and checks the initial folding state.
        Live browser verification requires a separate explicit request.

## Subtask: Test exported map behavior without launching a browser

- **Status:** review
- **Scope:** Review the 50 scenarios by name. Group overlapping checks
  by behavior and identify existing coverage. Remove duplicates, add
  focused tests only for gaps and record which risks need a browser.
  For mixed scenarios, separate decisions from real interactions.
  Refactor the exported JavaScript before testing folding, search,
  navigation, selection, notes, validation, geometry and zoom directly
  with Node.js in the regular Gradle build. Keep export and serialization
  checks in Java.
- **Motivation:** A browser failure can prevent a test from reaching
  a decision that needs only map data, explicit inputs and view state.
- **Constraints:** Use the built-in `node:test` runner and
  `node:assert/strict`. Do not add npm dependencies, a bundler or a
  simulated DOM. Node.js is a test tool, not a requirement for using
  Freeplane or opening an exported file.
- **Briefing:** The export contains map data, embedded artwork and a
  script. Java writes the document. The script validates it, manages
  interaction and draws into the browser's page.
- **Research:**

  ```plantuml
  @startuml
  [ExportDynamicSvg] --> [DynamicSvgDocument] : map data
  [DynamicSvgDocument] --> [Local HTML file] : validate and write
  [dynamic-svg.html] --> [Local HTML file] : inline script
  [Local HTML file] --> [validateManifest] : read embedded data
  [validateManifest] --> [Interactive map] : valid input
  [Interactive map] --> [Browser DOM] : events and layout
  @enduml
  ```

  Each method starts a browser and opens a default export. Several
  immediately export a different map and open that instead. The cost
  is not just the number of methods: a single validation loop loads
  multiple pages. Build only the fixture each workflow actually needs.

  Coverage review of all 50 methods in `DynamicSvgBrowserTest`, grouped
  by primary purpose. The first two groups need no separate browser
  scenario. The other six are candidate workflows, not lists of methods
  to concatenate. Each group distinguishes current coverage from checks
  still needed before the original cases can be removed.

  **Validation without page loads**

  - `rejectsInvalidMapBackgroundColorInTheBrowser`
  - `rejectsInvalidEdgeColorsInTheBrowser`
  - `rejectsInvalidNoteFieldsInTheBrowser`
  - `rejectsInvalidLinkIconBoundsInTheBrowser`
  - `rejectsInvalidZoomPercentagesInTheBrowser`

  The Java writer already rejects invalid fields. See
  `rejectsInvalidManifestBeforeReplacingDestination` in
  `DynamicSvgDocumentTest`.
  It does not execute the reader. Exercise the shipped JavaScript
  `validateManifest` directly for colors, simulated edges, note fields,
  icon bounds and zoom. Keep rejection before rendering as a distinct
  check: exercise the initialization boundary with a render callback
  that must not run. Do not copy the validator into the tests.

  **Viewport calculations without page loads**

  - `positionsRootProportionallyToVisibleMapBounds`
  - `showsDistinctZoomPercentagesInAscendingOrder`
  - `supportsTheFullFreeplaneZoomRange`

  Cover proportional placement, centered fallback, sorted unique zoom
  choices and limits of 1% and 3200% with explicit inputs. The template's
  `initialPan` reads the current scale and `zoomTo` mutates the view.
  Separate calculation from rendering first. Use one real viewport in
  the exploration workflow to check that the result reaches the screen.

  **Explore a local map**

  - `opensLocallyWithInitialFolding`
  - `displaysTheExportedMapBackgroundColor`
  - `foldControlsUpdateTheRenderedMap`
  - `collapsesAllFromMixedFolding`
  - `opensAtTheExportedZoom`
  - `indicatesTheActiveZoomPercentage`
  - `zoomPercentageButtonsPreserveTheViewportCenter`
  - `panZoomAndFitUpdateTheRenderedViewport`

  The exporter already checks initial folds, rounded zoom and background
  opacity. Test root and always-unfolded exceptions, mixed folding, query
  preservation and zoom anchoring directly. In Firefox open a local file,
  check the painted background and initial view, toggle by click and key,
  then pan, zoom and fit. Check the pressed button and visible result
  after each action. Check for page errors and unintended network loads
  without opening a separate file for each property.

  **Find and reveal a result**

  - `searchFindsTextAndDetailsInsideFoldedBranches`
  - `searchDoesNotFindHiddenDetails`
  - `navigatesMatchesInBothDirectionsFromTheToolbar`
  - `clearsSearchFieldOnReload`
  - `searchSelectsNodesAndUpdatesTheirNotes`
  - `keepsToolbarButtonsStationaryWhenStatusTextChanges`
  - `findsOutlinedNodeByItsOriginalText`
  - `findsNodesWhenArtworkTextIsDrawnAsShapes`

  Existing exporter tests distinguish displayed and hidden details.
  Check query matching, wraparound, empty results and ancestor expansion
  without a browser. Both outlined-text cases search by the original
  label. Keep their distinct export inputs (font fallback and forced
  shapes) in direct export checks. Search one folded outlined result in
  Firefox, use previous, next and Enter, verify centering, selection,
  accessible controls, stable toolbar and synchronized notes, then reload
  and check that the search state clears.

  **Follow a link in a moved export**

  - `internalLinksRevealAndCenterTargets`
  - `selectsLinkedNodesWithoutFollowingLinks`
  - `usesPaintedLinkIconsAndAddsOnlyMissingIcons`
  - `preservesBrowserNavigationForOtherLinks`
  - `relativeLinksWorkAfterMovingTheDirectoryTree`
  - `opensTargetNodeInAnotherExport`
  - `keepsInitialViewWhenLinkedNodeIsNotExported`

  Existing exporter checks cover painted icon bounds, rewriting local
  links and preserving other destinations. Check fragment decoding,
  unknown and excluded IDs, and icon placement decisions directly.
  In Firefox distinguish selecting artwork from activating a link.
  Check keyboard activation, same-map reveal, native link handling
  and relative navigation to a second moved file with a fragment.
  Verify the target's selection and note, then return to the source.

  **Read notes while navigating**

  - `placesTheNotePanelUsingTheExportedPosition`
  - `sizesTheNotePanelWithoutUsingNoteContent`
  - `updatesTheNotePanelWhenNodesAreClicked`
  - `leavesSelectionUnchangedWhenPanningOrFolding`
  - `rendersMarkdownAndLatexNotesInALocalExport`
  - `omitsTheNotePanelWhenNoExportedNodeHasANote`
  - `keepsNoteMarkupReadOnly`

  Java checks note scope, position and rendering fallback. Check
  size choices, position rules, absence of notes and selection state
  directly. Keep real resizing, scrolling, hiding and restoring the map,
  selection through folding, shadow DOM formatting, decoded formula
  images and inert markup in Firefox. Use a no-note map in the exploration
  workflow for the missing panel, not another browser session.

  **Inspect connections after folding**

  - `redrawsLinesAndLinearPathsWhenFoldingMovesNodes`
  - `preservesNodeAndSummaryEdgeColorsAfterFoldingAndUnfolding`
  - `drawsSimulateEdgeAsAnEdgeWithoutChangingFolding`
  - `opensWithLevel1BracketsBelowSummaryLabels`
  - `hidesEmptySummaryHelpersWithoutLosingTheirLabels`
  - `findsTheLabelOfAnOmittedHigherLevelBracket`
  - `opensWithoutSummaryBracketsFromOutlineView`

  Existing Java tests cover exported connector shapes, edge colors,
  outline mode and omitted summary groups. Check endpoint offsets, arrow
  rotation, self-links, simulated edges, bracket membership and label
  attachment with explicit coordinates and tree state. Fold and reopen
  a branch in Firefox to verify paths and brackets follow moved nodes,
  colors survive redraw and hidden endpoints leave no stale connectors.
  Retain label search for omitted helpers in direct matching checks.

  **Read and select rendered text**

  - `loadsEmbeddedFontsAndKeepsFallbackTextUsable`
  - `keepsArtworkReferencesLocalAndMapScriptsInactive`
  - `rendersEmbeddedFontsAndSharedPathsInLocalExports`
  - `keepsTextAlignedWithNodesInTheSmallerExport`
  - `clipsSharedGlyphsInDrawingCoordinates`

  Java tests already cover glyph reuse, positions, subset metrics and
  embedded bytes. Keep size comparisons and resource identifiers in
  direct checks. Compare real font loading, fallback, text selection,
  alignment and clipped shared glyphs in local SVG and HTML files in
  one session. Preserve DOM checks for local references, unique IDs and
  inactive scripts. Escaped output alone does not prove browser behavior.

  The SVG module has no dedicated JavaScript test runner. The template
  mixes pure decisions with DOM updates. Its script is embedded in the
  exported file and hashed by `DynamicSvgDocument.scriptPolicy`. The
  build guide covers Gradle; no project glossary or architecture decision
  defines a JavaScript test runtime.
- **Analysis:**
  - Have Gradle provision a pinned Node.js runtime and run the JavaScript
    tests automatically so that developers do not need a separate local
    installation or a second test command.
  - Import the production JavaScript directly in tests and embed that
    same source in the self-contained HTML so that tests cannot drift
    from the shipped logic. Do not extract functions from generated HTML.
    Compute the content security policy hash from the final inline script.
  - Pass data and measured dimensions into the logic so that tests can
    verify decisions without imitating browser layout. Reserve actual
    rendering and event handling for the opt-in Firefox workflows.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  class "<plain>**±**</plain> DynamicSvgDocument" as DynamicSvgDocument {
    ~ <plain>**±**</plain> write(destination: Path, template: String): void
  }
  @enduml
  ```

  ```plantuml
  @startuml
  component "dynamic-svg.html" as template
  component "dynamic-svg-logic.js" as logic
  [DynamicSvgDocument] --> template : load viewer
  [DynamicSvgDocument] --> logic : inline before hashing
  [javascriptTest] --> logic : load directly with Node.js
  [test] --> [javascriptTest]
  @enduml
  ```

  In the SVG module, use the Gradle Node plugin to provision Node.js
  26.14.0 for `javascriptTest`. Run the built-in test runner without an
  npm installation. Make the ordinary `test` task depend on it. Do not
  add a dependency on Selenium or a browser task.

  Move manifest validation and tree preparation into `startViewer`.
  Invoke the renderer only after validation. Keep one classic inline
  script, with the same production functions available as CommonJS
  exports to Node. Insert the source before normalizing line endings
  and calculating the script policy.

  Keep node state, grouping, layout and folding independent of SVG
  elements. Resolve fragments and reveal ancestors using the node
  index. Let search use exported text and prepared note text. Pass in
  the selected node, available notes, panel size and measured bounds.
  Calculate link bounds, connector paths, arrows, root placement and
  zoom in the shared source. Keep sanitization, measurement, event
  handling, painting and font loading in the HTML adapter.

  After direct checks pass, remove the eight separate browser cases
  for validation and viewport calculations and their unused helpers.
  Keep the toolbar order and title checks in the active zoom scenario.
  Compile the browser sources without opening Firefox.
  - **Living documents:** Explain the managed test runtime and the
    focused JavaScript command in `ai-specs/how-to-build.md`.
- **Test specification:**
  - **Automated tests:**
    - **+** `dynamic-svg.test.cjs`
      - **+** `rejectsInvalidBackgroundColors`
      - **+** `rejectsInvalidEdgeColors`
      - **+** `rejectsInvalidSimulatedEdges`
      - **+** `rejectsInvalidNotes`
      - **+** `rejectsInvalidLinkIcons`
      - **+** `rejectsInvalidZoom`
      - **+** `rejectsBeforeRendering`
      - **+** `positionsRootUsingVisibleBounds`
      - **+** `centersRootWhenSpaceIsLimited`
      - **+** `offersDistinctSortedZoomLevels`
      - **+** `clampsZoomToFreeplaneLimits`
      - **+** `preservesZoomAnchor`
      - **+** `foldsOnlyEligibleBranches`
      - **+** `findsFoldedTextAndPreparedNotes`
      - **+** `wrapsSearchInBothDirections`
      - **+** `clearsMissingMatches`
      - **+** `revealsOnlyAncestors`
      - **+** `resolvesOnlyExportedFragments`
      - **+** `selectsNotesByNode`
      - **+** `sizesNotesIndependentlyOfContent`
      - **+** `usesPaintedOrFallbackLinkBounds`
      - **+** `rotatesLineArrows`
      - **+** `omitsArrowsForCoincidentEndpoints`
      - **+** `keepsBendsRelativeToEndpoints`
      - **+** `anchorsSelfLinks`
      - **+** `routesSimulatedEdges`
      - **+** `attachesSummaryLabelsToVisibleGroups`
    - **±** `DynamicSvgDocumentTest`
      - **±** `writesOneSelfContainedUtf8HtmlFileFromCrlfTemplate`:
        verify that the exact normalized logic is inside the hashed script.
    - **±** `DynamicSvgBrowserTest`
      - **±** `indicatesTheActiveZoomPercentage`: retain toolbar checks.
      - **-** `rejectsInvalidMapBackgroundColorInTheBrowser`
      - **-** `rejectsInvalidEdgeColorsInTheBrowser`
      - **-** `rejectsInvalidNoteFieldsInTheBrowser`
      - **-** `rejectsInvalidLinkIconBoundsInTheBrowser`
      - **-** `rejectsInvalidZoomPercentagesInTheBrowser`
      - **-** `positionsRootProportionallyToVisibleMapBounds`
      - **-** `showsDistinctZoomPercentagesInAscendingOrder`
      - **-** `supportsTheFullFreeplaneZoomRange`

## Subtask: Keep a small browser suite for rendering and interaction

- **Status:** review
- **Scope:** Consolidate browser-only checks into representative workflows
  against real exported files in headless Firefox:
  - Explore a map by folding, panning, zooming and fitting it.
  - Find a match, reveal its folded ancestors and inspect its note.
  - Follow internal and relative links and return to the original map.
  - Read rich notes, resize the panel and return to the map.
  - Check connectors and summaries after layout changes.
  - Read and select text with embedded fonts and clipped glyphs.
- **Motivation:** Browser integration deserves direct verification, but
  repeating setup for each assertion makes the suite expensive.
- **Constraints:** Use one fresh browser session per workflow. Check
  each meaningful step with a diagnostic that identifies the failure.
  Do not combine unrelated checks to hit the target count. Release
  sessions even on failure, distinguish missing prerequisites from
  failures and document the retained coverage and safe invocation.
- **Briefing:** The regular suite now exercises the exported JavaScript
  directly. This subtask is about what a reader can see and do with a
  local file, not another set of checks for the same calculations.
- **Research:**

  ```plantuml
  @startuml
  participant "Headless Firefox" as browser
  participant Freeplane
  participant "Local files" as files
  loop 42 sessions
    Freeplane -> files : Export default map
    browser -> files : Open default HTML
    opt Different map needed
      Freeplane -> files : Export another map
      browser -> files : Open replacement
    end
  end
  @enduml
  ```

  `DynamicSvgBrowserTest.openNativeExportInActualBrowser` sets up
  branches, summaries, links and icons before the individual method
  chooses its inputs. Even the font comparisons build the default map.
  `open` records page errors, but some methods navigate directly.
  `closeBrowserAndMap` releases the driver and the map in separate
  cleanup paths.

  The six remaining groups in the preceding coverage review account
  for all 42 methods. In `ExportDynamicSvgTest`,
  `sharesPathsForLogicalFontsWithoutExportingExcludedContent` checks
  searchable text in both font modes. The same class checks hidden
  details, omitted summaries, outline mode and rewritten links.
  The JavaScript suite covers search, fragments, zoom, geometry and
  grouping. The build guide describes the opt-in task, not its coverage.
- **Analysis:**
  - Build each map for a particular interaction. Only navigation or
    comparison of different files justifies more than one file in a
    workflow. Do not retain 42 methods as private scenarios called
    from six wrappers.
  - Keep browser checks for rendered effects. Reuse direct tests for
    branch combinations, invalid inputs and numeric boundaries.
    Compare exported file sizes before opening the files, not through
    browser scripts.
- **Design:**

  ```plantuml
  @startuml
  participant Freeplane
  participant "Local files" as files
  participant "Headless Firefox" as browser
  loop One session for each of six workflows
    Freeplane -> files : Export only the required content
    browser -> files : Open the local file
    loop Related actions
      browser -> browser : Interact and check the visible result
      opt Follow a link or compare rendering
        browser -> files : Open the related file
      end
    end
    browser -> browser : End the session
  end
  @enduml
  ```

  Keep the existing Gradle boundary and Firefox prerequisites. In
  `DynamicSvgBrowserTest`, separate driver setup and teardown from map
  construction before rewriting the cases. Keep only the driver,
  temporary directory and cleanup in common setup and teardown.
  Use `DynamicSvgTestMap` with scoped cleanup and perform Swing work
  on the event dispatch thread. Reuse the map export, element lookup
  and geometry helpers where they express one action or observation.
  Remove unused fixture fields, helpers and imports.

  Before adjusting browser-dependent assertions, exercise the scenarios
  with Playwright MCP after explicit permission for browser work. Do
  not start a visible browser or send desktop input. Keep diagnostics
  active for every dynamic file, including linked destinations. Check
  for page errors before leaving a file and after interaction. Preserve
  local-only loading checks and distinguish export, load and interaction
  failures. Use observable readiness conditions, not sleeps or retries.

  The removed cases listed after each workflow are replaced by its
  checkpoints and the direct checks in the coverage review. Keep the
  opening case as the smoke check for browser isolation and carry its
  toolbar assertions forward from `indicatesTheActiveZoomPercentage`.
  - **Living documents:** Update `ai-specs/how-to-build.md` with the
    six workflows and how to select one by name, keeping the safe
    default and headless-only instructions.
- **Test specification:**
  - **Automated tests:**
    - **±** `DynamicSvgBrowserTest`
      - **±** `opensLocallyWithInitialFolding`: open a local map with
        mixed folding, exported color and zoom, and no note panel.
        Toggle by mouse and keyboard, expand and collapse all, then pan,
        zoom and fit. Check visible branches, initial placement, zoom
        button order, titles, pressed state and viewport center.
      - **-** `displaysTheExportedMapBackgroundColor`
      - **-** `foldControlsUpdateTheRenderedMap`
      - **-** `collapsesAllFromMixedFolding`
      - **-** `opensAtTheExportedZoom`
      - **-** `indicatesTheActiveZoomPercentage`
      - **-** `zoomPercentageButtonsPreserveTheViewportCenter`
      - **-** `panZoomAndFitUpdateTheRenderedViewport`
      - **+** `findsAndRevealsFoldedMatches`: search for outlined text,
        details and prepared note text; navigate with previous, next and
        Enter. Check selection, note updates, centering, accessible
        controls, toolbar stability, an empty result and reload.
      - **-** `searchFindsTextAndDetailsInsideFoldedBranches`
      - **-** `searchDoesNotFindHiddenDetails`
      - **-** `navigatesMatchesInBothDirectionsFromTheToolbar`
      - **-** `clearsSearchFieldOnReload`
      - **-** `searchSelectsNodesAndUpdatesTheirNotes`
      - **-** `keepsToolbarButtonsStationaryWhenStatusTextChanges`
      - **-** `findsOutlinedNodeByItsOriginalText`
      - **-** `findsNodesWhenArtworkTextIsDrawnAsShapes`
      - **+** `followsLinksAfterMovingExports`: distinguish selection from
        activating painted and fallback link icons. Check same-map
        reveal, keyboard access and native navigation without launching
        external applications. Follow a relative link in a moved tree
        to a folded target, check its note and return to the source.
      - **-** `internalLinksRevealAndCenterTargets`
      - **-** `selectsLinkedNodesWithoutFollowingLinks`
      - **-** `usesPaintedLinkIconsAndAddsOnlyMissingIcons`
      - **-** `preservesBrowserNavigationForOtherLinks`
      - **-** `relativeLinksWorkAfterMovingTheDirectoryTree`
      - **-** `opensTargetNodeInAnotherExport`
      - **-** `keepsInitialViewWhenLinkedNodeIsNotExported`
      - **+** `readsNotesWhileNavigating`: select a note, resize and scroll
        the panel, hide and restore the map and change selection.
        Check side and stacked layouts, preserved selection through
        panning and folding, Markdown, decoded formula images and inert
        markup. The opening workflow covers absence of the panel.
      - **-** `placesTheNotePanelUsingTheExportedPosition`
      - **-** `sizesTheNotePanelWithoutUsingNoteContent`
      - **-** `updatesTheNotePanelWhenNodesAreClicked`
      - **-** `leavesSelectionUnchangedWhenPanningOrFolding`
      - **-** `rendersMarkdownAndLatexNotesInALocalExport`
      - **-** `omitsTheNotePanelWhenNoExportedNodeHasANote`
      - **-** `keepsNoteMarkupReadOnly`
      - **+** `redrawsConnectionsAfterFolding`: fold and reopen a branch.
        Check visible paths, arrows, simulated edges, edge colors,
        bracket placement and labels as nodes move. Hidden endpoints
        leave no stale connections or visible helper artwork.
      - **-** `redrawsLinesAndLinearPathsWhenFoldingMovesNodes`
      - **-** `preservesNodeAndSummaryEdgeColorsAfterFoldingAndUnfolding`
      - **-** `drawsSimulateEdgeAsAnEdgeWithoutChangingFolding`
      - **-** `opensWithLevel1BracketsBelowSummaryLabels`
      - **-** `hidesEmptySummaryHelpersWithoutLosingTheirLabels`
      - **-** `findsTheLabelOfAnOmittedHigherLevelBracket`
      - **-** `opensWithoutSummaryBracketsFromOutlineView`
      - **+** `readsTextAndSharedGlyphsLocally`: check local SVG and HTML
        rendering, clipped glyphs, unique local references and inactive
        artwork scripts. Compare selection and alignment with full and
        subset fonts. Check the visible warning and usable text when
        a font cannot load.
      - **-** `loadsEmbeddedFontsAndKeepsFallbackTextUsable`
      - **-** `keepsArtworkReferencesLocalAndMapScriptsInactive`
      - **-** `rendersEmbeddedFontsAndSharedPathsInLocalExports`
      - **-** `keepsTextAlignedWithNodesInTheSmallerExport`
      - **-** `clipsSharedGlyphsInDrawingCoordinates`
  - **Automated checks:**
    - Compile with `gradle :freeplane_plugin_svg:browserTestClasses`.
      Verify exactly six independent JUnit cases remain and no regular
      build, check or test graph selects browser execution.
    - Only on explicit request, run the opt-in suite and check that
      all six workflows pass without skips or exception traces. This
      includes the deferred smoke and zoom toolbar checks.
