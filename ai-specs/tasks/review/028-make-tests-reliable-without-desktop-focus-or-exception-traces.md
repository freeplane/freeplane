# Task: Make tests reliable without desktop focus or exception traces

- **Task Identifier:** 2026-12-29-reliable-tests
- **Scope:** Replace the focus-dependent node and attribute tooltip tests
  and eliminate the causes of exception traces in the December 29
  `:freeplane:test` run. Check whether each affected test initializes
  only the state it needs and finishes its work before releasing that
  state. Preserve Freeplane's behavior and production diagnostics.
- **Motivation:** In the Java 21 macOS run of `gradle build --info`,
  16 of 1,222 tests failed before exercising the intended behavior.
  Another 32 exception traces appeared outside the failed assertions.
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

- **Status:** review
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
- **Scenario:** Editing one limit preserves its chosen unit and leaves
  the other alone. When the second child cannot be read, the first is
  not inserted and the encrypted content remains available.
- **Briefing:** The preference controls and map reader are independent.
  Both tests currently initialize services outside the decision they
  verify.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources.components {
      class OptionPanelBuilder
      class OptionPanel {
        - initControls(controlsTree: DefaultMutableTreeNode): void
      }
      class QuantityProperty
      OptionPanelBuilder ..> QuantityProperty : creates length controls
      OptionPanel ..> QuantityProperty : tracks changes
    }
    package features.map {
      class EncryptionModel
      class MapReader
      EncryptionModel ..> MapReader : parses children
    }
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant OptionPanelBuilder as Builder
  participant ResourceController as Resources
  participant EncryptionModel as Model
  participant MapReader as Reader
  participant NodeBuilder as Nodes
  Builder -> Resources : read locales while loading all preferences
  Model -> Reader : read first child
  Reader -> Nodes : parse node
  Nodes -> Reader : query original reader for active tree
  @enduml
  ```

  The preferences fixture uses four full loads for two lengths. A spy
  copies the reader, but the registered node builder still uses the
  original reader. Its tree is inactive. A mismatched XML closing tag
  also reaches application logging. Its exception prints the parser
  message without a class name. The README contains no contract
  for either internal boundary. No glossary or relevant ADR exists.
- **Analysis:**
  - Use the real length declarations without constructing unrelated
    preferences so that changes to defaults and ranges remain detectable.
  - Return child read failure to the application caller so that the test
    can assert the exact cause without entering the reporting path.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources.components {
      class "<plain>**±**</plain> OptionPanelBuilder" as Builder {
        {static} ~ <plain>**+**</plain> lengthCreator(\nname: String,\ndata: XMLElement\n)\n: IPropertyControlCreator
      }
      class "<plain>**±**</plain> OptionPanel" as Panel {
        ~ <plain>**±**</plain> initControls(controlsTree: DefaultMutableTreeNode): void
        ~ <plain>**+**</plain> writeChanges(): void
      }
      class "<plain>**=**</plain> QuantityProperty" as Quantity
      Builder ..> Quantity : creates length controls
      Panel ..> Quantity : tracks changes
    }
    package features.map {
      class "<plain>**±**</plain> EncryptionModel" as Model {
        ~ <plain>**+**</plain> restoreChildren(\nmapController: MapController,\nchildXml: String[]\n)\n: Optional<Exception>
      }
      class "<plain>**=**</plain> MapReader" as Reader
      Model ..> Reader : reads before inserting
    }
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant OptionPanel as Panel
  participant IOptionPanelFeedback as Feedback
  participant EncryptionModel as Model
  participant MapReader as Reader
  participant MapController as Maps
  Panel -> Feedback : write changes and removals after valid OK
  loop each child until failure
    Model -> Reader : parse detached child
  end
  alt read failed
    Model -> Model : return cause to decrypt for logging and rejection
  else all read
    Model -> Maps : insert children in order
  end
  @enduml
  ```

  Share length creation with the XML handler and change collection with
  the dialog. Preserve validation and close order. Keep the existing
  read-only catch boundary: insertion errors must still propagate.
  Cache children and update the encrypter only after successful reads.
  Do not change encryption, password handling or XML validation.

  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `OptionPanelTest`
      - **±** `unitlessTooltipLimitsOpenAsPixelsWithoutAnEdit`: check
        real defaults, ranges and absence of writes without a dialog.
      - **±** `tooltipLimitsKeepTheirUnitsAfterSavingAndReopening`: edit
        the rendered controls, reopen and reset only the changed value.
      - **=** `okCombinesSingleAndMultiplePropertyChanges`: verify the
        dialog still applies both edits and removals.
    - **±** `EncryptionModelDecryptionTest`
      - **-** `doesNotInsertEarlierChildrenWhenLaterFragmentIsMalformed`:
        move to the same boundary to verify the parser failure itself.
      - **-** `doesNotInsertEarlierChildrenWhenLaterNodeCannotBeRead`:
        move to the child restoration boundary below.
    - **+** `EncryptionModelChildReadTest`
      - **+** `doesNotInsertEarlierChildrenWhenLaterFragmentIsMalformed`:
        require a real mismatched closing tag error, no insertion and
        preservation of the existing child and encrypted content.
      - **+** `doesNotInsertEarlierChildrenWhenLaterNodeCannotBeRead`:
        prove the first child parsed, the second read returned the exact
        injected failure and no insertion or content loss occurred.

## Subtask: Keep Swing callbacks within the lifetime of their dependencies

- **Status:** review
- **Scope:** Trace the window-close callback with no current controller
  and the dispatch of a null runnable to their originating operations.
  Correct the ownership or initialization responsible for each failure
  and verify that no callback depends on another test's state.
- **Motivation:** Two uncaught event-thread exceptions appeared during
  `PreferencesSearchTest` and `MapViewControllerTitleTest`. The test
  running when a callback executes need not have scheduled it.
- **Scenario:** Closing regular search after a preferences search stores
  the regular search configuration before releasing its resources.
  Replacing a map selects its new root without activating an inactive view.
- **Briefing:** Swing queues close notifications. A view that is not
  showing has no screen position to preserve.
- **Research:**

  ```plantuml
  @startuml
  participant CommandSearchDialog as Dialog
  participant WindowConfigurationStorage as Storage
  participant ResourceController as Resources
  participant MapView as View
  participant SwingUtilities as Swing
  Dialog -> Storage : regular search installs close listener
  Storage -> Resources : windowClosed looks up current controller
  opt map view showing
    View -> Swing : invokeLater to restore root position
  end
  @enduml
  ```

  Only regular search installs that storage listener. The fixture
  disposes its frame and removes the controller in the same event.
  In the map test, stubbing a static call with real methods calls
  `invokeLater` with the matcher's null value. Neither fixture has a
  documented external contract in the README or a project glossary.
- **Analysis:**
  - Keep the existing dialog interaction for verifying the distinction
    between regular and preferences search. Do not test window activation.
  - Verify the selection request rather than native focus transfer
    because the map view chooses the request independently of visibility.
- **Design:** No production change. Separate disposal from controller
  restoration using successive event-queue turns, including on failure.
  Use the existing non-showing replacement path without a global Swing
  mock. Do not intercept or discard queued work.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `PreferencesSearchTest`
      - **±** `wholeWordsOnlyAffectsSearchOpenedFromPreferences`: verify
        the regular dialog writes configuration to its own resources on
        close and the preferences search does not.
      - **=** `enterWithoutSelectedPreferenceDoesNotNavigate`: retain
        the non-navigation check in the same worker.
    - **±** `MapViewControllerTitleTest`
      - **±** `mapReplacementDoesNotFocusUnselectedViews`: verify the
        selection request for both view states and the selected root.
      - **=** `mapReplacementKeepsExistingViewStateResets`: keep the
        other replacement state checks.

## Subtask: Verify recovery without driving unrelated application services

- **Status:** review
- **Scope:** Refactor and test recovery decisions in the autosave,
  browser launch, recent map, docking layout and closed map selection
  cases. Identify the intended failure in each case and distinguish it
  from fixture or library failures. Verify retry, fallback and preserved
  state directly, without running through application error reporting.
- **Motivation:** The other 18 traces came from `MFileManagerAutosaveTest`,
  `BrowserTest`, `LastOpenedListTest`, `MapViewDockingWindowsTest` and
  `MapsMenuActionTest`. Some checks even depend on a particular exception
  inside the docking library rather than just the recovered map views.
- **Scenario:** A failed write leaves a map dirty. When a backup cannot
  be prepared, the next timer tick can retry without another edit.
  Recovery keeps already loaded views, respects Retry and Keep, opens
  a link directly if the helper cannot start and never selects a closed
  map from a delayed menu action.
- **Constraints:** Keep checks for real data loss and incorrect recovery.
  Do not weaken production error reporting to make tests pass quietly.
- **Briefing:** The Freeplane module reports errors from five separate
  workflows. File rotation, timer ownership and partial docking reads
  require their real state transitions, not a running desktop.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package features.url.mindmapmode {
      class DoAutomaticSave
      class MFileManager
      DoAutomaticSave --> MFileManager : writes map or backup
    }
    package main.application {
      class Browser
      class LastOpenedList
      class RecentFileOpening
      class MapViewDockingWindows
      LastOpenedList --> RecentFileOpening : supplies dialog choice
    }
    package view.swing.ui {
      class MapsMenuAction
    }
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant DoAutomaticSave as Timer
  participant MFileManager as Files
  participant MapViewDockingWindows as Layout
  participant LogUtils as Log
  Timer -> Files : rotate and save
  alt write fails unexpectedly
    Files -> Log : report before scheduling a new timer
  else preparation fails
    Timer -> Log : report before resuming the current timer
  end
  Layout -> Log : report read failure
  Layout -> Layout : recover views already read
  @enduml
  ```

  Browser fallback logs before direct open. The recent-file test mocks
  two static UI classes for a choice already modeled by RecentFileOpening.
  Docking tests install a global handler to inspect partially read views.
  A deferred menu action reports a missing view inside the callback.
  The README and architecture decisions contain no related API contract.
- **Analysis:**
  - Keep failure handling local to each operation because write, retry,
    fallback and selection have different outcomes and lifetimes.
  - Retain real backup files and serialized layouts because mocks cannot
    demonstrate preservation of bytes or reuse of the restored views.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.url.mindmapmode {
    class "<plain>**±**</plain> DoAutomaticSave" as Save {
      + <plain>**±**</plain> actionPerformed(e: ActionEvent): void
      ~ <plain>**+**</plain> saveIfChanged(\ntimer: Timer,\nonFailure: BiConsumer<String, Exception>\n)\n: void
    }
    class "<plain>**±**</plain> MFileManager" as Files {
      + <plain>**±**</plain> MFileManager(mapController: MMapController)
      ~ <plain>**+**</plain> MFileManager(\nmapController: MMapController,\nonWriteFailure: Consumer<Exception>\n)
      ~ <plain>**±**</plain> saveInternal(\nmap: MMapModel,\nfile: File,\nisInternal: boolean\n)\n: boolean
    }
    Save --> Files : save or saveInternal
  }
  @enduml
  ```

  Keep the existing timer, change count and file operations. Deliver a
  failed preparation with its context before resuming only the current
  timer. Keep the existing I/O message handling. Deliver an unexpected
  write failure to the manager's failure policy before replacing the
  timer. Both application entry points retain their severe diagnostics.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package main.application {
      class "<plain>**±**</plain> Browser" as Browser {
        + <plain>**±**</plain> openDocument(link: Hyperlink): void
        ~ <plain>**+**</plain> openDocument(\nlink: Hyperlink,\nonLauncherFailure: Consumer<IOException>\n)\n: void
      }
      class "<plain>**±**</plain> LastOpenedList" as Recent {
        ~ <plain>**±**</plain> openLastMapOnStart(\nnotRestoredMapUrls: List<URL>,\nafterReopened: Consumer<File>\n)\n: void
        ~ <plain>**+**</plain> openLastMapOnStart(\nnotRestoredMapUrls: List<URL>,\nafterReopened: Consumer<File>,\nonFailure: BiFunction<RecentFile, Exception, Choice>\n)\n: void
      }
      class "<plain>**=**</plain> RecentFileOpening" as Opening
      class "<plain>**±**</plain> MapViewDockingWindows" as Layout {
        + <plain>**±**</plain> loadLayout(): void
        ~ <plain>**+**</plain> loadLayout(bytes: byte[], onFailure: Consumer<Exception>): void
      }
      Recent --> Opening : retry and selection
      Browser -[hidden]down-> Recent
      Opening -[hidden]down-> Layout
    }
    package view.swing.ui {
      class "<plain>**±**</plain> MapsMenuAction" as Action {
        + <plain>**±**</plain> actionPerformed(menuEvent: ActionEvent): void
        ~ <plain>**+**</plain> selectView(manager: IMapViewManager): void
      }
    }
    Layout -[hidden]down-> Action
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant Browser
  participant LastOpenedList as Recent
  participant MapViewDockingWindows as Layout
  participant MapsMenuAction as Menu
  participant IMapViewManager as Views
  Browser -> Browser : notify launcher failure then open directly
  Recent -> Recent : resolve choices then reselect saved map
  Layout -> Layout : notify read failure then restore loaded views
  Menu -> Views : check membership at callback time
  alt still open
    Menu -> Views : select by view identity
  else closed
    Menu -> Menu : reject before selection
  end
  @enduml
  ```

  Use the current warning, choice dialog and severe reporting policies
  at application entry points. Keep the existing callback order, title
  restoration, placeholder cleanup and selection by identity. Test the
  rejection of closed views before the menu callback reports the error.
  Do not intercept log records. Require every delivered cause to match
  its operation; an extra or different failure must fail the test.

  - **Living documents:**
    - `AGENTS.md` — contributors and agents; update testing guidance
      with refactoring first, isolation and failure verification.
- **Test specification:**
  - **Automated tests:**
    - **±** `MFileManagerAutosaveTest`
      - **±** `failedSaveLeavesMapDirtyAndRecreatesAutosaveTimer`:
        require the injected write failure and a fresh timer.
      - **±** `failedOverwriteDoesNotReportSuccessOrRestartOldTimer`:
        check write failure, preserved backup and no success status.
      - **±** `failedBackupDoesNotReportSuccessOrRestartOldTimer`:
        check the failed backup write and replacement timer.
      - **±** `retriesFailedMoveWithoutAnotherEdit`: verify the exact
        move error and retry with original contents intact.
      - **±** `retriesFailedBackupDirectoryCreationWithoutAnotherEdit`:
        require directory creation failure and successful retry.
      - **±** `retriesFailedBackupRotationWithoutAnotherEdit`: require
        rotation failure before writing and retry in order.
      - **±** `blockedBackupSlotKeepsOriginalAndRetriesWithoutAnotherEdit`:
        verify the occupied destination and preserved bytes.
      - **±** `backupFailureDoesNotRestartSupersededTimer`: require the
        injected move failure and only the new timer running.
      - **±** `backupFailureDoesNotRestartClosedMapsTimer`: require the
        move failure and no live timer after closure.
    - **±** `BrowserTest`
      - **±** `fallsBackToDirectOpenWhenWindowsShellLauncherCannotStart`:
        require the injected cause and same link on both attempts.
    - **±** `LastOpenedListTest`
      - **±** `reselectsLastSelectedMapAfterRetryingAnotherMap`: receive
        one missing-file failure, retry and restore the selection.
      - **±** `doesNotRetryLastSelectedMapAfterKeep`: receive the exact
        failure and keep the available map selected.
    - **±** `MapsMenuActionTest`
      - **±** `delayedMenuClickDoesNotSelectAClosedView`: require rejection
        when the view is missing at selection time.
      - **=** `menuClickSelectsItsViewWithEqualLabels`: keep delayed
        selection by identity through the menu.
    - **±** `MapViewDockingWindowsTest`
      - **±** `invalidSavedFocusRestoresLoadedMapViewsInOneTabBar`:
        require failure while reading focus locations and reuse all
        restored owners, titles and selection.
      - **±** `layoutFailureBeforeDockingStillRestoresLoadedMapViews`:
        verify premature end of stream after the first view.
      - **±** `mapThatDoesNotOpenIsNotReplacedWithThePreviouslySelectedMap`:
        verify focus read failure and the unrestored URL.
      - **±** `failedLayoutDoesNotReuseViewsFromAnEarlierRead`: verify
        end of stream without reusing owners.
      - **±** `malformedLayoutUsesExistingEmptyFallback`: require a
        corrupt header and working docking after recovery.
- **Implementation notes:**
  - **Tradeoffs:**
    - The two invalid-focus cases check that the docking library failed
      in `DockingWindow.readLocations`. This distinguishes the corrupt
      focus index from an unrelated null dependency. A library upgrade
      that changes how invalid indices are handled will require review
      of that check.
