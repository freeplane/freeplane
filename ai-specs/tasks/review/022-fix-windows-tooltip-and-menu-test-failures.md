# Task: Fix Windows tooltip and menu test failures

- **Task Identifier:** 2026-12-26-windows-tooltips
- **Scope:** Address the December 26 Windows tooltip failures and the
  test executor exit during menu initialization after the tooltip tests.
- **Motivation:** The run stopped during menu initialization. The tooltip
  tests also reported focus loss on hover and two missing replacements.
- **Briefing:** The `freeplane` tests share Swing state and static fields
  within a test JVM. The Windows report used Java 21 with a display.
- **Analysis:**
  - Separate menu initialization from tooltip focus and replacement
    because each fix can be verified independently.
  - Defer production changes to Refactor configuration-dependent static
    state for testability so that the fixture fix can ship independently.

## Subtask: Keep the toolbar icon height available after tooltip tests

- **Status:** review
- **Scope:** Supply the configured toolbar icon height whenever a test
  using `MapViewTitleTestSupport` initializes the icon factory.
- **Motivation:** A null icon height prevents controller creation and the
  test runner exits before the menu test can run.
- **Scenario:** After node and attribute tooltips have been displayed,
  menu actions can load icons at the configured toolbar icon height.
- **Constraints:** Leave production code, the menu test and the test runner
  unchanged. Do not introduce static mocks, reflection to reset static
  fields or a required test order.
- **Briefing:** The attribute table uses the graphical icon factory in a
  non-headless JVM. Its default height is read once per class loader.
- **Research:**

  ```plantuml
  @startuml
  participant AttributeTableCellRenderer as Cell
  participant IconFactory as Icons
  participant ResourceController as Resources
  participant GraphicIconFactory as Graphics
  opt First use of IconFactory during cell rendering
    Cell -> Icons : getInstance()
    Icons -> Resources : getLengthQuantityProperty("toolbar_icon_height")
    Resources --> Icons : null
    Icons -> Icons : store null as DEFAULT_UI_ICON_HEIGHT
  end
  group Menu initialization with null height
    Resources -> Graphics : getIcon(url, DEFAULT_UI_ICON_HEIGHT)
    Graphics --> Resources : NullPointerException
  end
  @enduml
  ```

  - The December 26 report places `AttributeTooltipTest` before
    `MenuBuilderAcceptanceTest`. The latter recorded zero tests and the
    exception in standard error. `HeadlessFreeplaneRunner` catches the
    startup failure and calls `System.exit(1)`. The report does not trace
    the first use of `IconFactory`.
  - `NodeTooltipTest` and `AttributeTooltipTest` inherit the same setup
    through `NodeTooltipTestSupport`. `MapViewTitleTestSupport` supplies
    a mock without the toolbar icon height. Restoring the previous
    controller does not reset static fields.
    `SVGIconTestSupport.configureIconProperties` already reads the value
    from `freeplane.properties` (`16 pt`).
  - `AttributeTooltipTest.wrapsAnEscapedCellValueWithoutHorizontalScrolling`
    renders the table without relying on tooltip replacement.
    `MenuBuilderAcceptanceTest.test` relies on menu construction during
    class setup. Neither test controls which class runs first.
  - `README.md` and `ai-specs/how-to-build.md` do not specify this test
    setup. No project glossary or living document list was found.
- **Analysis:**
  - Configure the shared fixture because an earlier test can initialize
    the icon factory before any attribute cell is rendered.
- **Design:**
  - In `MapViewTitleTestSupport.setUpTitleServices`, call
    `SVGIconTestSupport.configureIconProperties(resources)` after the
    general property stubs and before installing the current controller.
    Keep icon configuration in this fixture only, not in
    `AttributeTooltipTest.configureAttributeRendering`.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `AttributeTooltipTest`
      - **+** `loadsMenuIconAtToolbarHeightAfterRenderingAttributeCell`:
        after `NodeTooltipTest` in a fresh non-headless JVM, render an
        attribute cell, then load `/images/MoveToRootAction.svg` through
        the icon factory with its default height. The icon height must
        equal the configured toolbar icon height in pixels.
      - **=** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`:
        the escaped cell value still wraps without horizontal scrolling.
    - **=** `MenuBuilderAcceptanceTest`
      - **=** `test`: controller and menu setup complete and the test
        executes without terminating the executor. Verify the observed
        order in one JVM: `NodeTooltipTest`, `AttributeTooltipTest`,
        then `MenuBuilderAcceptanceTest`.

## Subtask: Preserve focus when showing a tooltip and replace it after the delay

- **Status:** review
- **Scope:** Address focus loss when showing a tooltip and missing
  replacements for node details and attribute cells on Windows. Verify
  each failure independently of the others.
- **Motivation:** The tooltip editor received focus before a click. The
  original tooltip remained visible over details and an attribute key.
- **Scenario:** Hovering over a node shows its tooltip without interrupting
  keyboard input. Once the pointer enters the separate tooltip window,
  the operating system may transfer focus before a click. The first press
  and drag across text selects it for copying. Closing a focused tooltip
  returns focus to the original component. Moving from the node
  to details or an attribute cell instead keeps the node tooltip until
  the replacement delay expires.
- **Constraints:** Preserve selection and copying on click, the configured
  delay and the checks against premature replacement. Do not recover from
  focus loss by requesting focus back on hover. Verify the focus and
  replacement cases on Windows with a display. Linux results cannot
  establish the Windows activation result.
- **Briefing:** Swing may display a text tooltip in the source frame or
  in a separate window. A window can be focusable without having focus.
- **Research:**

  ```plantuml
  @startuml
  participant NodeTooltipManager as Manager
  participant JPopupMenu as Popup
  participant Window
  participant KeyboardFocusManager as Focus
  Manager -> Popup : show text tooltip
  opt Separate window during addNotify
    Popup -> Window : setAutoRequestFocus(false)
    Popup -> Window : setFocusableWindowState(true)
  end
  group Replacement delay expires over eligible target
    Manager -> Focus : getFocusedWindow()
    alt Source window lost focus
      Manager -> Manager : return without replacing tooltip
    else Source window still focused and focus owner present
      Manager -> Manager : prepare replacement
    end
  end
  @enduml
  ```

  - On December 26 the Windows focus test recorded a temporary
    `FOCUS_LOST` with cause `ACTIVATION` and the tooltip editor as the
    opposite component before the test sent a press. It did not record
    which window activated or what triggered activation.
  - The two replacement failures only establish that the node tooltip
    remained visible. Neither report identifies the failed condition.
    The details test waited up to four seconds. The attribute test checked
    after 435 ms in the same cell with a 350 ms delay.
  - `MouseInsideListener` already receives mouse and motion events from
    the popup and its descendants. Entering the popup cancels a pending
    replacement. `NodeTooltipTest` also exercises a press with no earlier
    enter or move dispatched to the editor.
  - Preserve text wrapping and accommodate wide HTML content in nodes and
    tooltips specifies focus on click and restoration of popup settings for
    Swing window reuse. `README.md` and `ai-specs/how-to-build.md` do not
    cover tooltip focus. No project glossary or living document list was
    found.
- **Analysis:**
  - Enable focusability on the first enter or move inside the tooltip
    without requesting focus so that the operating system can apply its
    focus policy, including focus follows mouse.
- **Design:**

  ```plantuml
  @startuml
  participant NodeTooltipManager as Manager
  participant JPopupMenu as Popup
  participant Window
  participant MouseInsideListener as Listener
  participant JEditorPane as Editor
  group Separate text popup window
    Manager -> Popup : show text tooltip
    Popup -> Window : save both focus settings
    Popup -> Window : setAutoRequestFocus(false)
    Popup -> Window : setFocusableWindowState(false)
    opt First enter or move inside the tooltip
      Listener -> Window : setFocusableWindowState(true)
      opt Operating system transfers focus before a press
        Window -> Window : gain window focus
      end
    end
    group First primary press on text
      opt No prior enter or move
        Listener -> Window : setFocusableWindowState(true)
      end
      Editor -> Editor : take focus if needed and start selection
    end
    Manager -> Popup : hide
    Popup -> Window : restore both focus settings
  end
  @enduml
  ```

  - Limit the change to `NodeTooltipManager`. Use the existing popup
    `MouseInsideListener` for events on the popup and its descendants.
    On enter or move, neither request focus nor undo a focus transfer by
    the operating system. Keep automatic focus requests disabled. Do not
    reapply the setting on later moves. Preserve mouse tracking,
    cancellation on entry and listener removal.
  - Keep the menu itself non-focusable. A primary press on the read-only
    editor must work even without prior pointer motion. If the window
    was not focusable when Swing handled the press, request editor focus
    on that press without consuming or replaying it. Preserve normal drag,
    copy, link and scrollbar handling. On hide restore the original focus
    owner if focus was inside the tooltip, including for an in-frame popup.
  - Do not change the owner window's settings, in-frame popup handling,
    non-text popups or the replacement rules. While the source stays
    focused, wait a full delay for each new component or cell, not each
    move within the same cell. Verify both failed replacements separately;
    if either still fails, identify the blocking condition before changing
    any replacement behavior.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `NodeTooltipTest`
      - **±** `keepsFocusOnHoverAndAllowsCopyingSelectedTextOnClick`:
        retain the direct press and drag for both popup types. Before
        pointer entry only a separate popup window must have focusability
        and automatic focus requests disabled. Neither popup may cause
        even temporary focus loss on show. Verify editor focus, copying
        `Note`, original focus on hide and unchanged frame settings.
      - **+** `makesTooltipWindowFocusableOnFirstEnterOrMove`:
        show a separate text popup for each first event: enter and move.
        Verify the window changes from non-focusable to focusable with
        automatic focus requests still disabled. Do not require a specific
        focus owner after either event. After the first press and drag,
        the editor must have focus and `Note` must be selected.
      - **=** `waitsSeparatelyForEachRegisteredComponentOfOneNode`:
        leaving details early cancels replacement. Staying replaces the
        node tooltip with details and returning restores the note after
        its own delay. Zero delay still replaces the tooltip.
    - **=** `AttributeTooltipTest`
      - **=** `replacesTheNodeTooltipAfterOneFullDelayInTheSameCell`:
        crossing cells restarts the delay; moving within the key cell
        does not. Verify the replacement, key text and position without
        extending the existing waits.
      - **=** `keepsTheNodeTooltipWhileCrossingCellsToReachIt`:
        entering the tooltip cancels replacement and preserves scrolling.
