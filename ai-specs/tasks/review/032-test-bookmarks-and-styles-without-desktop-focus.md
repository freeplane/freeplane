# Task: Test bookmarks and Styles without desktop focus

- **Task Identifier:** 2026-12-29-desktop-focus
- **Scope:** Inspect all modules for desktop focus dependencies. Replace
  the bookmark and Styles tests that require native focus with direct
  checks of Freeplane behavior. Distinguish other display dependencies
  from focus prerequisites.
- **Motivation:** The merged build stopped at 13 failed focus assertions
  before the tests could verify the intended interactions.
- **Constraints:** Preserve application behavior and meaningful coverage.
  Refactor first where needed. No window activation, timing workarounds,
  skipped cases, hidden exceptions or changes to Gradle settings.
- **Briefing:** The regular Gradle tests include Swing component tests.
  The opt-in SVG browser suite runs separately. The existing tooltip
  tests use offscreen components and explicit geometry on the event
  dispatch thread.
- **Research:**

  ```plantuml
  @startuml
  participant Swing
  participant StylesPanel
  participant NodeTooltipManager
  Swing -> StylesPanel : focus gained or lost
  StylesPanel -> StylesPanel : update highlight and viewport
  Swing -> NodeTooltipManager : pointer enters registered component
  NodeTooltipManager -> Swing : check focused window and owner
  opt eligible target
    NodeTooltipManager -> Swing : display tooltip
  end
  @enduml
  ```

  The repository-wide search covered focus requests, owners and waits,
  visible frames, dialogs, popups, screen coordinates and native input.
  Eight failures require a button to gain focus, three require the Styles
  list and two require focus before hover. All use `StylesPanelTestSupport`,
  `StylesPanelLocalModificationTest` or `TooltipTestSupport`.

  `PreferencesSearchTest`, `FrameResynchronizerPopupFactoryTest` and
  `ProviderConfigurationPreferencesTest` show windows without asserting
  focus acquisition. The first two skip in headless mode. `OptionPanelTest`
  and other Styles preview cases construct undisplayed windows.
  `FreeplaneTooltipTest` reads screen geometry. `MapViewExportTest` snapshots
  the current focus owner without requiring a particular owner.
  These are distinct from waiting for native focus. Simulated events,
  mocks, listener cleanup and browser document focus do not require
  desktop activation. This audit does not establish headless compatibility.
- **Analysis:**
  - Verify Freeplane's requests and reactions separately because the
    window system decides whether a request succeeds.
  - Keep unrelated display requirements outside the implementation so
    that this change targets the focus-dependent tests.

## Subtask: Verify bookmark and Styles preview tooltips offscreen

- **Status:** review
- **Scope:** Exercise tooltip content, placement, wrapping and scrolling
  for bookmarks and clipped Styles previews without showing a popup.
- **Motivation:** Both tests wait for focus before inspecting the content.
- **Briefing:** The bookmark and style list provide HTML to
  `FreeplaneTooltip`. `TooltipPlacement` handles component-relative anchors.
- **Research:**

  ```plantuml
  @startuml
  participant BookmarkButtonConfigurator
  participant BookmarkButton
  participant "StylesPanel.StyleList" as List
  participant NodeTooltipManager
  participant TooltipPlacement
  BookmarkButtonConfigurator -> BookmarkButton : anchor above
  alt bookmark
    NodeTooltipManager -> BookmarkButton : link tooltip and text direction
  else clipped preview
    NodeTooltipManager -> List : section HTML and pointer offset
  end
  NodeTooltipManager -> TooltipPlacement : calculate popup bounds
  @enduml
  ```

  The bookmark test sets its own anchor instead of checking configuration.
  Both tests poll for a popup and inspect a private field. The existing
  renderer accepts fixed geometry, text direction and a base URL. Direct
  placement coverage already includes an above-component anchor. The
  README, build guide and architecture decisions specify no tooltip test
  changes. No project glossary or document list was found.
- **Design:**

  ```plantuml
  @startuml
  participant BookmarkButton
  participant "StylesPanel.StyleList" as List
  participant FreeplaneTooltip
  participant "Scroll viewport" as View
  alt bookmark
    BookmarkButton -> FreeplaneTooltip : note HTML, direction and map base
  else clipped preview
    List -> FreeplaneTooltip : expanded section HTML and map base
  end
  FreeplaneTooltip -> View : wrap text and scroll wide content
  @enduml
  ```

  Leave production behavior intact. Use a noninteractive bookmark toolbar
  to check the anchor. Render the actual HTML with fixed bounds, preserving
  the bookmark tooltip's orientation. Inspect the preview location in list
  coordinates. Remove the obsolete hover and focus helpers, retaining
  shared rendering and event support still used by other tests.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `BookmarkTooltipTest`
      - **±** `scrollsAWideNoteAboveTheBookmark`: check the above anchor,
        right-to-left layout, wrapping without width markup, reference
        line breaks and the relative image's right edge after scrolling.
    - **=** `TooltipPlacementTest`
      - **=** `anchorsAboveOrBelowTheComponent`: the above anchor places
        the bottom of the tooltip at the component's top.
    - **±** `StylesPanelPreviewTest`
      - **±** `scrollsWideContentInAClippedPreviewSection`: expand a row,
        hit the painted details, check the one-pixel offset, wrapping and
        the table ending visible only after scrolling right.
- **Implementation notes:**
  - **Tradeoffs:**
    - Check the configured anchor separately from placement and pass
      the actual tooltip direction and map URL to a fixed-size renderer.
      This covers the content, not native popup creation.

## Subtask: Verify Styles navigation and preview clicks without focus transfer

- **Status:** review
- **Scope:** Separate focus requests from the response to focus events.
  Check click targets, keyboard navigation, hover, highlighting, selection
  and scrolling without requiring the desktop to grant focus.
- **Motivation:** Eight tests first require an unrelated button to gain
  focus. They cannot distinguish a failed request from incorrect navigation.
- **Briefing:** The Styles list keeps keyboard navigation distinct from
  the primary node's assigned style. Focus events select the row to mark,
  not the style to assign.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode.stylespane {
    class StylesPanel
    class "StylesPanel.StyleList" as StyleList
    StylesPanel *-- StyleList : checks and requests focus
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant StylesPanel
  participant "StylesPanel.StyleList" as List
  participant Swing
  StylesPanel -> List : clear hover on panel click
  StylesPanel -> Swing : list has focus?
  alt already focused
    StylesPanel -> List : mark and reveal current style
  else unfocused
    StylesPanel -> Swing : request list focus
    opt granted
      Swing -> List : focus gained
      List -> List : mark and reveal current or first style
    end
  end
  @enduml
  ```

  Direct Swing calls in panel clicks, assignment and refresh couple these
  decisions to the focus owner. Other navigation tests already dispatch
  events and inspect actual rendered borders and viewport bounds. The
  preview test uses an unrelated button's input verifier to infer whether
  a click requested focus. The build guide and README do not define panel
  focus behavior or interaction tests.
- **Analysis:**
  - Isolate just the native query and request because tracking a second
    focus state in production could diverge from Swing.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode.stylespane {
    class "<plain>**±**</plain> StylesPanel" as StylesPanel {
      ~ <plain>**+**</plain> hasListFocus(): boolean
      ~ <plain>**+**</plain> requestListFocus(): void
    }
    class "<plain>**=**</plain> StylesPanel.StyleList" as StyleList
    StylesPanel *-- StyleList : owns navigation target
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant StylesPanel
  participant "StylesPanel.StyleList" as List
  participant Swing
  alt panel click outside assignment targets
    StylesPanel -> StylesPanel : clear hover and check list focus
    alt already focused
      StylesPanel -> List : return to current style
    else unfocused
      StylesPanel -> Swing : request list focus
    end
  else expanded details or note
    StylesPanel -> StylesPanel : leave focus and assignment alone
  end
  Swing -> List : focus gained
  List -> List : mark and reveal current or first style
  Swing -> List : focus lost
  List -> List : clear keyboard highlight
  @enduml
  ```

  Keep the existing event filters and order of calls, including the
  focus check after a style assignment click's request and the check
  during refresh. Delegate to Swing in production. In tests record
  requests independently of delivering focus events. Lay out real controls
  offscreen. Remove the outside-button fixture. Keep the wait helper
  only while the badge tests still call it.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `StylesPanelAssignmentTest`
      - **±** `clickingPanelFocusesAndRevealsCurrentStyle`: header,
        separator, padding and toolbar clicks request focus. Focus gained
        reveals and marks the offscreen current style without assignment.
      - **±** `clickingPanelAfterHoverFocusesAndRevealsCurrentStyle`:
        hover alone does not request focus. Clicking clears the hover.
      - **±** `clickingPaddingAfterScrollingPastHoveredCurrentStyleRestoresDashedFocus`:
        restore the current row after scrolling away from the hover.
      - **±** `clickingPanelAfterHoverReturnsFocusToCurrentStyle`:
        reset the highlight after hovering while focused.
      - **±** `clickingPanelAfterKeyboardNavigationReturnsFocusToCurrentStyle`:
        reset the arrow-key highlight without another focus request.
      - **±** `clickingPanelRevealsCurrentStyleAfterManualScrolling`:
        reveal the assigned row again without changing selection.
      - **±** `clickingPanelFocusesFirstStyleWhenNoStyleIsSelected`:
        mark the first style but keep the selection empty.
      - **±** `hoveringShowsSolidRectangleWithoutTakingKeyboardFocus`:
        verify absence of a request and preserve hover and Enter checks.
      - **=** `clickingPreviewAssignsTheRowsStyleAndKeepsLocalFormatting`:
        preserve style assignment and local formatting.
      - **=** `preservesManualScrollingOnUnrelatedRefreshes`:
        preserve the scrolled position on refresh.
    - **±** `StylesPanelPreviewTest`
      - **±** `expandsBelowTheBorderWithoutMovingTheRowControls`:
        retain painted control positions and verify that details and
        note clicks neither request focus nor change the assigned style.

## Subtask: Check modification badge placement and menu interaction directly

- **Status:** review
- **Scope:** Isolate the badge placement decision and verify the tooltip
  and menu interaction without displaying windows or waiting for timers.
- **Motivation:** Three tests require the Styles list to gain focus before
  checking placement or dismissal.
- **Briefing:** The Styles list uses the local modification count to
  offer a badge hint. The tooltip manager handles hover while the local
  modification menu supplies separate hints for its own buttons.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode {
    package stylespane {
      class StylesPanel
      class "StylesPanel.StyleList" as StyleList {
        +getToolTipText(event: MouseEvent): String
      }
      class StyleModificationMarker {
        +boundsIn(style: Rectangle): Rectangle
      }
    }
    package styleeditorpanel {
      class LocalModificationMenu {
        {static} +show(\ninvoker: Component,\nx: int,\ny: int,\nnode: NodeModel\n)\n: void
        {static} ~createMenu(node: NodeModel): JPopupMenu
      }
    }
    StylesPanel *-- StyleList : handles clicks
    StyleList --> StyleModificationMarker : badge bounds
    StylesPanel --> LocalModificationMenu : display
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant "StylesPanel.StyleList" as List
  participant Swing
  participant StylesPanel
  participant NodeTooltipManager
  participant LocalModificationMenu
  List -> Swing : measure hint and read screen position
  List -> List : choose above or below
  List -> StylesPanel : badge pressed
  StylesPanel -> NodeTooltipManager : dismiss
  StylesPanel -> LocalModificationMenu : show below badge
  NodeTooltipManager -> Swing : check menu path on delayed hover
  @enduml
  ```

  The vertical calculation runs only for a showing list. The tests wait
  for focus, poll all windows and wait over a timer interval to prove
  absence. Menu construction and hover decisions are already accessible
  without display. The README and build guide define no badge interactions.
- **Analysis:**
  - Test geometry with explicit inputs because screen placement depends
    on the window manager. Check menu display requests separately from
    the actual menu contents and the hover decision.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.features.styles.mindmapmode {
    package stylespane {
      class "<plain>**±**</plain> StylesPanel" as StylesPanel {
        ~ <plain>**+**</plain> hideListTooltip(): void
        ~ <plain>**+**</plain> showLocalModificationMenu(\nx: int,\ny: int,\nnode: NodeModel\n)\n: void
      }
      class "<plain>**±**</plain> StylesPanel.StyleList" as StyleList {
        + <plain>**=**</plain> getToolTipText(event: MouseEvent): String
      }
      class "<plain>**±**</plain> StyleModificationMarker" as StyleModificationMarker {
        + <plain>**=**</plain> boundsIn(style: Rectangle): Rectangle
        {static} ~ <plain>**+**</plain> tooltipY(badge: Rectangle, height: int, screenTop: int): int
      }
    }
    package styleeditorpanel {
      class "<plain>**=**</plain> LocalModificationMenu" as LocalModificationMenu {
        {static} + <plain>**=**</plain> show(\ninvoker: Component,\nx: int,\ny: int,\nnode: NodeModel\n)\n: void
        {static} ~ <plain>**=**</plain> createMenu(node: NodeModel): JPopupMenu
      }
    }
    StylesPanel *-- StyleList : handles clicks
    StyleList --> StyleModificationMarker : badge and tooltip geometry
    StylesPanel --> LocalModificationMenu : display
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant "StylesPanel.StyleList" as List
  participant StyleModificationMarker as Marker
  participant StylesPanel
  participant NodeTooltipManager
  participant LocalModificationMenu
  participant TooltipHover
  List -> Marker : badge bounds, hint height, screen top in list coordinates
  Marker --> List : top if it fits above, otherwise bottom of badge
  List -> StylesPanel : badge pressed
  StylesPanel -> NodeTooltipManager : dismiss before opening menu
  StylesPanel -> LocalModificationMenu : show for selected node at bottom left
  NodeTooltipManager -> TooltipHover : delayed hover with menu state
  TooltipHover --> NodeTooltipManager : block while open, allow fresh hover after close
  @enduml
  ```

  Keep measurement, screen conversion, the showing guard and the mutable
  anchor in the list. An exact fit goes above. Keep the existing mouse
  filters, dismissal on leaving the target and menu calls. Isolate those
  display calls without changing the manager or the menu. Remove unused
  window polling, focus waits and their diagnostic fixtures.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `StylesPanelLocalModificationTest`
      - **±** `showsTooltipDirectlyAboveBadge`: check the exact fit and
        room to spare with a nonzero screen top.
      - **±** `showsTooltipDirectlyBelowBadgeWhenItDoesNotFitAbove`:
        one pixel short puts the hint at the badge's bottom.
      - **-** `hidesBadgeTooltipWhileLocalModificationMenuIsOpen`:
        distribute the popup workflow across the following checks.
      - **+** `dismissesBadgeHintBeforeRequestingTheLocalModificationMenu`:
        hit the marker, check the hint and verify dismissal before the menu
        request with the selected node and the badge's lower left corner.
    - **±** `LocalModificationMenuTest`
      - **±** `countsAndListsOnlyThePrimaryNodesLocalValues`: check the
        real Revert all button's own hint and retain the item checks.
      - **=** `revertsOneListedPropertyOnAllSelectedNodes`: both badge
        entry points build the real menu for the selected node.
    - **±** `TooltipHoverTest`
      - **±** `doesNotShowTooltipsWhileAMenuIsOpen`: block delayed hover
        while open and allow a fresh hover after dismissal.
    - **=** `StylesPanelDisplayScaleTest`
      - **=** `scalesStylesTabAndFormatBadge`: keep scaled badge geometry,
        hit testing and menu invocations aligned.
- **Implementation notes:**
  - **Tradeoffs:**
    - The menu test checks the Revert all hint on the real button. The
      hover test supplies menu state directly rather than waiting for
      Swing to show another tooltip or inspecting desktop windows.
