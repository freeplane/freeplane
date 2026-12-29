# Task: Make tests reliable without desktop focus or exception traces

- **Task Identifier:** 2026-12-29-reliable-tests
- **Scope:** Replace the focus-dependent node and attribute tooltip tests
  and eliminate the causes of exception traces in the December 29
  `:freeplane:test` run. Check whether each affected test initializes
  only the state it needs and finishes its work before releasing that
  state. Preserve Freeplane's behavior and production diagnostics.
- **Motivation:** In the Java 21 macOS run of `gradle build --info`,
  16 of 1,222 tests failed before exercising the intended behavior.
  Another 31 exception traces appeared outside the failed assertions.
  Some tests deliberately trigger failures. Others encounter null
  dependencies or leave exceptions on the Swing event thread. Incomplete
  initialization may explain some traces, but the log does not establish
  a single cause. A passing test that takes the wrong failure path gives
  false confidence.
- **Constraints:**
  - Refactor the relevant legacy code before adding coverage. Test
    Freeplane decisions directly. Keep integration tests only where
    the interaction itself matters.
  - Do not test the window system or keyboard focus. Do not rely on
    desktop activation, real-time waits, test order, retries or skips.
  - Do not filter logs, redirect output, mute exceptions or accept a
    stack trace as routine test output. Keep unexpected failures visible.
    Preserve coverage of failure handling and recovery.
  - Verify each affected group independently and together with related
    tests. Check both the assertions and the unfiltered output. A passing
    result with a logged or uncaught exception is not sufficient.
- **Briefing:** The Freeplane module shares one Swing event queue between
  tests. Node text and an attribute table can belong to the same node
  view. An attribute cell is identified by its table, row and column.
- **Analysis:**
  - Refactor before extending tests so that checking one decision does
    not require starting unrelated application services.
  - Keep diagnostics visible because a fallback can make a test pass
    even when its intended path never ran.

## Subtask: Test tooltip decisions without opening windows

- **Status:** review
- **Scope:** Refactor `NodeTooltipManager` to separate hover, replacement,
  dismissal and placement decisions from Swing window and timer handling.
  Exercise those decisions with explicit events, elapsed delays and screen
  bounds. Replace the corresponding popup tests in `NodeTooltipTest` and
  `AttributeTooltipTest`. Cover movement between cells and components,
  cancellation, unavailable replacements and retention of the current
  tooltip.
- **Motivation:** The shared setup requires a button to acquire focus.
  Even without that assertion, the manager checks for a focused window
  and a visible component. Actual timer delays also make the result
  depend on when the event queue runs.
- **Scenario:** A reader crosses attribute cells to reach a node tooltip.
  The original stays in place. Pausing in another cell for the full delay
  replaces it only if the cell still lies under the pointer and has
  content and space. Leaving the node or dismissing the tooltip cancels
  the old interaction.
- **Constraints:** Keep the application's focus checks and popup behavior.
  Do not duplicate the decision logic in a test implementation.
- **Briefing:** `NodeTooltipManager` serves registered Swing components.
  Its initial delay also applies to replacements. The exit timer checks
  whether the current popup still belongs on screen.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.view.swing.map {
    class NodeTooltipManager {
      - displayed: Hover
      - pending: Hover
      + hideTipWindow(): void
      - initiateToolTip(event: MouseEvent): void
    }
    class "NodeTooltipManager.Hover" as Hover {
      ~ component: JComponent
      ~ event: MouseEvent
      ~ isUnderPointer(): boolean
    }
    NodeTooltipManager *-- Hover : tracks
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant JComponent as Source
  participant NodeTooltipManager as Manager
  participant Timer
  participant JPopupMenu as Popup
  Source -> Manager : move pointer
  Manager -> Manager : check focus and select target
  Manager -> Timer : restart delay
  Timer -> Manager : delay elapsed
  Manager -> Source : check visibility and read text
  Manager -> Manager : check focus and compute bounds
  Manager -> Popup : show
  @enduml
  ```

  The node and attribute tests use real windows and event-loop waits to
  check decisions made before popup display. The README describes Swing
  support; no project glossary or related architecture decision was found.
- **Analysis:**
  - Use the identity of the pending hover to schedule the delay because
    moving inside the same cell must not start another wait.
  - Keep desktop state outside the decision logic so that elapsed delays
    and pointer positions can be supplied directly.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.view.swing.map {
    class "<plain>**±**</plain> NodeTooltipManager" as Manager {
      - <plain>**-**</plain> displayed: Hover
      - <plain>**-**</plain> pending: Hover
      + <plain>**±**</plain> hideTipWindow(): void
      - <plain>**±**</plain> initiateToolTip(event: MouseEvent): void
    }
    class "<plain>**-**</plain> NodeTooltipManager.Hover" as OldHover
    class "<plain>**+**</plain> TooltipHover" as Hover {
      ~ <plain>**+**</plain> move(\nevent: MouseEvent,\npopupShowing: boolean,\nenabled: boolean\n)\n: void
      ~ <plain>**+**</plain> leave(component: Component): void
      ~ <plain>**+**</plain> cancel(): void
      ~ <plain>**+**</plain> dismiss(): void
      ~ <plain>**+**</plain> afterDelay(menuOpen: boolean, pointer: Point): String
      ~ <plain>**+**</plain> show(target: Target, bounds: Rectangle): boolean
      ~ <plain>**+**</plain> displayed(): Target
      ~ <plain>**+**</plain> pending(): Target
      {static} ~ <plain>**+**</plain> nodeContent(component: JComponent): JComponent
    }
    class "<plain>**+**</plain> TooltipHover.Target" as Target {
      ~ <plain>**+**</plain> component: JComponent
      ~ <plain>**+**</plain> location: Point
      ~ <plain>**+**</plain> event: MouseEvent
    }
    class "<plain>**+**</plain> TooltipPlacement" as Placement {
      {static} ~ <plain>**+**</plain> bounds(\ncomponent: JComponent,\nlocation: Point,\norigin: Point,\nsize: Dimension,\nscreen: Rectangle\n)\n: Rectangle
    }
    Manager *-- Hover : delegates decisions
    Hover *-- Target : displayed and pending
    Manager ..> Placement : computes bounds
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant NodeTooltipManager as Manager
  participant TooltipHover as Hover
  participant Timer
  participant TooltipPlacement as Placement
  participant JPopupMenu as Popup
  Manager -> Hover : move
  opt new pending target
    Manager -> Timer : restart delay
  end
  Timer -> Manager : delay elapsed
  Manager -> Hover : afterDelay
  opt eligible target with text
    Manager -> Placement : bounds
    opt space available and still pending
      Manager -> Hover : show
      Manager -> Popup : replace visible content
    end
  end
  @enduml
  ```

  Preserve the initial hover's latest event within a component. For a
  visible tooltip compare component and cell within the same node content.
  Cancel a replacement on return, exit from the candidate, invalid cell
  or entry into the popup. A different node view dismisses the old popup.
  Keep the existing guards for disabled targets, editors, menus, focus,
  visibility, selection and pointer tracking. Recheck replacement cells
  at expiry using the current local pointer. Reject stale results after
  resolving text. Do not clear the old popup until replacement succeeds.

  Compute relative bounds from the requested anchor or the existing
  above/below default. Clamp explicit node text horizontally, limit height
  to the available space and return no bounds for nonpositive space.
  Do not resize or rewrap content to shift it sideways.

  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `TooltipHoverTest`
      - **+** `waitsSeparatelyForEachRegisteredComponentOfOneNode`:
        moving back cancels a replacement; a new visit waits again.
      - **+** `doesNotReopenADismissedTooltipAfterTheDelay`: dismissal
        invalidates a delayed result.
      - **+** `dismissesTheTooltipOutsideTheSameNode`: another view of
        the same model, a child or unrelated content ends the old hover.
      - **+** `keepsTheNodeTooltipWhileCrossingCellsToReachIt`:
        entering the tooltip cancels a replacement.
      - **+** `replacesTheNodeTooltipAfterOneFullDelayInTheSameCell`:
        row and column changes restart the delay; motion within does not.
      - **+** `replacesAVisibleCellTooltipOnlyAfterStayingInAnotherCell`:
        leaving the rows invalidates the candidate.
      - **+** `keepsTheNodeTooltipWhenTheCellMovesAwayFromThePointer`:
        recheck the row at expiry.
      - **+** `delaysReplacementWhenReturningFromTheTableToNodeText`:
        retain the cell until the delay expires.
      - **+** `keepsTheNodeTooltipWhenTheCellHasNoTooltip`: no text
        leaves the same display in place.
      - **+** `keepsTheNodeTooltipWhenTheReplacementHasNoAvailableHeight`:
        no available bounds leaves the same display in place.
      - **+** `doesNotShowTooltipsWhileAMenuIsOpen`: block at expiry.
    - **+** `TooltipPlacementTest`
      - **+** `movesThePopupOnlyEnoughToFitTheScreen`: retain width,
        clamp to the right edge and limit height without changing inputs.
      - **+** `anchorsAboveOrBelowTheComponent`: respect both defaults.
    - **±** `NodeTooltipTest`: move to the same names above.
      - **-** `waitsSeparatelyForEachRegisteredComponentOfOneNode`
      - **-** `doesNotReopenADismissedTooltipAfterTheDelay`
      - **-** `dismissesTheTooltipOutsideTheSameNode`
      - **-** `keepsTheNodeTooltipWhenTheReplacementHasNoAvailableHeight`
      - **-** `movesThePopupOnlyEnoughToFitTheScreen`
    - **±** `AttributeTooltipTest`: move to the same names above.
      - **-** `keepsTheNodeTooltipWhileCrossingCellsToReachIt`
      - **-** `replacesTheNodeTooltipAfterOneFullDelayInTheSameCell`
      - **-** `keepsTheNodeTooltipWhenTheCellHasNoTooltip`
      - **-** `replacesAVisibleCellTooltipOnlyAfterStayingInAnotherCell`
      - **-** `keepsTheNodeTooltipWhenTheCellMovesAwayFromThePointer`
      - **-** `delaysReplacementWhenReturningFromTheTableToNodeText`
- **Implementation notes:**
  - **Tradeoffs:**
    - The manager checks clipping against the visible component before
      passing the local pointer to the hover logic. This keeps cell
      matching independent of ancestor layout and edge painting.

## Subtask: Verify tooltip content without desktop interaction

- **Status:** review
- **Scope:** Replace the remaining window-based checks with direct
  component tests for image scrolling, link activation, text selection
  and copying, escaped cell values and toolbar icon sizing. Remove tests
  specific to native focus transfer and remove unused window fixtures.
- **Motivation:** Even preparing an attribute cell renderer currently
  requires a focused frame. The existing offscreen rendering checks in
  `FreeplaneTooltipTest` demonstrate that layout can be checked without
  displaying a popup.
- **Scenario:** A reader scrolls to the far edge of an image, follows a
  note link, copies selected text or reads a long attribute value.
- **Constraints:** Preserve real rendering and interaction with the
  relevant control. Do not expand into the separate task Refactor
  configuration-dependent static state for testability.
- **Briefing:** The rendering tests use Swing components on the event
  thread. The same popup helpers also serve bookmark and Styles tests.
- **Research:**

  ```plantuml
  @startuml
  participant MainView
  participant AttributeTable
  participant FreeplaneTooltip as Tooltip
  participant TextualTooltipRendererFactory as Renderer
  MainView -> Tooltip : node HTML, component and map base
  AttributeTable -> Tooltip : cell HTML and map base
  Tooltip -> Renderer : content, orientation, size and scale
  @enduml
  ```

  The existing explicit screen and scale constructor supports offscreen
  layout. The README specifies no test fixture contract. No shared terms
  change.
- **Analysis:**
  - Retain real editor and renderer interactions because checking only
    the generated HTML would miss broken link hit testing or scrolling.
- **Design:** No production change. Use existing renderer inputs and
  component behavior. Remove only unused window support, retaining the
  helpers still called by bookmark and Styles tests.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `NodeTooltipTest`
      - **=** `wrapsAllSectionsAtTheAvailableTooltipWidth`: compare
        line starts at normal and increased scale.
      - **±** `showsTheRightEdgeOfAWideNoteOrDetailsImage`: paint both
        sections and scroll to the original image edge without rewrapping.
      - **+** `opensTheLinkAtTheRenderedPosition`: dispatch a click on
        rendered link text and verify its node and URI.
      - **+** `copiesSelectedNoteText`: select rendered text and export
        the selection to a local clipboard.
      - **-** `keepsFocusOnHoverAndAllowsCopyingSelectedTextOnClick`:
        keep copying above, remove focus checks.
      - **-** `makesTooltipWindowFocusableOnFirstEnterOrMove`: remove
        native window assertions.
    - **±** `AttributeTooltipTest`
      - **±** `loadsMenuIconAtToolbarHeightAfterRenderingAttributeCell`:
        prepare a real cell renderer and check the configured icon size.
      - **±** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`: check
        literal content, width and access to the last character.
      - **+** `offersTooltipsOnlyForClippedCells`: distinguish a short
        key from a long key and the values in both rows.

## Subtask: Exercise preference and map reading behavior with valid inputs

- **Status:** backlog
- **Scope:** Narrow the dependencies of the tooltip preference checks in
  `OptionPanelTest` and the partial-read failure in
  `EncryptionModelDecryptionTest`. Verify preference round trips and
  prove that the first child is read before the intended second read
  fails, without inserting any children or losing encrypted content.
- **Motivation:** Loading unrelated language controls with no configured
  locales produced eight null pointer exceptions. Three more occurred
  during map reading instead of the intended second-child failure.
  Checking only the final absence of children cannot distinguish these
  paths.

## Subtask: Keep Swing callbacks within the lifetime of their dependencies

- **Status:** backlog
- **Scope:** Trace the window-close callback with no current controller
  and the dispatch of a null runnable to their originating operations.
  Correct the ownership or initialization responsible for each failure
  and verify that no callback depends on another test's state.
- **Motivation:** Two uncaught event-thread exceptions appeared during
  `PreferencesSearchTest` and `MapViewControllerTitleTest`. The test
  running when a callback executes need not have scheduled it.

## Subtask: Verify recovery without driving unrelated application services

- **Status:** backlog
- **Scope:** Refactor and test recovery decisions in the autosave,
  browser launch, recent map, docking layout and closed map selection
  cases. Identify the intended failure in each case and distinguish it
  from fixture or library failures. Verify retry, fallback and preserved
  state directly, without running through application error reporting.
- **Motivation:** The other 18 traces came from `MFileManagerAutosaveTest`,
  `BrowserTest`, `LastOpenedListTest`, `MapViewDockingWindowsTest` and
  `MapsMenuActionTest`. Some checks even depend on a particular exception
  inside the docking library rather than just the recovered map views.
- **Constraints:** Keep checks for real data loss and incorrect recovery.
  Do not weaken production error reporting to make tests pass quietly.
