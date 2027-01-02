# Task: Wrap paragraphs at the available tooltip width

- **Ticket:** [#3108](https://github.com/freeplane/freeplane/issues/3108)
- **Scope:** Wrap HTML tooltip paragraphs within the available width and
  let users set both maximum tooltip dimensions as lengths. Each subtask
  includes its own automated tests and can be released independently.
- **Motivation:** The tooltip preferences should control the space available
  for reading text within screen bounds. Users need to be able to keep
  pixel limits or choose limits that follow Freeplane's display scaling.
- **Constraints:**
  - Do not add a preference, a character limit or a second scaling step.
  - Preserve screen and placement limits, scrolling, focus, selection,
    copying, links, section formatting and the separate image viewer.
  - Do not change map layout, the style editor or note editor formatting.
- **Analysis:**
  - Keep both defaults at 10000 pixels so that no new default restricts
    the popup below the existing screen and placement limits.
  - Apply screen and placement limits after resolving the configured
    lengths so that a larger value cannot extend the popup off screen.

## Subtask: Wrap tooltip paragraphs independently of node width and map zoom

- **Status:** review
- **Scope:** Wrap ordinary paragraphs in HTML tooltips at the width available
  inside the popup. Apply the same rule to the node core, details and note,
  including linked nodes and bookmarks. Keep wide images and tables accessible.
- **Motivation:** A narrow maximum node width or a low map zoom can force text
  into a narrow column even when the tooltip preference and the screen allow
  much more space. This increases the amount of vertical scrolling needed.
- **Scenario:** A node has a maximum width of 160 pixels. Its tooltip has
  600 pixels available for text. Long paragraphs use those 600 pixels at
  both 50% and 100% map zoom. Adding a 1,200-pixel image leaves the line
  breaks unchanged. Scrolling horizontally reveals the rest of the image,
  but reading the paragraphs requires no horizontal scrolling.

  Reducing **Maximal node tool tip width** narrows the popup and reflows
  the text. Increasing it beyond the usable screen width leaves the popup
  inside the screen. A short note still produces a narrow tooltip.
- **Constraints:** Use the available text width supplied by the renderer.
  This subtask does not change how the preferences are edited or read.
- **Briefing:** In the `freeplane` module, tooltip providers supply HTML
  sections to `ModeController`. Swing lays out the document inside a scroll
  pane. The document can be wider than its viewport. The HTML view factory
  is shared with map rendering; the note style accessor also serves the
  note editor.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "features" {
      package "text" {
        class TextController
      }
      package "note" {
        class NoteController
        class NoteStyleAccessor {
          + NoteStyleAccessor(\nmodeController: ModeController,\nnode: NodeModel,\nzoom: float,\nasHtmlFragment: boolean\n)
          ~ getNoteTooltipDivStart(): String
          + getNoteCSSStyle(): String
        }
        package "mindmapmode" {
          class NoteManager {
            ~ updateEditor(): void
          }
        }
      }
    }
    package "core.ui.components.html" {
      class TooltipHtml {
        {static} + openDiv(\nstyle: String,\nzoom: float,\nwidths: Quantity<?>...\n):\nString
        {static} ~ wrappingWidth(paragraph: Element, availableWidth: int): int
      }
    }
  }
  NoteController --> NoteStyleAccessor : note fragment
  NoteManager --> NoteStyleAccessor : editor CSS
  TextController --> TooltipHtml : core and details
  NoteStyleAccessor --> TooltipHtml : note
  @enduml
  ```

  The core uses the unselected node's maximum width. Details and notes
  use the larger of that width and the corresponding predefined style's
  explicit maximum width. The style editor excludes width controls for
  those styles. Bookmark notes use zoom 1; bookmark core and details do
  not supply these widths. The tooltip font does not follow map zoom.

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "view.swing.map" {
      class FreeplaneTooltip {
        + setTipText(tipText: String): void
      }
      class TextualTooltipRendererFactory {
        ~ getTooltipRenderer(): JComponent
      }
    }
    package "core.ui.components.html" {
      class SynchronousScaledEditorKit {
        {static} + createForTooltip(availableWidth: int): ScaledEditorKit
        {static} ~ createViewFactory(wrappingWidth: int): ViewFactory
      }
      class TooltipHtml
      class WrappingParagraphView {
        ~ WrappingParagraphView(element: Element, wrappingWidth: int)
      }
    }
  }
  FreeplaneTooltip --> TextualTooltipRendererFactory : popup limits
  TextualTooltipRendererFactory --> SynchronousScaledEditorKit : available text width
  SynchronousScaledEditorKit --> TooltipHtml : nearest section width
  SynchronousScaledEditorKit --> WrappingParagraphView : paragraph limit
  @enduml
  ```

  ```plantuml
  @startuml
  start
  :Generate styled sections with data-wrap-width\nfor positive zoomed widths;
  :Limit popup width to the smaller of\nconfigured width and usable screen width;
  :Subtract borders, vertical scrollbar,\neditor insets and caret space;
  if (Positive nearest data-wrap-width?) then (yes)
    :Cap paragraph width at the smaller of\nsection width and available text width;
  else (no)
    :Cap paragraph width at available text width;
  endif
  :Allow wide images and tables to extend the document;
  stop
  @enduml
  ```

  With a 160-pixel maximum node width and 600 pixels available, a Swing
  editor probe rendered the same 729 characters in 80 lines at 50% zoom,
  36 at 100% and 9 without a section limit. These were editor measurements,
  not popup measurements.

  The renderer reserves the vertical scrollbar even for short content.
  The existing fixed-width view factory already supports map paragraphs;
  a width of zero selects the default paragraph layout. Only tooltip
  rendering looks up widths on ancestor elements.

  The tests in `NodeTooltipTest`, `BookmarkTooltipTest` and
  `FreeplaneTooltipTest` include section-specific expectations.
  `TooltipHtmlTest` tests width generation and parsing directly.
  `TooltipTestSupport` exposes rendered line starts and viewport geometry.

  `README.md` links to external documentation but has no tooltip sizing
  contract or living document list. No project glossary or relevant
  architecture decision was found.
- **Analysis:**
  - Use the smaller of the configured maximum and usable screen width
    because users can lower the limit but cannot extend the screen.
  - Remove node and style widths and map zoom from tooltip wrapping so that
    map layout does not restrict the space available for tooltip text.
  - Keep explicit paragraph wrapping because a wide image or table can make
    the document wider than the visible viewport.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "features" {
      package "text" {
        class "<plain>**±**</plain> TextController" as TextController
      }
      package "note" {
        class "<plain>**±**</plain> NoteController" as NoteController
        class "<plain>**±**</plain> NoteStyleAccessor" as NoteStyleAccessor {
          + <plain>**±**</plain> NoteStyleAccessor(\nmodeController: ModeController,\nasHtmlFragment: boolean\n)
          ~ <plain>**-**</plain> getNoteTooltipDivStart(): String
          + <plain>**=**</plain> getNoteCSSStyle(): String
        }
        package "mindmapmode" {
          class "<plain>**±**</plain> NoteManager" as NoteManager {
            ~ <plain>**±**</plain> updateEditor(): void
          }
        }
      }
    }
    package "core.ui.components.html" {
      class "<plain>**±**</plain> TooltipHtml" as TooltipHtml {
        {static} + <plain>**±**</plain> openDiv(style: String): String
        {static} ~ <plain>**-**</plain> wrappingWidth(paragraph: Element, availableWidth: int): int
      }
    }
  }
  NoteController --> NoteStyleAccessor : fragment CSS
  NoteManager --> NoteStyleAccessor : editor CSS
  TextController ---> TooltipHtml : styled core and details
  NoteController ---> TooltipHtml : styled note
  @enduml
  ```

  Emit only the existing style on each generated opening div. Remove
  `data-wrap-width` generation and parsing, not user-supplied markup.
  Do not look up maximum widths or zoom for these sections. Retain the
  existing conditions for emitting sections and their wrappers, fonts,
  colors, alignment, separators and optional note icon. Keep the note
  editor's CSS distinct from the fragment CSS, including the empty rule
  when no map is available.

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "view.swing.map" {
      class "<plain>**=**</plain> FreeplaneTooltip" as FreeplaneTooltip {
        + <plain>**=**</plain> setTipText(tipText: String): void
      }
      class "<plain>**=**</plain> TextualTooltipRendererFactory" as TextualTooltipRendererFactory {
        ~ <plain>**=**</plain> getTooltipRenderer(): JComponent
      }
    }
    package "core.ui.components.html" {
      class "<plain>**±**</plain> SynchronousScaledEditorKit" as SynchronousScaledEditorKit {
        {static} + <plain>**±**</plain> createForTooltip(availableWidth: int): ScaledEditorKit
        {static} ~ <plain>**±**</plain> createViewFactory(wrappingWidth: int): ViewFactory
      }
      class "<plain>**=**</plain> WrappingParagraphView" as WrappingParagraphView {
        ~ <plain>**=**</plain> WrappingParagraphView(element: Element, wrappingWidth: int)
      }
    }
  }
  FreeplaneTooltip --> TextualTooltipRendererFactory : popup limits
  TextualTooltipRendererFactory --> SynchronousScaledEditorKit : available text width
  SynchronousScaledEditorKit --> WrappingParagraphView : same limit for all sections
  @enduml
  ```

  Reuse the fixed-width factory for tooltips. Remove the per-element
  width callback. Keep the zero-width default layout, map rendering,
  long-word breaking, table cell handling and synchronous image loading.

  ```plantuml
  @startuml
  start
  :Hover over a component with an HTML tooltip;
  :Limit popup width to min(Maximal node tool tip width,\nusable screen width on the component's monitor);
  :Reserve borders, vertical scrollbar,\neditor insets and caret space;
  :Wrap ordinary paragraphs in the remaining width,\nallowing for paragraph insets;
  if (Image or table wider than the viewport?) then (yes)
    :Keep its width and allow horizontal scrolling\nwithout changing paragraph line breaks;
  else (no)
    :Fit content up to the limit without\nhorizontal scrolling for ordinary text;
  endif
  :Keep popup within screen bounds and allow\nvertical scrolling for excess height;
  stop
  @enduml
  ```

  Apply the limits when building each tooltip, not as a fixed width or a
  live resize of an open popup. The core, details and note share one limit;
  different fonts and margins may still produce different line breaks.
  A short tooltip uses its preferred width. A long paragraph can use nearly
  the whole usable screen width at the default setting.

  Use the supplied limits in Swing coordinates. Keep the height cap at
  the smaller of the configured height and screen height minus 80 pixels,
  subject to the available space at the popup location. Keep the existing
  horizontal adjustment for node popups near the screen edge.

  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `NodeTooltipTest`
      - **-** `wrapsEachSectionAtItsOwnWidth`: replace the section limits
        with the common width check below.
      - **+** `wrapsAllSectionsAtTheAvailableTooltipWidth`: render combined
        core, details and note for node and link triggers. At font scales
        1 and 1.5 compare each section's line starts to equally styled text
        without width metadata at the same popup limit. Vary maximum node
        width below and above that limit, map zoom and explicit note and
        details style widths. At each scale the line starts must stay the
        same. Check no horizontal scrollbar or generated width, section
        order, formatting, optional note icon, editor CSS and unchanged
        content and map saved state.
      - **=** `showsTheRightEdgeOfAWideNoteOrDetailsImage`: adding an image
        preserves line starts and link clicks; scrolling reaches its edge.
      - **=** `movesThePopupOnlyEnoughToFitTheScreen`: the popup shifts
        inside the right edge without rewrapping, respects the bottom edge
        and stays hidden when no height is available.
      - **=** `keepsFocusOnHoverAndAllowsCopyingSelectedTextOnClick`:
        hover preserves focus and selected note text can be copied.
    - **±** `FreeplaneTooltipTest`
      - **±** `keepsTextAlignedWhenAnImageOrTableNeedsMoreWidth`: compare
        line starts and alignment before and after adding wide content at
        the same limit. Cover left, center and right alignment, a margin,
        a line break and a narrower limit. An incidental `data-wrap-width`
        must not change wrapping. Retain the default and map layout checks.
      - **±** `wrapsLongWordsWithoutHorizontalScrolling`: use ordinary HTML
        without a width attribute. Spaced and unbroken text wrap within
        the viewport; short content stays narrower than the limit.
      - **±** `usesTheSmallerOfConfiguredAndUsableScreenWidth`: retain
        the wide image, size, scrollbar and initial position checks. Also
        render enough text alone to fill the popup at limits below and
        above usable screen width. Check the smaller width, no horizontal
        scrolling, more lines at the narrower width and identical breaks
        at and above usable screen width.
      - **=** `scrollsToTheLastColumnAndTheLastLine`: both ends remain
        accessible; an exact fit needs no horizontal scrollbar but a
        one-pixel overflow does.
    - **±** `BookmarkTooltipTest`
      - **±** `scrollsAWideNoteAboveTheBookmark`: compare note line breaks
        with an equally styled note without a node width restriction.
        Remove the expected width attribute and extra note lines. Retain
        placement, right-to-left orientation and access to the image edge.
    - **-** `TooltipHtmlTest`
      - **-** `writesTheLargestZoomedWidthWithoutFixingTheDivSize`:
        zoomed width generation is removed.
      - **-** `omitsMissingWidths`: all generated sections omit widths,
        covered by the combined node tooltip test.
      - **-** `limitsParagraphsToTheNearestWidthAndTheViewport`:
        ancestor width parsing is removed. Rendered paragraph checks
        cover the viewport limit.
    - **=** `AttributeTooltipTest`
      - **=** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`: the
        literal value fits horizontally and its last character is reachable.
    - **=** `StylesPanelPreviewTest`
      - **=** `scrollsWideContentInAClippedPreviewSection`: text wraps
        and scrolling reaches the last table cell.

## Subtask: Set maximum tooltip width and height as lengths

- **Status:** review
- **Scope:** Convert **Maximal node tool tip width** and **Maximal node
  tool tip height** to length preferences. Update both preference
  descriptions to remove the restriction to pixels. Cover editing, saving,
  reopening and rendering with unitless values and explicit units.
- **Motivation:** A fixed pixel limit does not follow changes in Freeplane's
  display scaling. Users who want the limits to scale with text cannot
  currently select points.
- **Scenario:** The saved width is `600` and the height is `300`. Opening
  Preferences shows 600 px and 300 px. Saving without edits does not rewrite
  either value. Set the width to 400 pt and leave the height in pixels.
  Reopening Preferences shows 400 pt and 300 px. When one point corresponds
  to 1.5 Swing pixels, the next tooltip can use up to 600 by 300 pixels,
  subject to screen and placement limits. At two pixels per point only the
  width limit changes, to 800 pixels.
- **Constraints:**
  - Keep `toolTipManager.max_tooltip_width` and
    `toolTipManager.max_tooltip_height`. Declare both as `<length>` with
    `defaultUnit="px"` in `preferences.xml`. Set both defaults to
    `10000 px` in `freeplane.properties`.
  - Use `ResourceController.getLengthProperty()` for both dimensions.
    Interpret existing unitless values as pixels without migration.
    Use the existing length conversion once, before applying screen and
    placement limits. Do not change paragraph wrapping.
- **Briefing:** The `freeplane` module builds Preferences from XML.
  Settings are strings. The editor and the popup interpret those strings
  separately. `LengthUnit` in `freeplane_api` supplies conversion factors;
  `UITools` sets the scaling factor. The image viewer and HTML renderer
  receive their size limits from the same tooltip.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "core.resources" {
      abstract class ResourceController {
        + getIntProperty(key: String, defaultValue: int): int
        + getLengthProperty(name: String): int
        + getLengthQuantityProperty(\nname: String\n):\nQuantity<LengthUnit>
      }
      package "components" {
        class OptionPanelBuilder {
          + load(preferencesSource: URL): void
        }
        class NumberProperty {
          + setValue(value: String): void
          + getValue(): String
        }
        class QuantityProperty {
          + setValue(value: String): void
          + getValue(): String
        }
      }
    }
    package "view.swing.map" {
      class NodeView {
        + getMaxToolTipWidth(): int
      }
      class FreeplaneTooltip {
        + setTipText(tipText: String): void
      }
    }
  }
  OptionPanelBuilder --> NumberProperty : tooltip dimensions
  OptionPanelBuilder --> QuantityProperty : outline gaps
  NodeView --> ResourceController : cached integer width
  FreeplaneTooltip --> ResourceController : integer width and height
  @enduml
  ```

  No Java caller of the cached width getter was found. The popup reads
  both dimensions on each display.

  ```plantuml
  @startuml
  start
  :Open Size Limits with two integer fields;
  :Load settings or the defaults of 10000;
  :Save changed values without units;
  :Read both integers when building a tooltip;
  if (Accepted image URI?) then (yes)
    :Cap width at screen width minus 80 pixels;
  else (no)
    :Cap width at usable screen width;
  endif
  :Cap height at screen height minus 80 pixels;
  :Apply placement limits;
  stop
  @enduml
  ```

  The number editor defaults to 1 through 2147483647 in steps of 1.
  The length editor defaults to 0 through 100000 in steps of 0.1 in the
  selected unit.

  Commits `ae17b7dcf3` and `51fda024f3` converted outline gaps and attribute
  column widths without changing keys. The editor uses the XML default
  unit for unitless values. The length reader always assumes pixels for
  them. Explicit units override both. A unit change converts the current
  number; the saved representation is a number, a space and a unit.
  Freeplane scales pt, in, cm and mm, not px.

  The English descriptions and localized descriptions including German
  and French specify pixels. Thirty editor translation files contain
  at least one of the two description keys.

  `OptionPanelTest` covers loading, resetting and collecting changed values.
  The test classpath includes the application XML and default properties.
  `TooltipTestSupport` and `StylesPanelPreviewTest` stub integer limits.
  The shared map fixture returns 10 for unstubbed length lookups.

  `README.md` has no preference contract or living document list.
  No project glossary or relevant architecture decision was found.
- **Analysis:**
  - Use the existing length editor and reader for both dimensions so that
    each can use pixels or a unit that follows Freeplane's display scaling.
  - Keep the keys and use pixels for unitless values because the editor
    and the renderer must interpret existing settings identically.
  - Remove pixel-only wording from both descriptions because the selected
    unit determines how the value is interpreted.
  - Use the standard length range of 0 to 100000 in steps of 0.1 and
    apply a minimum of one pixel after rounding so that fractional
    lengths are allowed without producing a zero-sized tooltip.
  - Use the existing ResourceController getter without adding fallback
    handling because the length editor writes values the getter accepts.
    The defaults belong in `freeplane.properties`, not in Java code.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "core.resources" {
      abstract class "<plain>**=**</plain> ResourceController" as ResourceController {
        + <plain>**=**</plain> getLengthProperty(name: String): int
        + <plain>**=**</plain> getLengthQuantityProperty(\nname: String\n):\nQuantity<LengthUnit>
      }
      package "components" {
        class "<plain>**=**</plain> OptionPanelBuilder" as OptionPanelBuilder {
          + <plain>**=**</plain> load(preferencesSource: URL): void
        }
        class "<plain>**=**</plain> QuantityProperty" as QuantityProperty {
          + <plain>**=**</plain> setValue(value: String): void
          + <plain>**=**</plain> getValue(): String
        }
      }
    }
    package "view.swing.map" {
      class "<plain>**±**</plain> NodeView" as NodeView {
        + <plain>**-**</plain> getMaxToolTipWidth(): int
      }
      class "<plain>**±**</plain> FreeplaneTooltip" as FreeplaneTooltip {
        + <plain>**=**</plain> setTipText(tipText: String): void
      }
    }
  }
  OptionPanelBuilder --> QuantityProperty : both tooltip dimensions
  FreeplaneTooltip --> ResourceController : both resolved lengths
  @enduml
  ```

  Remove the unused integer width cache along with its getter. Keep a single
  path for reading the two limits. The two property keys select dimensions,
  not different conversion rules.

  ```plantuml
  @startuml
  start
  :Open the width and height controls in Size Limits;
  :Show unitless values as px and retain explicit units;
  :Edit either dimension from 0 to 100000 in steps of 0.1;
  :Save changed lengths with units;
  :Reopen with the saved numbers and units;
  :Read both lengths for the next tooltip\nand round to Swing pixels;
  :Use at least one pixel for each dimension;
  :Apply the existing screen and placement limits;
  :Wrap HTML in the remaining text width\nor size the separate image viewer;
  stop
  @enduml
  ```

  Keep both controls in **Appearance → Size Limits**. Use the existing
  number spinner and unit selector for px, pt, in, mm and cm. Switching
  units converts the number. Saving an edit writes the number followed
  by a space and the selected unit. Do not rewrite an unchanged unitless
  value. Reset each setting independently to `10000 px`.

  Retain both labels. Remove the pixel restriction from
  `OptionPanel.toolTipManager.max_tooltip_width.tooltip` and
  `OptionPanel.toolTipManager.max_tooltip_height.tooltip` wherever present
  in the application translations. Keep each description in its language.

  Use the length editor's default range and step in the selected unit.
  Read both limits through `ResourceController.getLengthProperty()`
  without changing the getter or adding a fallback in the tooltip or
  the editor. Apply the one-pixel minimum to each rounded value.

  Cap HTML width at the usable screen width and image viewer width at
  screen width minus 80 pixels. Cap height at screen height minus 80 pixels
  and the space available at the popup location. Do not apply monitor
  scaling, display scaling or map zoom again.

  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `OptionPanelTest`
      - **+** `unitlessTooltipLimitsOpenAsPixelsWithoutAnEdit`: build
        both controls from the application's `/xml/preferences.xml`.
        Load 600 and 300 without units. Check the displayed numbers,
        selected pixel units and empty set of changes. Check both
        packaged defaults are `10000 px`. Check the spinner bounds
        of 0 and 100000 and the 0.1 step for each dimension.
      - **+** `tooltipLimitsKeepTheirUnitsAfterSavingAndReopening`: use
        the displayed controls to change one unit and then its number.
        Check unit conversion before the numeric edit, the changed key
        and value sent on OK, and the number and unit after reloading
        them into new controls. Cover each dimension, independent units
        and resetting one setting without rewriting the other.
    - **±** `FreeplaneTooltipTest`
      - **+** `tooltipLimitsScalePointsButNotPixels`: exercise the real
        length reader with configured strings. At a scaling factor of 1.5
        render enough text to fill both dimensions. Width `400 pt` and
        height `300` must produce the same size and line starts as
        `600 px` and `300 px` on a sufficiently large screen. Repeat
        with pixel width and point height. Check fractional rounding,
        no horizontal scrolling for text and no second scaling step.
        Isolate the scaling factor from other tests.
      - **+** `tooltipLimitsNeverRoundBelowOnePixel`: render HTML with
        width `0 px` and height `0.1 px`. Check a preferred size of one
        by one pixel. Repeat with just one small dimension and enough
        content to fill the other limit.
      - **±** `usesTheSmallerOfConfiguredAndUsableScreenWidth`: use actual
        length conversion for both dimensions, including values larger
        than the screen. Retain all size, wrapping and scrolling checks.
      - **±** `keepsImageUrisInTheImageViewer`: verify an explicit length
        for each dimension and the separate screen limits for image URIs.
    - **±** `StylesPanelPreviewTest`
      - **±** `showsTheFullFormattedSectionWhenTheRowClipsIt`: use the
        shared tooltip limits fixture instead of separate integer stubs.
        Both formatted section endings must remain accessible.
    - **=** `NodeTooltipTest`
      - **=** `wrapsAllSectionsAtTheAvailableTooltipWidth`: adapt
        `TooltipTestSupport.limits` to supply the same pixel limits to
        the length reader at both font scales. All sections still wrap
        independently of node widths and map zoom.
      - **=** `movesThePopupOnlyEnoughToFitTheScreen`: the popup respects
        the right and bottom edges without rewrapping.
  - **Automated checks:**
    - `:freeplane:check_translation`: the edited translation files meet
      the repository's translation formatting rules.
