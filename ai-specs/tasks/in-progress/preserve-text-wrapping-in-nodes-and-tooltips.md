# Task: Preserve text wrapping and accommodate wide HTML content in nodes and tooltips

- **Ticket:** [#3041](https://github.com/freeplane/freeplane/issues/3041)
- **Scope:** Display wide embedded images and HTML tables in nodes and
  node tooltips without making the surrounding text wrap at their width.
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
  - Align the tooltip with the node's left edge and shift it left only
    as far as necessary to fit on screen.

## Subtask: Nodes accommodate wide HTML content without changing text wrapping

- **Status:** review
- **Scope:** Apply the shared HTML paragraph layout to node text, visible
  details and notes displayed on the map. Verify rendered content and
  node dimensions across node shapes and zoom levels.
- **Motivation:** Part of an embedded image can disappear at the maximum
  node width even when the image needs more space.
- **Scenario:** A note displayed on the map contains an image wider than
  the maximum node width. The node grows to show the image. Node text
  and visible details keep their line breaks. Hiding the note removes
  its contribution to the node's size.
- **Constraints:** A node must work without the tooltip changes. Do not
  add scrollbars to nodes or change which content is visible.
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
  - `README.md` describes Freeplane and links to external documentation;
    it does not specify rendering. No project glossary or living document
    list was found.
- **Analysis:**
  - Apply the same rule to node text, visible details and notes displayed
    on the map because each can determine the width of the same node.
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

## Subtask: Tooltips display wide HTML content within screen bounds

- **Status:** backlog
- **Scope:** Reuse the node subtask's paragraph layout in node tooltips.
  Verify text wrapping, horizontal scrolling, sizing and positioning.
- **Motivation:** In #3041, the right side of a wide image in a note or
  details cannot be reached. The node's position should not determine
  how much text fits on each line.
- **Constraints:** Depends on the node subtask for shared paragraph
  layout. Retain independent wrapping widths for node text, notes and
  details, limited by the viewport. Keep vertical scrolling. Do not add
  wheel shortcuts or change menu selection.
