# Task: Preserve text wrapping and accommodate wide HTML content in nodes and tooltips

- **Ticket:** [#3041](https://github.com/freeplane/freeplane/issues/3041)
- **Scope:** Display wide embedded images and HTML tables in nodes and
  all HTML tooltips rendered by `FreeplaneTooltip` without making the
  surrounding text wrap at their width. Keep a visible tooltip accessible
  when moving between registered components within the same node.
  Include automated verification with each change.
- **Motivation:** A wide image can be cut off. Enlarging the entire HTML
  document to show it can also make the surrounding text difficult to
  read. The ticket reports the tooltip problem; the node problem was
  reproduced separately.
- **Scenario:** A paragraph wraps at 320 pixels. Adding a 1,200-pixel
  image below it leaves the line breaks unchanged. The node grows to show
  the whole image. In a tooltip with 400 pixels available for content,
  the paragraph still fits and scrolling reaches the image's right edge.
  If only 240 pixels are available, the paragraph wraps at 240 pixels.
- **Glossary:**
  - **Maximum node width:** The node setting used to determine text
    wrapping, not an absolute limit on the rendered node.
    - An embedded image or table may require a wider node.
  - **Wrapping width:** The width available for a line of text.
    - Wider content does not increase it.
    - The tooltip viewport can reduce it.

  ```mermaid
  flowchart LR
    M["Maximum node width"] -->|determines in the node| W["Wrapping width"]
  ```

- **Constraints:** Preserve text alignment, Freeplane scaling, map zoom
  and the dimensions of embedded images. Do not change saved maps.
- **Briefing:** The Swing node and tooltip renderers in `freeplane` share
  `SynchronousScaledEditorKit`. Nodes participate in map layout; tooltips
  use a scroll pane inside a popup. Changes to the shared editor kit can
  also affect style previews.
- **Research:**

  ```plantuml
  @startuml
  component "ScaledHTML" as node
  component "TextualTooltipRendererFactory" as tip
  component "StylesPanel" as styles
  component "SynchronousScaledEditorKit" as kit
  node --> kit : HTML label views
  tip --> kit : tooltip document
  styles --> kit : preview document
  @enduml
  ```

  - In standalone Java 21 Swing experiments, the fixed width on a
    generated HTML block also restricted the image or caused a scrollbar
    for text alone. Swing dropped CSS `max-width` but retained the
    experimental `data-wrap-width` attribute on the enclosing block.
  - Limiting line length alone placed centered and right-aligned text
    relative to the full image width. With paragraph layout limited,
    the rendered text matched the reference without wide content in
    36 comparisons across alignments, images and tables.
  - Four Freeplane scale factors (1, 96/72, 1.5 and 2), three map zoom
    levels (75%, 100% and 150%) and two viewport widths (400 and 900)
    gave 96 matching line-break comparisons across four fragments per
    document. They included nested and implicit paragraphs and a fragment
    without a specified width. Scrolling exposed the image's right edge
    at 1× and 2× graphics transforms. These were offscreen experiments,
    not application tests or measurements on different monitors.
- **Analysis:**
  - Use maximum node width to determine wrapping width so that the node
    can grow for content that cannot wrap without widening text lines.
  - Wrap text where possible, including long words, so that only content
    that cannot wrap needs horizontal scrolling in tooltips.
  - Limit tooltip width to the lesser of the configured maximum tooltip
    width and available screen width so that node position does not
    affect line breaks.
  - Align node tooltips with the node's left edge and shift them left only
    as far as necessary to fit on screen.

## Subtask: Nodes accommodate wide HTML content without changing text wrapping

- **Status:** review
- **Scope:** Apply the shared HTML paragraph layout to node text, visible
  details and notes displayed on the map. Verify rendered content and
  node dimensions across node shapes and zoom levels. Include SVG
  export tests for inline font replacement and visible details.
- **Motivation:** Part of an embedded image can disappear at the maximum
  node width even when the image needs more space. A wrapping width can
  also hide a change in natural text width from a font replacement test.
  Checking only notes can miss an error displayed instead of details.
- **Scenario:** A note displayed on the map contains an image wider than
  the maximum node width. The node grows to show the image. Node text
  and visible details keep their line breaks. Hiding the note removes
  its contribution to the node's size.
- **Constraints:** A node must work without the tooltip changes. Do not
  add scrollbars to nodes or change which content is visible.
  Confine the SVG corrections to tests in `freeplane_plugin_svg`.
  Preserve all existing assertions. Run the full Gradle test suite
  before the next commit.
- **Briefing:** Node labels are measured before painting. The node shape
  can adjust the space available for text, and visible labels can then
  receive more space than requested. The map applies zoom when painting;
  the label measures HTML in coordinates before that zoom.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class NodeViewFactory {
        ~updateNoteViewer(NodeView, int, int, UpdateCause): void
        ~updateDetails(NodeView, int, int, UpdateCause): void
      }
      class NodeView {
        ~update(UpdateCause): void
      }
      class ZoomableLabel {
        +setMaximumWidth(int): void
        +getMaximumWidth(): int
        #limitWidth(int, int): int
        #limitWidth(double, int): double
      }
      class MainView {
        +getPreferredSize(): Dimension
      }
      class DetailsView
      class ZoomableLabelUI {
        #layoutCL(\nJLabel,\nFontMetrics,\nString,\nIcon,\nRectangle,\nRectangle,\nRectangle\n)\n: String
      }
      class ContentPaneLayout {
        +preferredLayoutSize(Container): Dimension
        +layoutContainer(Container): void
      }
    }
    package core.ui.components.html {
      class "ScaledHTML.Renderer" as R {
        +getMinimumSpan(int): float
        +getPreferredWidth(): float
        +setWidth(int): void
      }
      class SynchronousScaledEditorKit {
        {static} +create(): ScaledEditorKit
        +getViewFactory(): ViewFactory
      }
    }
  }
  NodeView --> NodeViewFactory : updates visible content
  NodeView --> MainView : sets zoomed limits
  NodeViewFactory --> ZoomableLabel : sizes notes and details
  MainView --|> ZoomableLabel
  DetailsView --|> ZoomableLabel
  ContentPaneLayout --> ZoomableLabel : assigns common width
  ZoomableLabel --> ZoomableLabelUI : requests size
  ZoomableLabelUI --> R : measures HTML
  R --> SynchronousScaledEditorKit : uses paragraph factory from
  @enduml
  ```

  - The paragraph outside table cells takes its minimum from Swing's
    paragraph layout pool. The custom inline view can split long words.
    Paragraphs directly in table cells use Swing's width calculation.
  - During painting the label can expand the HTML view to the assigned
    width. The width used for line breaks is not stored separately.
    `ZoomableLabelUI` also calculates the rectangles used for link clicks.

  ```plantuml
  @startuml
  participant ZoomableLabelUI as UI
  participant "ScaledHTML.Renderer" as HTML
  participant "HTML paragraph" as P
  UI -> HTML : minimum horizontal span
  HTML -> P : minimum horizontal span
  P --> HTML : 0 for the paragraph with a 512 px image
  HTML --> UI : 0
  UI -> HTML : set width to 240 px
  HTML --> UI : 240 × 512 px
  @enduml
  ```

  - At 100% zoom the first 240 columns painted by `ZoomableLabel` matched
    the same columns at full width pixel for pixel; 62,546 non-white
    pixels fell outside the narrow label. A table instead reported an
    821-pixel minimum. This isolated the label, not a complete node.
  - `NodeView` takes the larger of the layout-specific maximum and
    the zoomed style width. `NodeViewFactory` passes the result to
    details and notes. `ContentPaneLayout` takes the largest visible
    preferred width and adds the visible heights.
  - Both `limitWidth` overloads cap the result even when the HTML
    minimum forced a wider label. Rectangle and bubble share one path.
    Variable insets and uniform ovals and hexagons use different shape
    calculations before the cap. A fork uses the label size directly.
    For a uniform narrow hexagon only the measured width enters the size
    calculation; its sloping edges start at a quarter of its height.
  - `NodeViewFactoryTest` verifies inherited and combined shape selection,
    not rendered HTML. `MapViewExportTest` exercises restoring inline
    HTML layout after font substitution. Neither checks the right edge
    of a wide image in the node.
  - `SvgExportFontLayoutTest` starts with a 175 px maximum node width
    and 150% zoom. It compares preferred HTML widths before, during
    and after export. A separate case compares exported lines and
    positions with a reference at a 112 px maximum node width.
  - `DynamicSvgTestMap` passes 280 px to the details and note viewers.
    Its attribute and tag setup supply a `NodeStyleController`, but
    `detailsAndNotes` alone does not. Measuring plain details requires
    the style's maximum node width. The note visibility case in
    `ExportDynamicSvgTest` does not check the details in the artwork.
  - `README.md` describes Freeplane and links to external documentation;
    it does not specify rendering. No project glossary or living document
    list was found.
- **Analysis:**
  - Apply the same rule to node text, visible details and notes displayed
    on the map because each can determine the width of the same node.
  - Supply the configured maximum node width in the test fixture because
    hiding details measures an empty string and needs the style width.
    Keep the rendering code and existing assertions unchanged.
  - Measure natural HTML width without a width limit in the SVG font
    restoration test because different fonts can reach the same
    wrapping width. Keep the separate restricted-width comparison.
  - Supply the details width in the SVG fixture and check the exported
    details so that a caught layout exception cannot pass unnoticed.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class "<plain>**±**</plain> ZoomableLabelUI" as UI {
        # <plain>**±**</plain> layoutCL(\nJLabel,\nFontMetrics,\nString,\nIcon,\nRectangle,\nRectangle,\nRectangle\n)\n: String
        + <plain>**=**</plain> getTextR(ZoomableLabel): Rectangle
      }
    }
    package core.ui.components.html {
      class "<plain>**±**</plain> ScaledHTML" as H {
        {static} ~ <plain>**=**</plain> createHTMLView(JLabel, String): Renderer
      }
      class "<plain>**±**</plain> ScaledHTML.Renderer" as R {
        + <plain>**+**</plain> setWrappingWidth(int): void
        + <plain>**+**</plain> requiresMoreThanWrappingWidth(): boolean
        + <plain>**=**</plain> getMinimumSpan(int): float
        + <plain>**=**</plain> getPreferredWidth(): float
        + <plain>**=**</plain> setWidth(int): void
      }
      class "<plain>**±**</plain> SynchronousScaledEditorKit" as Kit {
        {static} + <plain>**±**</plain> create(): ScaledEditorKit
        {static} ~ <plain>**+**</plain> createViewFactory(int): ViewFactory
        + <plain>**=**</plain> getViewFactory(): ViewFactory
      }
      class "<plain>**+**</plain> WrappingParagraphView" as P {
        ~ <plain>**+**</plain> WrappingParagraphView(Element, int)
        # <plain>**+**</plain> calculateMinorAxisRequirements(\nint,\nSizeRequirements\n)\n: SizeRequirements
        # <plain>**+**</plain> layout(int, int): void
      }
    }
  }
  UI --> R : supplies wrapping width before measuring
  H --> R : owns nested type
  R --> Kit : requests width-specific factory
  Kit --> P : creates outside table cells
  @enduml
  ```

  - For visible node text, details and notes, calculate the wrapping
    width during preferred-size measurement, before allowing extra room
    for the HTML minimum. Start with the existing maximum node width for
    that measurement, including any shape adjustment. Divide by map
    zoom as today, subtract both insets and any side icon and gap once.
    Reserve no horizontal space for an icon above the text. Keep at least
    one logical pixel for text. Respect an unlimited width without
    arithmetic on the sentinel. Do not apply display scale again.
  - Keep the value local to the label. When it changes, replace the
    renderer's view tree from the same parsed document with the new
    factory, detach the old root and reset the cached initial dimensions.
    Reuse the views for the same width. Carry the measurement through
    foreground-only renderer replacement. Recalculate before the next
    layout after a change of content, font, icon, shape, width or zoom.
    Never derive the wrapping width from the wider bounds during paint.
  - Factor the existing synchronous factory construction in one place.
    Keep the default factory for documents without a node measurement,
    including current tooltips and style previews. Keep synchronous
    images, explicit breaks, inline word splitting and Swing's handling
    of paragraphs directly inside table cells. Use the same wrapping rule
    for explicit and implicit paragraphs elsewhere, including nested blocks.
  - Outside table cells, retain Swing's vertical requirements. For the
    horizontal minimum take the largest minimum span among direct
    children other than `InlineView`, rounded up, or zero if none.
    Breakable inline text contributes no minimum.
    Clamp the natural preferred span
    to the wrapping width but never below that minimum. Count paragraph
    insets once. Keep the table's own minimum; do not rewrite HTML,
    author CSS or table widths.
  - Lay out paragraph rows at the smaller of the allocated width and
    the wrapping width. Keep the full allocation for painting and
    hit testing. Align text within the wrapping width even when a wider
    image or table determines the allocation. A short paragraph need
    not occupy its entire wrapping width.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.view.swing.map {
    class "<plain>**±**</plain> ZoomableLabel" as L {
      # <plain>**±**</plain> limitWidth(int, int): int
      # <plain>**±**</plain> limitWidth(double, int): double
      + <plain>**=**</plain> getLink(Point): String
    }
    class "<plain>**=**</plain> DetailsView" as D
    class "<plain>**=**</plain> MainView" as M {
      + <plain>**=**</plain> getPreferredSize(): Dimension
    }
    abstract class "<plain>**=**</plain> MainViewPainter" as Paint {
      ~ <plain>**=**</plain> getPreferredSize(): Dimension
    }
    abstract class "<plain>**=**</plain> ShapedPainter" as S
    class "<plain>**=**</plain> ForkPainter" as F
    class "<plain>**=**</plain> RectanglePainter" as Rect {
      ~ <plain>**=**</plain> getPreferredSize(): Dimension
    }
    class "<plain>**=**</plain> BubblePainter" as B
    abstract class "<plain>**=**</plain> VariableInsetsPainter" as V {
      ~ <plain>**=**</plain> getPreferredSize(): Dimension
      ~ <plain>**=**</plain> getPreferredRectangleSizeWithoutMargin(int): Dimension
    }
    class "<plain>**=**</plain> OvalPainter" as O
    class "<plain>**=**</plain> WideHexagonPainter" as W
    class "<plain>**±**</plain> NarrowHexagonPainter" as N {
      ~ <plain>**±**</plain> getPreferredSize(): Dimension
    }
  }
  D --|> L
  M --|> L
  M --> Paint : delegates size
  S --|> Paint
  F --|> S
  Rect --|> S
  B --|> Rect
  V --|> S
  O --|> V
  W --|> V
  N --|> V
  @enduml
  ```

  - Treat the HTML minimum as requiring extra width only when it exceeds
    the wrapping width from the same measurement. For that case preserve
    the full shape width including margins and border instead of capping
    it again. Use one decision for integer and fractional dimensions.
    Keep the existing minimum node width and ordinary upper bound for
    content that fits, explicit preferred sizes and non-HTML icons.
  - Retain shape proportions. For a uniform narrow hexagon with wide
    content, fit the measured rectangle including margins inside the
    sloping edges. For rectangle width w, height h and the existing
    height-to-width ratio r, the outer width must be at least both w
    and w/2 + h/r. Round outwards and account for the border. Other
    shapes retain their existing margin and uniform-size calculations.

  ```plantuml
  @startuml
  participant "Visible node content" as Node
  participant "HTML label" as Label
  participant "HTML paragraph" as P
  Node -> Label : measure with maximum node width
  Label -> P : wrapping width after shape, insets and icon
  P --> Label : minimum width and preferred width
  alt image or table needs more width
    Label -> Label : retain required width and shape margins
  else content fits
    Label -> Label : keep ordinary node width limits
  end
  Label --> Node : preferred size
  Node -> Node : take widest visible label or other component\nand sum visible heights
  Node -> Label : assign common width and label height
  Label -> P : paint at measured wrapping width
  @enduml
  ```

  - On initial display and each subsequent layout, show the full image
    and last table column without scaling them to fit. Reuse the same
    measurements for painting, link clicks and positioning adjacent
    content. When the widest content disappears, stop reserving its
    space. No change to map data, configured widths or visibility.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `WrappingParagraphViewTest`
      - **+** `wrapsTextWithoutShrinkingAnImage`: with an image in a
        separate paragraph, after a line break and in a nested block,
        compare line starts, rendered text and alignment to text alone
        at the same wrapping width. Check left, center and right. Paint
        through the image's last column at its original dimensions.
      - **+** `breaksLongWordsWithoutWideningTheParagraph`: ordinary
        words and a word too long for one line wrap and stay inside
        the wrapping width. A short paragraph keeps its natural width.
      - **+** `keepsTableCellsAndWrapsTheFollowingText`: an HTML table
        wider than the wrapping width retains its minimum and all cells;
        following text wraps as without the table. Check a fitting table
        and an ordinary paragraph inside a cell as controls.
      - **+** `keepsTheDefaultEditorKitIndependentOfNodeWidths`: alternate
        two different node widths and a default editor document. Neither
        node changes the other's layout or the default document's spans.
    - **+** `NodeHtmlLayoutTest`
      - **+** `showsWideContentInEveryNodeShape`: lay out and paint real
        main views for fork, bubble, rectangle, oval and both hexagons,
        including uniform configurations where supported. With a 240 px
        maximum at zoom 1, check a 512 × 512 image, a tall wide image
        and a wide table. Check edge pixels and last cell inside the
        painted bounds, intact margins, uniform proportions and space
        for following text. An image that fits must not force the node
        beyond the maximum node width.
      - **+** `widestVisibleContentDoesNotChangeOtherLineBreaks`: place
        wide HTML in turn in node text, details and notes on the map.
        Measure and paint the assembled node. Verify the common width,
        separate heights, unchanged line breaks and alignment of other
        text, and absence of clipping, overlap and scrollbars. Hide and
        show details and notes and remove the wide content; only visible
        content contributes and the node returns to its original size.
        Layout must not alter stored text, widths or the map's saved state.
        Use the same 240 px maximum node width for the model, the mocked
        style controller and the map at zoom 1. Hiding details must not
        log a caught exception from measuring the empty text.
      - **+** `remeasuresWhenWrappingWidthChanges`: on the same label
        change maximum node width below, at and above the image width,
        then remove the limit. Change the font, side icon, icon above
        text, foreground and shape. Verify fresh line breaks, height
        and complete image on repeat layout, including when outer width
        stays unchanged. Check ordinary minimum width, explicit preferred
        size and non-HTML icon behavior against unchanged controls.
      - **+** `keepsRenderedLinksClickableAtDifferentScales`: compare
        text and image bounds at map zoom 75%, 100% and 150% with
        Freeplane scale factors 1 and 1.5 in isolated processes. Compare
        point and pixel widths against the existing unit conversion.
        A point on a painted link resolves to its URL and a point off
        the link does not, before and after a wider label is shown.
    - **=** `MapViewExportTest`
      - **=** `restoresInlineHtmlLayoutWhenTheDefaultFontStaysUnchanged`:
        inline font layout is restored after normal and failed capture.
    - **±** `SvgExportFontLayoutTest`
      - **±** `restoresOriginalFontsAndLayoutAfterExport`: use
        `Integer.MAX_VALUE` instead of 175 for the maximum node width.
        For SVG and Dynamic SVG, the preferred HTML width must change
        during export. Check restoration of the original font, layout,
        zoom and map state after success and after a paint failure.
      - **=** `wrapsMixedFontHtmlUsingTheReplacementBeforeCapture`:
        retain the 112 px limit. Check line breaks and positions
        against the reference rendered with the replacement font.
    - **±** `ExportDynamicSvgTest`
      - **±** `exportsNotesWithoutChangingShowNotesInMap`: in
        `DynamicSvgTestMap.detailsAndNotes`, provide a
        `NodeStyleController` for the node with the same 280 px
        maximum width used for details and notes. Preserve existing
        attribute and tag setup. Check that the leaf's exported
        artwork contains `Details` both with notes hidden and with
        notes visible. Check the captured output for the absence of
        caught exceptions while measuring details.

## Subtask: Tooltips display wide HTML content within screen bounds

- **Status:** review
- **Scope:** Reuse the node subtask's paragraph layout for HTML tooltips
  in nodes, bookmarks, the attribute table and the Styles panel. Verify
  wrapping, scrolling and sizing for all four. Adjust only node tooltip
  positioning. Preserve physical unit conversion when the scaling
  factor supplied to `LengthUnit` is zero or negative.
- **Motivation:** In #3041, the right side of a wide image in a note or
  details cannot be reached. The node's position should not determine
  how much text fits on each line. At a zero scale, 2 cm converts to
  zero pixels, so a tooltip can select 1 px as the larger width.
- **Scenario:** A tooltip contains node text, hidden details and a note
  with a wide image. Moving the node near the right screen edge shifts
  the tooltip left without changing any line breaks. Scrolling reaches
  the right edge of the image. Without the image, the text alone needs
  no horizontal scrollbar. Long attribute values wrap. In bookmark and
  Styles panel tooltips, scrolling also reaches the end of wide content.
  These three components keep their existing placement rules.
  Hovering leaves keyboard focus where it was. Clicking in the tooltip
  allows text selection and copying, even in a separate popup window.
  If the scaling factor is set to zero or a negative value, 2 cm still
  converts to the same width as before. Pixel widths do not change.
- **Constraints:** Depends on the node subtask for shared paragraph
  layout. Retain independent wrapping widths for node text, notes and
  details, limited by the viewport. Keep vertical scrolling. Do not add
  wheel shortcuts or change menu selection.
- **Briefing:** The providers supply HTML, not Swing components.
  `FreeplaneTooltip` measures that HTML before `NodeTooltipManager`
  places the popup. The manager also handles non-node components.
  In `freeplane_api`, `Quantity.toBaseUnits()` multiplies each width by
  its unit's factor. All quantities of that unit share the factor.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package features {
      package mode {
        class ModeController {
          +createToolTip(NodeModel, Component, TooltipTrigger): String
        }
      }
      package text {
        class TextController
      }
      package note {
        class NoteController
        class NoteStyleAccessor {
          +getNoteCSSStyle(): String
        }
      }
    }
    package core.ui.components.html {
      class CssRuleBuilder {
        +withMaxWidthAsPt(float, Quantity<?>...): CssRuleBuilder
      }
    }
  }
  ModeController --> TextController : node text and details providers
  ModeController --> NoteController : note provider
  NoteController --> NoteStyleAccessor : note style
  NoteStyleAccessor --> CssRuleBuilder : note width
  TextController --> CssRuleBuilder : node and details widths
  @enduml
  ```

  - For a `MainView`, the providers wrap the body in a styled div.
    Node text uses the unselected node's maximum width. Notes and
    details each take the larger of that width and the corresponding
    style's explicit width, ignoring absent values. Each value becomes
    `(int) (zoom * width.toBaseUnits() + 0.5d)`, written as a fixed
    CSS width in pt. The note provider also does this for bookmarks at
    zoom 1; text and details omit their style there.
  - The providers match literal `<body>` tags. The combined document
    removes those tags, keeps the divs and separates providers with
    horizontal rules. A link can supply a different node's content.
    Only these providers use `withMaxWidthAsPt` in production.
    `NoteManager` also reads the note CSS for the editor, without
    requesting an HTML fragment.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class MainView {
        +createToolTip(): JToolTip
        +getToolTipLocation(MouseEvent): Point
      }
      class NodeTooltipManager
      class FreeplaneTooltip {
        +setTipText(String): void
        +getPreferredSize(): Dimension
      }
      class TextualTooltipRendererFactory {
        ~getTooltipRenderer(): JComponent
      }
    }
    package core.ui.components {
      class JRestrictedSizeScrollPane {
        +getPreferredSize(): Dimension
      }
      package html {
        class SynchronousScaledEditorKit {
          {static} +create(): ScaledEditorKit
        }
      }
    }
  }
  NodeTooltipManager --> MainView : asks for tooltip and location
  MainView --> FreeplaneTooltip : creates
  FreeplaneTooltip --> TextualTooltipRendererFactory : text
  TextualTooltipRendererFactory --> SynchronousScaledEditorKit : HTML
  TextualTooltipRendererFactory --> JRestrictedSizeScrollPane : contains editor
  @enduml
  ```

  - Bookmarks, the attribute table and Styles panel also use
    `FreeplaneTooltip`. Accepted image URIs use a separate viewer.
    The scroll pane is also used outside tooltips, including tag editors.
    `BookmarkButton` sets the orientation and base URL but does not set
    the tooltip's component. The attribute table can supply escaped
    cell text or a URI. The Styles panel uses this renderer only for
    clipped preview sections, not for its ordinary Swing tooltips.

  ```plantuml
  @startuml
  participant NodeTooltipManager as Manager
  participant FreeplaneTooltip as Tip
  participant TextualTooltipRendererFactory as Factory
  participant JEditorPane as Editor
  participant JRestrictedSizeScrollPane as Scroll
  Manager -> Tip : set text
  Tip -> Factory : configured limits capped at screen size minus 80 px
  Factory -> Scroll : maximum width less vertical scrollbar width
  Factory -> Editor : load HTML and measure
  opt preferred width exceeds reduced maximum
    Factory -> Editor : fix body width and toggle editable
  end
  Factory -> Editor : set size and freeze preferred size
  Manager -> Tip : preferred size
  Manager -> Manager : limit height to space below node
  Scroll -> Editor : set view size to viewport extent on resize
  @enduml
  ```

  - The vertical scrollbar is always present. Its width is subtracted
    from the outer limit before the scroll pane lays out its bars.
    The resize listener sets both dimensions even when content is
    larger. These are separate from the fixed widths in provider HTML.
  - The node requests a location below its content at the left edge.
    The manager passes that x coordinate to Swing without accounting
    for the popup width. It skips display if no height is available.
    `UITools.getScreenBounds` accounts for screen insets and origin.
  - `NodeTooltipManager` shows a focusable `JPopupMenu`, then asks the
    previous focus owner to take focus back. In a Java 21 Swing test,
    showing that menu caused a focus loss even when focus returned.
    With a non-focusable menu and a separate non-focusable window,
    dragging selected text but Ctrl+C did not copy it.
  - `CssRuleBuilderShould` checks the generated CSS width.
    `StylesPanelPreviewTest` paints the end of long tooltip sections.
    Neither checks node popup placement or scrolling to the last column.
    `StylesPanelLocalModificationTest` exercises real hover and popup
    bounds. `WrappingParagraphViewTest` checks default and node layouts.
    `BookmarkButtonConfigurator` requests placement above the button.
    `README.md` links to external documentation, not a local tooltip
    specification. No project glossary or living document list was found.

  ```plantuml
  @startuml
  participant UITools
  participant LengthUnit
  UITools -> UITools : getScaleFactor(resources)
  UITools -> LengthUnit : setScalingFactor(calculated scale)
  UITools -> UITools : use fallback for FONT_SCALE_FACTOR only\nif calculated scale is not positive
  @enduml
  ```

  - In fresh JVMs, either `OptionPanelTest` or
    `StylesPanelAssignmentTest` could initialize `UITools` with a
    mocked resource controller returning zero for display scale and
    resolution. The point and centimeter factors became zero while the
    font scale stayed at 1. Restoring the controller did not restore
    those factors. `LengthUnit.setScalingFactor` divides by the current
    point factor, so setting another scale after zero cannot repair it.
  - Without a current controller, the resource lookup throws before
    the length unit update. `UITools` catches the exception and uses
    the default font scale. `QuantityTest` checks conversions between
    centimeters and points, but not how changing the scaling factor
    affects conversion to base units.
- **Analysis:**
  - Use one HTML layout and scrolling path for all four callers because
    they share the same renderer and fixed body width workaround.
  - Apply node-specific positioning only to node tooltips so that the
    other components retain their own placement rules.
  - Preserve keyboard focus on hover but allow focus on click so that
    tooltip text can be selected and copied without interrupting typing.
  - Ignore zero and negative scaling factors in `LengthUnit` because
    it owns the shared conversion factors. Keep the current scale,
    which need not equal the default font scale.
  - Test conversion directly so that the result does not depend on
    display settings or on which class initializes first.
  - Keep scaling out of `OptionPanelTest` because other fixtures can
    initialize `UITools` first. Preserve existing assertions and the
    node layout fixture's maximum width.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package features {
      package text {
        class "<plain>**±**</plain> TextController" as Text
      }
      package note {
        class "<plain>**±**</plain> NoteController" as Note
        class "<plain>**±**</plain> NoteStyleAccessor" as Style {
          + <plain>**±**</plain> NoteStyleAccessor(ModeController, NodeModel, float, boolean)
          + <plain>**=**</plain> getNoteCSSStyle(): String
          ~ <plain>**+**</plain> getNoteTooltipDivStart(): String
        }
      }
    }
    package core.ui.components.html {
      class "<plain>**±**</plain> CssRuleBuilder" as Css {
        + <plain>**-**</plain> withMaxWidthAsPt(float, Quantity<?>...): CssRuleBuilder
      }
      class "<plain>**+**</plain> TooltipHtml" as Html {
        {static} + <plain>**+**</plain> openDiv(String, float, Quantity<?>...): String
        {static} ~ <plain>**+**</plain> wrappingWidth(Element, int): int
      }
    }
  }
  Note --> Style : note fragment
  Style --> Css : note style
  Text --> Css : node and details styles
  Style --> Html : note
  Text --> Html : node text and details
  @enduml
  ```

  - Keep provider selection, ordering, transformations, separators, note
    icon, fonts, colors and alignment. Keep the note editor's CSS unchanged.
    In generated tooltip divs, replace only Freeplane's fixed CSS width
    with `data-wrap-width`. Do not edit saved HTML or rewrite author CSS.
  - Use the same width calculation for all three fragments. Take the
    largest `(int) (zoom * width.toBaseUnits() + 0.5d)` among non-null
    inputs. Use the unselected node's maximum width for node text;
    include the corresponding explicit style width for details or notes.
    Use the displayed map's zoom and the target node's widths for links.
    Keep the bookmark note's zoom at 1 and do not introduce widths for
    bookmark fragments that lack them today.
  - Write positive widths as decimal logical pixels without a unit. Omit
    the attribute when no positive width applies. Keep it local to the
    tooltip document; no configuration, map data or identifier lookup
    is needed. Leave fragments without generated wrappers unmarked.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class "<plain>**±**</plain> NodeTooltipManager" as Manager
      class "<plain>**±**</plain> FreeplaneTooltip" as Tip {
        + <plain>**±**</plain> setTipText(String): void
        + <plain>**=**</plain> getPreferredSize(): Dimension
        + <plain>**=**</plain> doLayout(): void
      }
      class "<plain>**±**</plain> TextualTooltipRendererFactory" as Factory {
        ~ <plain>**±**</plain> TextualTooltipRendererFactory(\nString,\nURL,\nString,\nJComponent,\nComponentOrientation,\nDimension,\nboolean\n)
        ~ <plain>**=**</plain> getTooltipRenderer(): JComponent
      }
    }
    package core.ui.components {
      class "<plain>**=**</plain> UITools" as UI {
        {static} + <plain>**=**</plain> getScreenBounds(GraphicsConfiguration): Rectangle
        {static} + <plain>**=**</plain> getAvailableScreenBounds(Component): Rectangle
      }
      package html {
        class "<plain>**±**</plain> SynchronousScaledEditorKit" as Kit {
          {static} + <plain>**+**</plain> createForTooltip(int): ScaledEditorKit
          {static} + <plain>**=**</plain> create(): ScaledEditorKit
          {static} ~ <plain>**±**</plain> createViewFactory(int): ViewFactory
          + <plain>**±**</plain> getViewFactory(): ViewFactory
        }
        class "<plain>**+**</plain> TooltipHtml" as Html
        class "<plain>**=**</plain> WrappingParagraphView" as Paragraph {
          ~ <plain>**=**</plain> WrappingParagraphView(Element, int)
        }
      }
    }
  }
  Manager --> Tip : shows popup
  Manager --> UI : placement
  Tip --> UI : usable screen width
  Tip --> Factory : outer limits
  Factory --> Kit : available text width
  Kit --> Html : read enclosing width
  Kit --> Paragraph : apply wrapping width
  @enduml
  ```

  - Use the same HTML renderer for `MainView`, `BookmarkButton`,
    `AttributeTable` and Styles panel preview sections. Preserve each
    caller's component orientation, base URL and display properties.
    Use the tooltip's graphics configuration for sizing even without an
    owner component. Keep accepted image URIs on the existing viewer path
    with its existing limits.
  - Give each HTML tooltip its own editor kit and view factory. Share
    synchronous image loading, explicit breaks, inline word splitting
    and direct table-cell handling with nodes. Only the tooltip factory
    reads `data-wrap-width`. For each other paragraph, explicit or
    implicit, walk from its element up to the nearest enclosing width.
    Limit it to the available text width. Use that available width when
    the attribute is absent, invalid, nonpositive or overflows an int.
    Do not traverse the whole view tree, rescale widths or change the
    default kit, node layout or style preview documents.

  ```plantuml
  @startuml
  participant NodeTooltipManager as Manager
  participant FreeplaneTooltip as Tip
  participant TextualTooltipRendererFactory as Factory
  participant JEditorPane as Editor
  participant JScrollPane as Scroll
  Manager -> Tip : set HTML
  Tip -> Factory : outer width and height limits
  Factory -> Scroll : measure borders and vertical scrollbar
  Factory -> Editor : install tooltip kit and load HTML
  Editor --> Factory : minimum and preferred widths
  Factory -> Editor : lay out at chosen content width
  Editor --> Factory : height at that width
  Factory -> Scroll : size viewport and include required bars
  Tip --> Manager : preferred popup size
  opt node tooltip
    Manager -> Manager : fit x to usable screen without reflow
  end
  Manager -> Manager : apply existing height and placement rules
  opt separate popup window
    Manager -> Manager : allow focus on click, not on show
  end
  Manager -> Tip : show at final size without taking focus
  actor User
  User -> Editor : click and drag to select text
  User -> Editor : copy selection
  @enduml
  ```

  - Limit outer HTML tooltip width to the lesser of
    `toolTipManager.max_tooltip_width` and usable screen width, excluding
    system insets, not another 80 pixels. Do not use the space to the
    right of the pointer or node. Keep the existing maximum height,
    including `toolTipManager.max_tooltip_height` and screen height
    allowance, and the manager's vertical placement and height limits.
  - Use one standard `JScrollPane` instead of `JRestrictedSizeScrollPane`
    for HTML. Leave the latter unchanged for other uses. Keep the
    vertical scrollbar always present and the horizontal one as needed.
    From the outer limit subtract scroll pane and viewport border insets,
    the vertical scrollbar and editor insets exactly once. Allow at least
    one logical pixel for text. Set the document base before resolving
    relative images. Retain the existing HTML style rules and escaped
    text fallback on rendering errors.
  - Choose the document width as the natural preferred width limited
    to the available text width but never below the HTML minimum. Keep
    short text compact. Keep an image or table at its required width
    without widening text lines. Measure preferred height at that
    document width. Account for editor insets and any horizontal bar
    before limiting outer height. Do not add a fixed body width, toggle
    editability or force the editor to the viewport extent on resize.
  - The viewport must reach the full document in both directions after
    initial layout and pending resize events. Start at the top. Preserve
    scrollbar increments, link handling and menu behavior.
  - For text, show the popup without transferring keyboard focus. Do not
    request focus back after showing it. Keep the editor read-only and
    focusable on click, including in a separate popup window. Do not
    change the owner window's focus settings, subsequent popups or the
    image viewer's behavior.
  - On hover, keep the current tooltip triggers. For `MainView`,
    convert the requested left edge to screen coordinates.
    Clamp it between the usable left edge and usable right edge minus
    final popup width, then convert back to component coordinates. Keep
    the requested y and the existing behavior when no height is available.
    Do not modify the caller's point or reposition non-node tooltips.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.api {
    enum "<plain>**±**</plain> LengthUnit" as Unit {
      {static} + <plain>**±**</plain> setScalingFactor(double): void
      + <plain>**=**</plain> factor(): double
    }
    class "<plain>**=**</plain> Quantity" as Quantity {
      + <plain>**=**</plain> toBaseUnits(): double
    }
  }
  Quantity --> Unit : length factor
  @enduml
  ```

  ```plantuml
  @startuml
  participant UITools
  participant LengthUnit
  participant Quantity
  UITools -> LengthUnit : setScalingFactor(newFactor)
  alt newFactor <= 0
    LengthUnit --> UITools : return without changing any factor
  else
    LengthUnit -> LengthUnit : rescale in, mm, cm and pt as before
  end
  Quantity -> LengthUnit : factor()
  LengthUnit --> Quantity : current conversion factor
  @enduml
  ```

  - Check the input before dividing by the current point factor.
    Keep pixel conversion, `UITools`, map zoom and the test runner
    unchanged.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `CssRuleBuilderShould`
      - **-** `addWidth`: replace fixed CSS width with the logical width
        check in `writesTheLargestZoomedWidthWithoutFixingTheDivSize`.
      - **-** `considerZoomCalculatingWidth`: the same case checks zoom.
      - **-** `addMaxWidth`: the same case checks maximum selection.
      - **-** `ignoreNullWidth`: replaced by `omitsMissingWidths`.
    - **+** `LengthUnitTest`
      - **+** `keepsLengthConversionsWhenTheScalingFactorIsZeroOrNegative`:
        save the current point factor. Double it and check that 2 cm
        converts to twice the original number of base units while 1 px
        stays 1. Set the factor to zero and then to a negative value.
        After each call, check that both conversions remain unchanged
        at the doubled scale. Restore the saved factor in `finally`.
        Use `LengthUnit` and `Quantity` directly without UI code or mocks.
    - **=** `UIToolsDisplayScaleTest`
      - **=** `usesDisplayScaleWithoutMonitorDpiOnTheNativeWindowsPath`:
        preserve the point conversion and display scale calculation.
      - **=** `keepsMonitorSizeHiddenByDefaultOnWindowsJava21`:
        preserve monitor size visibility.
      - **=** `usesStartupMonitorDpiWithoutTheNativeWindowsPath`:
        preserve the calculated screen resolution and display scale.
    - **=** `OptionPanelTest`
      - **=** `loadedValueCancelsPendingRemoval`: loading a value still
        cancels pending removal. Keep the original fixture without
        scaling stubs or explicit initialization of `UITools`.
    - **+** `TooltipHtmlTest`
      - **+** `writesTheLargestZoomedWidthWithoutFixingTheDivSize`:
        check unit conversion, rounding and the largest of mixed widths
        in either order. The style survives without a CSS width.
        Check in isolation and in the same JVM after either
        `OptionPanelTest.loadedValueCancelsPendingRemoval` or
        `StylesPanelAssignmentTest.focusRectangleEndsBeforeAssignAndRemoveButton`
        initializes the scale first.
      - **+** `omitsMissingWidths`: ignore nulls among valid widths and
        omit the attribute when no positive width remains.
      - **+** `limitsParagraphsToTheNearestWidthAndTheViewport`:
        parse nested divs, implicit and explicit paragraphs and siblings.
        Check a narrower and wider viewport, no attribute, invalid text,
        zero, negative and overflowing values.
    - **+** `FreeplaneTooltipTest`
      - **+** `keepsTextAlignedWhenAnImageOrTableNeedsMoreWidth`:
        compare rendered line breaks and horizontal text positions with
        and without wide content in otherwise identical left, centered
        and right-aligned sections. Check independent widths, paragraph
        margins, explicit breaks and an unmarked section. Alternate two
        tooltip widths to expose shared state. Check that the same
        attribute has no effect on a node or default preview document.
      - **+** `wrapsLongWordsWithoutHorizontalScrolling`: a long word
        and ordinary prose fit the actual viewport, including when a
        fragment width exceeds it. Short text uses less than the limit.
      - **+** `scrollsToTheLastColumnAndTheLastLine`: after resize
        events, scroll both bars and paint the viewport. Check the last
        table column and final text, including when the horizontal bar
        reduces the available height. Content that fits exactly needs
        no horizontal bar.
      - **+** `usesTheSmallerOfConfiguredAndUsableScreenWidth`: check
        outer bounds on both sides of the limit with oversized HTML.
        Count insets and bars once. Check configured and screen height
        limits separately and the initial top position.
      - **+** `keepsImageUrisInTheImageViewer`: an accepted image URI
        uses the viewer and its original size limits, not HTML layout.
    - **+** `NodeTooltipTest`
      - **+** `wrapsEachSectionAtItsOwnWidth`: render combined provider
        HTML for a minimized node with hidden details and a note, then
        for a linked node with different widths. Compare line starts
        with separately wrapped text at the expected widths. Cover
        absent, smaller and larger style widths, display scales 1 and
        1.5 and map zooms 75%, 100% and 150%. Check section order, note
        icon setting, colors, alignment and unchanged map content.
        Verify that the note editor still receives its font, color and
        alignment CSS without a width or tooltip markup.
      - **+** `showsTheRightEdgeOfAWideNoteOrDetailsImage`: hover a
        node with a relative image in each location in turn. After the
        popup settles, scroll to the end and check the rightmost painted
        pixels and image dimensions. Without the image, the same text
        wraps identically without a horizontal bar. Check a rendered
        link still resolves to its target at the clicked position.
        Check that an open menu prevents the popup from appearing.
      - **+** `keepsFocusOnHoverAndAllowsCopyingSelectedTextOnClick`:
        check both a popup inside the frame and a separate popup window.
        The original component must not lose focus on hover. Click and
        drag across rendered text, then verify editor focus and the
        copied text.
      - **+** `movesThePopupOnlyEnoughToFitTheScreen`: hover the same
        node where the tooltip fits and near the right screen edge.
        Compare actual popup bounds, line starts and width. Check left
        alignment or the exact shift, placement below the node, height
        limited by remaining space and no popup without space. Include
        coordinate checks with a nonzero screen origin and insets.
    - **+** `BookmarkTooltipTest`
      - **+** `scrollsAWideNoteAboveTheBookmark`: open the bookmark
        tooltip. Check placement above the button where space permits,
        orientation, note wrapping at zoom 1, unmarked text constrained
        by the viewport and the visible end of a relative image.
    - **+** `AttributeTooltipTest`
      - **+** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`:
        hover a clipped long value containing markup characters. Check
        literal text, bounded width, vertical access to the last line
        and unchanged placement relative to the table.
    - **=** `StylesPanelAssignmentTest`
      - **=** `focusRectangleEndsBeforeAssignAndRemoveButton`: after
        `OptionPanelTest`, the focus rectangle still has the expected
        scaled stroke width and stops before the buttons.
    - **±** `StylesPanelPreviewTest`
      - **=** `wrapsOnlyTheRemainingStyleIconsBelowTheBorder`: after
        `OptionPanelTest`, the minimized row still shows the red and
        blue icons and expansion wraps only the remaining icons.
      - **=** `sharesPreviewWidthBetweenStyleIconsAndName`: after
        `OptionPanelTest`, the wide row still shows the red, blue and
        orange icons alongside the style name.
      - **+** `scrollsWideContentInAClippedPreviewSection`: hover the
        clipped section and check its requested position where it fits,
        text wrapping and the last column after horizontal scrolling.
      - **=** `showsTheFullFormattedSectionWhenTheRowClipsIt`: the ends
        of long details and note sections still paint in their colors.
    - **=** `WrappingParagraphViewTest`
      - **=** `keepsTheDefaultEditorKitIndependentOfNodeWidths`:
        default layout remains independent of node wrapping widths.
- **Implementation notes:**
  - **Tradeoffs:**
    - The text popup keeps the menu itself non-focusable. A separate
      Swing window must still accept focus on click. Setting both window
      properties before it appears avoids a race between activation and
      restoring focus after display. The popup restores the properties
      when removed because Swing can reuse the window.

## Subtask: Keep tooltips accessible between registered components of the same node

- **Status:** review
- **Scope:** When the pointer moves between registered components of the
  same node, keep the current tooltip visible. Replace it only if the
  pointer stays over the new component for the configured tooltip delay
  and that component provides a tooltip. Leaving it cancels the pending
  replacement. In a table, the delay applies to one cell at a time:
  moving to another cell starts a new delay.
- **Motivation:** The attribute table can lie between the node text and
  the node tooltip. Entering the table immediately dismisses the node
  tooltip, preventing the pointer from reaching it along that path.
- **Scenario:** The node tooltip is open below the attribute table.
  Crossing several cells in less than one delay per cell keeps it open,
  even if the whole trip takes longer than the delay. Pausing in one cell
  for the full delay shows its tooltip instead, if it has one. Moving
  back from the table to the node text follows the same rule.
- **Constraints:** Use membership in the same node's content, not an
  explicit check for `AttributeTable`. Preserve tooltip placement and
  existing behavior when no tooltip is visible, when moving between
  different nodes and when either component is outside a node.
- **Briefing:** `NodeTooltipManager` handles both the node and its
  attribute table. The pointer can leave one registered component
  without leaving the node's content. The popup is not part of that
  content and can be in a separate window.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class NodeView {
        +getContent(): JComponent
      }
      class MainView
      package attribute {
        class AttributeTable
      }
      class NodeTooltipManager {
        +registerComponent(JComponent): void
        +hideTipWindow(): void
        +getInitialDelay(): int
      }
    }
    package core.ui {
      class MouseInsideListener {
        +isMouseInside(): boolean
        +disconnect(): void
      }
    }
  }
  NodeView --> MainView : node text
  NodeView --> AttributeTable : optional content
  NodeTooltipManager --> MainView : registered by NodeViewFactory
  NodeTooltipManager --> AttributeTable : registers itself
  NodeTooltipManager --> MouseInsideListener : content and popup
  @enduml
  ```

  - Only `MainView` and `AttributeTable` are registered within a node.
    The same manager also handles bookmark buttons, the Styles panel
    list, the active filter condition combo box and attribute tables
    outside nodes. `AttributeView` adds the table container to node
    content only in its reduced view.

  ```plantuml
  @startuml
  participant MainView as Main
  participant NodeTooltipManager as Manager
  participant AttributeTable as Table
  participant Timer as Enter
  Main -> Manager : hover
  Manager -> Manager : show node tooltip after initial delay
  Table -> Manager : pointer enters table
  Manager -> Manager : hide node tooltip and disconnect listeners
  Manager -> Enter : restart
  Table -> Manager : pointer moves to another cell
  Manager -> Manager : update mouse event without restarting delay
  Enter -> Manager : delay expires
  Manager -> Table : getToolTipText(latest event)
  @enduml
  ```

  - The initial delay is `toolTipManager.initialDelay` (default 750 ms,
    minimum 0). The separate 150 ms exit check already tracks the whole
    content for `MainView`, but only the registered component otherwise.
    Crossing the empty space beside the table did not reproduce the
    reported dismissal.
  - The manager checks the selected menu path before showing a tooltip.
    Swing puts the tooltip's own `JPopupMenu` on that path. The table
    renderer can return text, an image URI or no tooltip.
  - `NodeTooltipTest` and `AttributeTooltipTest` exercise separate
    popups, not movement between their components. `TooltipTestSupport`
    dispatches mouse events and processes Swing events while waiting.
    `README.md` links to external documentation. No local tooltip
    specification, project glossary or living document list was found.
- **Analysis:**
  - Keep the current tooltip visible within the same node so that the
    pointer can reach it without suppressing tooltips on the way.
  - Apply the configured delay separately to each component and table
    cell so that time spent crossing other cells does not count.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package view.swing.map {
      class "<plain>**±**</plain> NodeTooltipManager" as Manager {
        + <plain>**=**</plain> registerComponent(JComponent): void
        + <plain>**±**</plain> hideTipWindow(): void
        + <plain>**=**</plain> getInitialDelay(): int
      }
      class "<plain>**=**</plain> NodeView" as Node {
        + <plain>**=**</plain> getContent(): JComponent
      }
    }
    package core.ui {
      class "<plain>**=**</plain> MouseInsideListener" as Inside {
        + <plain>**=**</plain> isMouseInside(): boolean
        + <plain>**=**</plain> disconnect(): void
      }
    }
  }
  Manager --> Node : identify shared node content
  Manager --> Inside : track content and visible popup separately
  @enduml
  ```

  - Confine production changes to `NodeTooltipManager`. Find each
    component's nearest `NodeView` and require both components to be
    that view's content or descendants of it. Two missing views, a
    shared map, the same model in different views or a parent and
    child node do not qualify. Track the full content for either
    component while its tooltip is visible.
  - Keep the component and mouse event for the visible tooltip separate
    from those awaiting the enter timer. Identify a table cell using
    `JTable.rowAtPoint` and `columnAtPoint` in table coordinates.
    A point outside the rows or columns cannot start a replacement.
    Other registered components need only component identity.

  ```plantuml
  @startuml
  participant "Registered component" as Component
  participant NodeTooltipManager as Manager
  participant "Enter timer" as Timer
  participant "Visible tooltip" as Tip
  Component -> Manager : enter another component or cell of the same node
  Manager -> Timer : restart with configured initial delay
  Component -> Manager : move within that component or cell
  Manager -> Manager : update event without restarting
  alt pointer leaves before expiry
    Manager -> Timer : cancel pending replacement
  else delay expires
    Timer -> Manager : check current component and cell
    Manager -> Component : getToolTipText(latest event)
    opt tooltip available and allowed
      Manager -> Component : createToolTip()
      Manager -> Manager : calculate placement and available height
    end
    alt replacement can be shown
      Manager -> Tip : hide
      Manager -> Manager : show replacement without another delay
    else no replacement
      Manager -> Manager : keep visible tooltip
    end
  end
  @enduml
  ```

  - Apply this rule only with a visible tooltip. Reuse the enter timer
    for each new component or cell, including changes within one table.
    Never restart it for movement inside the same component or cell.
    Returning to the source of the visible tooltip cancels replacement.
    After a lookup with no tooltip, do not retry on every mouse move.
  - On exit from the pending component, entry into the popup, a mouse
    press that dismisses the tooltip or any other dismissal, cancel
    pending work. A late timer event must not replace or reopen a popup.
    Keep the usual exit checks for leaving both content and popup.
  - At expiry require a still-visible source popup and a showing,
    eligible component still under the pointer in the same node content
    and, for tables, the same cell. Retain the existing editor, focus,
    tooltip preference and menu checks. Only the current tooltip alone
    on the selected menu path is exempt from menu suppression.
  - Keep the original popup and its scroll position until a replacement
    can be shown. Use the existing display path with the new component's
    tooltip text, location and size limits. Clear obsolete listeners,
    timer state and cached text on dismissal. Do not change rendering,
    focus handling or the configured delay.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `AttributeTooltipTest`
      - **+** `keepsTheNodeTooltipWhileCrossingCellsToReachIt`: show
        the node tooltip below a real attribute table in the same node.
        Cross multiple cells, spending less than one delay in each but
        longer in total. Enter the popup and wait past the last delay.
        Check that the same popup remains visible and scrollable.
      - **+** `replacesTheNodeTooltipAfterOneFullDelayInTheSameCell`:
        change rows and columns before expiry. Each change starts a
        full delay. Movement inside the final cell does not restart it.
        Check that the node tooltip stays until expiry, then only the
        final cell's tooltip appears at the table's usual position.
      - **+** `keepsTheNodeTooltipWhenTheCellHasNoTooltip`: wait over
        an unclipped cell, then move into the original popup. Check
        popup identity and scroll position throughout.
      - **+** `delaysReplacementWhenReturningFromTheTableToNodeText`:
        start with a visible cell tooltip. Move to node text and check
        replacement after the configured delay, not on entry.
      - **=** `wrapsAnEscapedCellValueWithoutHorizontalScrolling`:
        direct table hover still opens the cell tooltip.
    - **±** `NodeTooltipTest`
      - **+** `waitsSeparatelyForEachRegisteredComponentOfOneNode`:
        move between two registered non-table components within one
        node's content. Check the full delay for each and cancellation
        on returning to the source. Include a zero configured delay.
      - **+** `doesNotReopenADismissedTooltipAfterTheDelay`: dismiss
        during a pending replacement and process events beyond expiry.
        Check that no popup reappears. Verify that a real menu blocks
        replacement but the tooltip's own popup does not.
      - **+** `dismissesTheTooltipOutsideTheSameNode`:
        moving to a child node, a different view of the same model or
        a component outside node content still hides the old popup
        immediately. Two components outside nodes do not share a delay.
      - **=** `keepsFocusOnHoverAndAllowsCopyingSelectedTextOnClick`:
        hover still preserves focus and copying still works on click.
- **Implementation notes:**
  - **Tradeoffs:**
    - The replacement check uses the last mouse event's screen position
      rather than polling the pointer independently of Swing events.
      It converts that position to the component's current coordinates
      when the delay expires. Reusing the event's original table
      coordinates would identify the wrong cell if the table moved
      under a stationary pointer.
