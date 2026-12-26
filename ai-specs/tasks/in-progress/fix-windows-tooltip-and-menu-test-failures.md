# Task: Fix Windows tooltip and menu test failures

- **Task Identifier:** 2026-12-26-windows-tooltips
- **Scope:** Address the three tooltip failures and the test executor exit
  in the December 26 Windows `:freeplane:test` report only.
- **Motivation:** The run stopped during menu initialization. The tooltip
  tests also reported focus loss on hover and two missing replacements.
- **Briefing:** The `freeplane` tests share Swing state and static fields
  within a test JVM. The Windows report used Java 21 with a display.
- **Analysis:**
  - Separate menu initialization from tooltip focus and replacement
    because each fix can be verified independently.

## Subtask: Run menu initialization after the attribute tooltip tests

- **Status:** review
- **Scope:** Keep the toolbar icon height available when the attribute
  tooltip tests run before `MenuBuilderAcceptanceTest` in the same JVM.
- **Motivation:** A null icon height prevents controller creation and the
  test runner exits before the menu test can run.
- **Scenario:** After an attribute cell displays a tooltip, menu actions
  can still load their icons at the configured toolbar icon height.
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
  - `MapViewTitleTestSupport` supplies a mock without the length quantity.
    Restoring the previous controller does not reset static fields.
    `SVGIconTestSupport.configureIconProperties` already reads the value
    from `freeplane.properties` (`16 pt`).
  - `AttributeTooltipTest.wrapsAnEscapedCellValueWithoutHorizontalScrolling`
    renders the table without relying on tooltip replacement.
    `MenuBuilderAcceptanceTest.test` relies on menu construction during
    class setup. Neither test controls which class runs first.
  - `README.md` and `ai-specs/how-to-build.md` do not specify this test
    setup. No project glossary or living document list was found.
- **Design:**
  - In `AttributeTooltipTest` configure the mock with
    `SVGIconTestSupport.configureIconProperties(resources)` during setup,
    after the inherited setup and before any table renders. Use the same
    setup for tests with and without a node tooltip.
  - Leave production icon loading, the menu test and the test runner
    unchanged. Do not rely on another test to initialize the icon factory.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `AttributeTooltipTest`
      - **+** `loadsMenuIconAtToolbarHeightAfterRenderingAttributeCell`:
        in a fresh non-headless test JVM, render an attribute cell, then
        load `/images/MoveToRootAction.svg` through the icon factory with
        its default height. The icon height must equal the configured
        toolbar icon height in pixels. Verify that the case reproduces the
        failure without the setup change.
      - **=** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`:
        the escaped cell value still wraps without horizontal scrolling.
    - **=** `MenuBuilderAcceptanceTest`
      - **=** `test`: after attribute cell rendering in the same JVM,
        controller and menu setup complete and the test executes. A run
        with the menu test first does not verify this order.

## Subtask: Preserve focus on hover and replace tooltips after the delay

- **Status:** backlog
- **Scope:** Address focus loss on hover and missing tooltip replacements
  for node details and attribute cells on Windows. Verify each failure
  independently of the others.
- **Motivation:** The tooltip editor received focus before a click. The
  original tooltip remained visible over details and an attribute key.
- **Constraints:** Preserve selection and copying on click, the configured
  delay and the checks against premature replacement.
