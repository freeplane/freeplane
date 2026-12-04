# Task: Show notes in Dynamic SVG (HTML) exports

- **Task Identifier:** 2026-12-04-export-notes
- **Scope:** Export notes for nodes included in Dynamic SVG (HTML),
  independently of Freeplane's **Show notes in map** setting. Display the
  formatted note of the most recently selected node in a read-only HTML
  note panel, including a rendered image for a LaTeX note. Size **Notes**
  using the percentage chosen by the reader, not the note content. Use
  Freeplane's **Note panel position** at export time, with **Bottom**
  instead of **Left** or **Right** in narrow browser windows.
  Preserve notes drawn on the map when **Show notes in map** is enabled.
  Clicking the node body selects it even if the node has a link. Clicking
  the link icon opens the link without selecting the node that has the
  link. A link to a node in the export selects its target; browser
  navigation leaves selection and **Notes** unchanged. Reuse the link
  icon in the exported artwork; add one only where the artwork has none.
  Clicking empty map space clears selection without changing **Notes**.
  Clearing search likewise leaves **Notes** unchanged.
  Selecting a node without a note hides **Notes**. Include plain
  note text in the existing search alongside node labels and displayed
  details. Navigating to any search match reveals and selects its node.
  The note panel updates the same way as when clicking that node.
- **Motivation:** Readers of the exported map should be able to read node
  notes in the browser without opening the source map in Freeplane.
- **Scenario:** A map is exported with **Note panel position** set to
  **Right**. The reader opens the exported map in a wide browser window
  and selects a node with a note. The reader chooses **50%** beside the
  **Notes** heading to read the formatted note to the right of the map.
  Narrowing the browser window moves **Notes** below the map without
  changing the note or the chosen percentage. At **100%**, the map is
  hidden and the icons remain beside the **Notes** heading. Returning to
  **50%** restores the map. Clicking empty space clears the selection but
  keeps the note, icons, and chosen percentage. Selecting a node without
  a note hides **Notes**; selecting another node with a note restores it
  at **50%**. Searching for text found only in a note reveals and selects
  the node even if its branch is folded. Selecting a search match by
  its label or displayed details updates the panel in the same way.
  Selecting a node with a LaTeX note shows the rendered LaTeX in the
  panel; searching its source can find the node. On reload, the next node
  selected with a note shows only the **Notes** heading and icons at
  **0%**. Clicking the body of a linked node selects it and makes its note
  available without following the link. Clicking a link icon for a
  destination outside the export leaves the highlight and **Notes** as
  they were. A link to a node in the export selects that target and shows
  its note. Where the node artwork already has a link icon, that icon
  opens the link. Where it has none, the export shows an icon beside the
  node. If no exported node has a note, the export has no note panel.
- **Constraints:** Keep Dynamic SVG (HTML) a single file that works
  locally in Chrome, Firefox, Safari, and Edge. Preserve the export's
  view-root, filter, and folding behavior and leave the source map
  unchanged. Do not change other export formats or the destination of
  any map link.
- **Briefing:** The `freeplane_plugin_svg` module writes the Dynamic SVG
  (HTML) file from a Swing capture and a bundled HTML template. The same
  module contains headless export and local browser tests. In the core
  `freeplane` module, `MultipleImageIcon` draws icons and
  `MapViewExportCapture.ExportContext` exposes node painting to the SVG
  plugin.
- **Research:**

  ```plantuml
  @startuml
  participant NodeViewFactory
  participant ExportDynamicSvg
  participant DynamicSvgDocument
  participant "dynamic-svg.html" as Viewer
  actor Reader
  NodeViewFactory -> NodeViewFactory : Add rendered note to node content\nonly when Show notes in map is enabled
  ExportDynamicSvg -> ExportDynamicSvg : Paint node content as SVG\nCollect label and displayed details for search
  ExportDynamicSvg -> DynamicSvgDocument : Supply node artwork and searchText\nwithout separate note content
  DynamicSvgDocument -> Viewer : Embed validated JSON in exported HTML
  Reader -> Viewer : Search or follow a link to a node in the map
  Viewer -> Viewer : Reveal node and update its highlight
  @enduml
  ```

  - `NodeViewFactory.updateNoteViewer` transforms the `NoteModel` with
    a Swing component. `MarkdownRenderer` returns HTML and `LatexRenderer`
    returns an `Icon` in view mode; LaTeX rendering requires a non-null
    component. `HtmlUtils.objectToHtml` preserves HTML, escapes plain
    text, and converts an `Icon` into a PNG embedded in HTML.
  - `DynamicSvgDocument` and `dynamic-svg.html` both check the node
    record fields. The document's content security policy limits image
    loading to embedded data and blocks scripts from map content.
  - **Note panel position** is an application preference stored as
    `note_location`, with values `top`, `left`, `right`, and `bottom`.
    `freeplane.properties` defaults to `bottom`. The current viewer
    does not read it and uses an 850 CSS pixel width breakpoint for
    its toolbar.
  - `ExportDynamicSvgTest` checks the exported manifest and SVG artwork.
    `DynamicSvgDocumentTest` checks rejected manifests and document
    escaping. `DynamicSvgBrowserTest` opens an exported `file:` URL and
    checks search, node highlights, folding, link navigation, and the
    handling of map content that attempts to run as JavaScript.
  ```plantuml
  @startuml
  participant MainView
  participant LinkController
  participant MultipleImageIcon
  participant ExportDynamicSvg
  participant "dynamic-svg.html" as Viewer
  MainView -> LinkController : Add link icons to node icons
  LinkController -> MultipleImageIcon : Add link icon if the link style uses one
  ExportDynamicSvg -> ExportDynamicSvg : Paint node content as SVG\nCapture linkHref separately
  ExportDynamicSvg -> Viewer : Supply artwork and linkHref without link icon bounds
  Viewer -> Viewer : Wrap the entire artwork and node hit area in the link
  @enduml
  ```

  - `MainView` paints link icons in the same `MultipleImageIcon` as
    other icons. `LinkController` adds either a link-type icon or the
    icons for a decorated link. It can omit the link icon when the label
    is formatted as a hyperlink. The full icon row is not a suitable
    link target because it can contain unrelated icons.
  - `ExportDynamicSvg.artwork` translates node painting by three units
    to pad the SVG. Swing also applies component offsets and can scale
    the label while painting, so label coordinates do not necessarily
    match the exported SVG coordinates.
  - Checked `README.md`, `ai-specs/architecture-decisions/`, and
    repository documentation for the export and the note panel. The
    export's prior behavior is recorded in Add dynamic SVG export; no
    living document describes this export's note behavior and there is
    no project glossary.
- **Analysis:**
  - Keep notes drawn on the map when **Show notes in map** is enabled;
    also make those notes available in the note panel.
  - Include LaTeX notes in the note panel as embedded rendered images.
  - Let the reader choose **0%**, **25%**, **50%**, **75%**, or **100%**
    for the note panel so that its size does not depend on the note's
    length.
  - Start at **0%** on each load and keep the chosen percentage until
    reload, even while the panel is hidden for a node without a note.
  - Place the five rectangle icons beside the **Notes** heading, in
    place of the expansion arrow, not in the map controls. At **0%**,
    reserve only the space needed by the heading and icons without
    covering the map. At **100%**, hide the map but keep the heading
    and icons so the reader can restore it.
  - Read **Note panel position** at export time and use **Bottom** in
    narrow windows instead of **Left** or **Right** so that the map
    and note panel do not compete for width there.
  - Omit the note panel when no exported node has a note. Hide it on
    initial load and when the reader selects a node without a note.
  - Show read-only formatted notes with ordinary links, without running
    scripts or loading external images.
  - Search the LaTeX source text rather than the rendered image.
  - Select a node by clicking its body, including a node that has a link.
    Open the node's link only from its visible link icon so selection
    never follows the link. Do not require prior selection to follow it.
  - Do not select the node that has the link when the reader activates
    its link icon. Keep selection and **Notes** unchanged when the browser
    handles the link; select the target when the viewer follows a link to
    a node in the export.
  - Reuse the link icon already drawn in the node artwork, and add an
    icon only when the artwork has none so a linked node never gets a
    second icon just for the export.
  - Clear selection on a click outside the nodes in the map.
  - Apply the same note panel behavior to selection by search and by
    clicking a node.
  - Keep the last selected node's note, icons, and chosen percentage
    when the selection is cleared, until another node is selected.
  - Defer Chrome, Safari, and Edge verification until after handoff for
    review for Notes panel resizing, separate link icon activation, and
    preserving selection when the browser handles a link. The browser
    support requirement is unchanged.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "features" {
      package "note" {
        class "<plain>**=**</plain> NoteModel" as NoteModel {
          {static} + <plain>**=**</plain> getNote(node: NodeModel): NoteModel
        }
      }
      package "text" {
        class "<plain>**=**</plain> TextController" as TextController {
          + <plain>**=**</plain> getTransformedObject(\nnode: NodeModel,\nnodeProperty: Object,\ncontent: Object,\ncomponent: Component\n)\n: Object
          + <plain>**=**</plain> getIcon(object: Object): Icon
        }
      }
    }
    package "core.util" {
      class "<plain>**=**</plain> HtmlUtils" as HtmlUtils {
        {static} + <plain>**=**</plain> objectToHtml(object: Object): String
      }
    }
    package "plugin.svg" {
      class "<plain>**±**</plain> ExportDynamicSvg" as ExportDynamicSvg
    }
  }
  ExportDynamicSvg --> NoteModel : read note
  ExportDynamicSvg --> TextController : render note
  ExportDynamicSvg --> HtmlUtils : convert rendered note to HTML
  @enduml
  ```

  - Capture the current `NoteModel` on the Swing event dispatch thread
    only for nodes with `contentVisible` in the export. Capture notes
    from folded descendants without changing the saved folding state.
    Keep the existing SVG artwork capture and **Show notes in map**
    behavior unchanged.
  - Use `TextController.getTransformedObject` with the note and a
    temporary Swing label sized to the map viewport, with the note font
    and foreground. Do not depend on whether a note component is shown
    in the map. Where the result is an `Icon`, use
    `TextController.getIcon` and `HtmlUtils.objectToHtml` to produce an
    embedded PNG; otherwise convert the transformed text to HTML with
    `HtmlUtils.objectToHtml`. For a rendering failure, use the existing
    Freeplane content-rendering error text rather than failing the map
    export. Do not add a production dependency on either the Markdown or
    LaTeX plugin; use the registered text transformers.

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "core.resources" {
      abstract class "<plain>**=**</plain> ResourceController" as ResourceController {
        {abstract} + <plain>**=**</plain> getProperty(key: String): String
      }
    }
    package "plugin.svg" {
      class "<plain>**±**</plain> ExportDynamicSvg" as ExportDynamicSvg
      class "<plain>**±**</plain> DynamicSvgDocument" as DynamicSvgDocument {
        ~ <plain>**=**</plain> manifest: JsonObject
      }
    }
  }
  ExportDynamicSvg --> ResourceController : read note_location
  ExportDynamicSvg --> DynamicSvgDocument : supply note data and position
  @enduml
  ```

  - Add two required fields to each node in the embedded JSON:
    `noteHtml` is a nonempty rendered HTML string, or `null` for a
    missing or blank note. `noteImageText` is a nonempty plain-text
    string for an icon rendered from a note (the note source, including
    LaTeX source), or `null` otherwise. For a node with
    `contentVisible: false`, both fields must be `null`. Both
    `DynamicSvgDocument` and `dynamic-svg.html` reject missing or
    wrong-type fields, empty strings, note data on hidden nodes, and
    `noteImageText` without `noteHtml`. Add required root field
    `notePanelPosition` with string value `top`, `left`, `right`, or
    `bottom`. At export time read `note_location`; serialize `bottom`
    if the preference is missing or unrecognized. Both validators
    reject a missing or invalid `notePanelPosition`. No existing
    manifest field changes.

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "core.ui.components" {
      class "<plain>**±**</plain> MultipleImageIcon" as MultipleImageIcon {
        + <plain>**±**</plain> addLinkIcon(\nicon: Icon,\nnode: NodeModel,\noption: StyleOption\n)\n: void
        + <plain>**+**</plain> addLinkIcon(\nicon: NamedIcon,\nheight: Quantity<LengthUnit>\n)\n: void
        + <plain>**+**</plain> captureLinkIconBounds(paint: Runnable): Rectangle2D
      }
    }
    package "features.link" {
      class "<plain>**±**</plain> LinkController" as LinkController
    }
    package "view.swing.map" {
      class "<plain>**±**</plain> MapViewExportCapture.ExportContext" as ExportContext {
        + <plain>**±**</plain> paintNode(node: NodeView, graphics: Graphics2D): Rectangle2D
      }
    }
    package "plugin.svg" {
      class "<plain>**±**</plain> ExportDynamicSvg" as ExportDynamicSvg
      class "<plain>**±**</plain> DynamicSvgDocument" as DynamicSvgDocument
    }
  }
  LinkController --> MultipleImageIcon : identify link icons in the row
  ExportContext --> MultipleImageIcon : capture bounds during node painting
  ExportDynamicSvg --> ExportContext : paint artwork and obtain link icon bounds
  ExportDynamicSvg --> DynamicSvgDocument : supply artwork and linkIconBounds
  @enduml
  ```

  - Identify only the icons added for the node's link, including the
    icons for a decorated link. Keep them in the existing icon row with
    no change to painting or icon order. Record their union while
    painting node content for Dynamic SVG (HTML), applying the active
    graphics transform and clip. Scope capture to that paint call and
    clear it on exit, including if painting fails. Return `null` when no
    link icon is painted. Do not change Freeplane's on-map link behavior.
  - Add required node field `linkIconBounds`: `null` or an object with
    exactly four finite numbers `x`, `y`, `width`, and `height` in the
    node artwork SVG coordinate space, including its padding. Capture
    only when `linkHref` is nonempty and the node is visible; use `null`
    for unlinked or hidden nodes and for a linked node with no painted
    link icon. `DynamicSvgDocument` and `dynamic-svg.html` reject missing
    or invalid bounds, bounds on unlinked or hidden nodes, nonpositive
    sizes and bounds outside the artwork. Use the existing `linkHref`
    value and do not change the artwork or manifest dimensions.

  ```plantuml
  @startuml
  actor Reader
  participant "dynamic-svg.html" as Viewer
  participant "Map" as Map
  participant "Notes" as Notes
  Reader -> Viewer : Open the exported HTML
  Viewer -> Notes : Create hidden panel at 0% if notes are present\nPosition it using the export and window width
  Reader -> Viewer : Click the node body or navigate to a search match
  Viewer -> Map : Select node and update highlight
  Viewer -> Notes : Show selected node's note at chosen percentage\nor hide Notes and keep the chosen percentage
  Reader -> Viewer : Activate the link icon
  alt Target node in this export
    Viewer -> Map : Reveal and select target node
    Viewer -> Notes : Update Notes for target node
  else Browser handles navigation
    Viewer -> Viewer : Leave selection and Notes unchanged\nAllow browser navigation
  end
  Reader -> Viewer : Click empty space or clear search
  Viewer -> Map : Clear selection and remove highlight
  Viewer -> Notes : Keep note, icons, and chosen percentage
  Reader -> Notes : Choose a percentage beside the Notes heading
  Notes -> Notes : Keep heading and icons at 0%\nUse the selected share at 25%, 50%, 75%, or 100%
  Notes -> Map : Give remaining space to map\nHide map at 100%
  @enduml
  ```

  - In `dynamic-svg.html`, create a read-only panel labeled **Notes**
    only if an exported node has non-null `noteHtml`. Use
    `notePanelPosition` to place it relative to the SVG. At viewport
    widths of 850 CSS pixels or less, CSS places a **Left** or **Right**
    panel below the map. Above that width it returns to the exported
    position. **Top** and **Bottom** do not change with width. Reuse
    one panel so resizing preserves its content and chosen percentage.
  - Replace `details`/`summary` with a **Notes** heading and five
    rectangle buttons beside it, separate from the map controls. Fill
    each rectangle from the edge corresponding to the panel's current
    position. Use **0%**, **25%**, **50%**, **75%**, and **100%** for the
    tooltips and accessible button names; indicate the chosen percentage
    visually and to assistive technology. Keep the buttons beside the
    heading at all sizes and allow them to wrap if needed to fit.
  - At **25%**, **50%**, **75%**, or **100%**, the entire panel, including
    the **Notes** heading and icons, occupies that share of the area
    below the map controls (`#map-and-notes`). Use height for **Top** and
    **Bottom**, and width for **Left** and **Right**. Give the remainder
    to the map. At **100%**, the map is not visible or focusable. Map
    controls that compute geometry while the map is hidden use its last
    visible dimensions, not a zero-size box. At **0%**, hide the note
    content and reserve only enough space for the
    heading and icons at the current position; do not overlay the map.
    Let `#note-content` scroll inside the panel, independently of the
    heading and the map. Switching between notes at the same percentage
    must not change the panel's size. Start at **0%** and unset the
    selection on each load. Hiding the panel does not reset the percentage.
  - Parse note HTML in a detached `template`. Construct fresh HTML nodes
    for text, paragraphs, headings, line breaks, emphasis, links, lists,
    quotes, preformatted text, code, tables, and raster images. Preserve
    text-level inline styles (text and background colors, font family,
    size and weight, emphasis, alignment and decoration), and do not
    copy other styles or arbitrary attributes. Strip scripts, stylesheets,
    form controls, frames, and non-HTML elements with their active
    content; never insert the original markup into the live page.
    Preserve anchors with relative, fragment, HTTP(S), or mailto targets
    as ordinary browser links, not map navigation controls. Keep raster
    images only with embedded PNG, JPEG, GIF, or WebP data; use the alt
    text of an omitted image when present. Do not fetch or copy image
    files or alter the document's content security policy.
  - Match ordinary note text from the same filtered HTML that is shown
    in the panel. Keep word boundaries across blocks and line breaks and
    ignore markup and discarded content. For a rendered note image use
    `noteImageText` as its alternative text and as the searchable note
    text. Search notes alongside the existing node labels and displayed
    details using the existing case-insensitive substring matching and
    match navigation. Include notes on nodes in folded branches; a
    matching node is revealed, centered, and selected as before. If
    search changes the selected node while the map is hidden at **100%**,
    center that node when the map is next displayed, using the restored
    map dimensions. If selection is cleared before then, do not center
    the previously selected node.
  - Render the node artwork and its selection hit area outside the SVG
    anchor. For a painted link icon, overlay the `link-hitarea` rectangle
    only on `linkIconBounds`;
    it is transparent except for the keyboard-focus outline. For a
    linked node with `linkIconBounds: null`, reserve 24 SVG units to the
    right of the artwork in the browser's node layout and draw a link
    icon there, centered vertically. Include that space in node layout
    so the icon does not cover the artwork, neighboring nodes or the
    folding control. Both cases use the existing `node-link` anchor,
    accessible name, destination tooltip, keyboard activation, and
    browser handling. Unlinked nodes have no anchor or added icon.
  - Reuse the current node highlight to indicate selection. A plain click
    on the node body selects it without changing the map's folding, zoom,
    or pan. The map can gain or lose space if **Notes** becomes hidden
    or visible. Clicking empty map space, clearing the search, or
    getting no matches clears the highlight but leaves the note, icons,
    and chosen percentage unchanged. Hide **Notes** before a node is
    selected and when a node without a note is selected. Do not treat
    panning, modified clicks used for text selection, fold controls, or
    clicks in the panel as node selection or deselection. Make the
    visible link icon a separate link: clicking the node body never
    follows the link, and activating the icon does not require or select
    the node that has the link. A link icon for a target node within the
    export reveals and selects the target and updates **Notes** for that
    node, as for a search match. All other link icons let the browser
    handle navigation without changing the active node or **Notes**.
    Do not change any link destination.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `ExportDynamicSvgTest`
      - **+** `exportsNotesWithoutChangingShowNotesInMap`: Export the
        same map with the setting off and on. A folded descendant's note
        is present in both manifests, appears in its SVG artwork only
        when the setting is on, and the map's folding and setting are
        unchanged after each export.
      - **+** `omitsNotesOutsideTheExportScope`: Filter out a node with a
        unique note and export the map. Assert that the note is absent
        from the HTML and that a node with a blank note has null fields.
      - **+** `reportsNoteRenderingErrorsWithoutFailingTheExport`: A
        note transformer throws for one node; the export still succeeds
        and its manifest contains the note error text and the other nodes.
      - **+** `exportsTheCurrentNotePanelPosition`: Check the exported
        position for each of the four preference values and **Bottom**
        for a missing or unrecognized preference.
      - **+** `exportsPaintedLinkIconBounds`: Export a node with a link
        icon and an unrelated icon, a linked node with no painted icon,
        an unlinked node, and a linked ancestor retained without content
        by a filter. Check that the bounds match the painted link icon's
        coordinates including SVG padding, exclude the other icon, and
        are null for the other three nodes.
    - **±** `DynamicSvgDocumentTest`
      - **±** `escapesMapDataWithoutChangingLinks`: Add literal markup
        that would terminate the JSON element to note content. Verify
        that it stays inside the embedded JSON and round-trips unchanged.
      - **±** `rejectsInvalidManifestBeforeReplacingDestination`: Reject
        missing, empty, wrong-type, or inconsistent note fields, note
        content on a hidden node, and a missing or invalid note panel
        position without replacing the existing file. Also reject missing
        link icon bounds, malformed or out-of-artwork bounds, and bounds
        on an unlinked or hidden node.
    - **±** `DynamicSvgBrowserTest`
      - **+** `placesTheNotePanelUsingTheExportedPosition`: Open local
        exports for all four **Note panel position** values. Verify
        the panel's position relative to the map above 850 CSS pixels.
        At 850 CSS pixels, verify that **Left** or **Right** moves below
        the map and **Top** or **Bottom** stays in place. Widen the
        viewport again and verify the exported position is restored
        and that resizing did not change the note or chosen percentage.
      - **+** `sizesTheNotePanelWithoutUsingNoteContent`: Choose each
        percentage using the icons beside the **Notes** heading, with the
        panel above or below the map and to one side. Check that the size
        follows the chosen percentage and is unchanged when switching
        between short and long notes. Scroll the long note without moving
        the heading or the map. At **0%**, verify that the content is
        hidden and only the heading and icons take space beside the map.
        At **100%**, verify that the map is hidden and an icon restores
        it. Check the accessible button names and chosen percentage.
      - **+** `updatesTheNotePanelWhenNodesAreClicked`: Open a local
        export with two formatted notes and a node without a note. Check
        that **Notes** is initially hidden. Click a node with a note and
        check its highlight without moving the map. Choose **50%** and
        check the formatted HTML. Click empty map space and check that
        the highlight clears but the note and icons stay at **50%**.
        Choose **0%**, select another node, then choose **50%** to see
        its note. Select the node without a note and check that **Notes**
        is hidden. Re-select a node with a note and check that **50%** is
        restored.
      - **+** `leavesSelectionUnchangedWhenPanningOrFolding`: With a
        note selected, pan the map, use a folding control on another
        branch, and use the modifier for text selection on another
        node. Check that the highlight and note still refer to the same
        node.
      - **+** `searchSelectsNodesAndUpdatesTheirNotes`: Search for a
        phrase found only in notes, with one result in a folded branch.
        Use the match controls to reveal and select that node without
        changing **0%**. Choose **50%** and check its note. Match another
        node by its label or details and check its note at **50%**.
        At **100%**, select a different node through search and check
        that its note is shown and the map remains hidden. Return to
        **50%** and check that the match is centered. Clear the search
        and check that the highlight clears but the note and icons stay
        at **50%**.
      - **+** `rendersMarkdownAndLatexNotesInALocalExport`: Use the real
        Markdown and LaTeX text transformers through test-only
        dependencies on their plugins. Check formatted Markdown and a
        decoded, nonempty embedded PNG in the note panel on a local URL.
        Search for LaTeX source text not present in the node label and
        assert that it selects the node with the LaTeX note.
      - **+** `omitsTheNotePanelWhenNoExportedNodeHasANote`: Only an
        excluded node has a note; no note panel is rendered and its
        note text is not searchable.
      - **+** `keepsNoteMarkupReadOnly`: Select a note with formatted
        text, an ordinary link, and markup that attempts to add script,
        an event handler, an executable link, a form, or an external
        image. Check that the text and ordinary link remain and none of
        the disallowed elements, attributes, or URLs are active.
      - **+** `rejectsInvalidNoteFieldsInTheBrowser`: Open local HTML
        whose embedded JSON was changed after export to add note content
        to a hidden node, give a note field the wrong type, or set an
        invalid note panel position. Check that validation throws and
        the map and notes are not rendered.
      - **+** `usesPaintedLinkIconsAndAddsOnlyMissingIcons`: Open a local
        export with a painted link icon and another linked node without
        one. Verify that only the painted icon has the link's hit area in
        the first node, that no second icon is added, and that the second
        node has one clickable icon beside its artwork. Activate an icon
        with the keyboard as well as by clicking. Check that an unrelated
        icon and the folding control do not activate the link.
      - **+** `rejectsInvalidLinkIconBoundsInTheBrowser`: Open local HTML
        whose embedded JSON has missing, malformed, or out-of-artwork
        bounds, or bounds on an unlinked or hidden node. Check that the
        browser rejects the manifest without rendering the map.
      - **+** `selectsLinkedNodesWithoutFollowingLinks`: Click the body
        of nodes with a same-map link and a link outside the export.
        Check selection and the note without opening a new tab or
        revealing the same-map target. Click the selected node body
        again and check that its link still does not open.
      - **±** `internalLinksRevealAndCenterTargets`: Add a note to the
        target node. Verify that activating the icon on an unselected
        node still unfolds and centers the target, selects only the
        target, and updates the note panel.
      - **±** `preservesBrowserNavigationForOtherLinks`: Activate the
        link icon on an unselected node, first with no selection and
        then with a different node selected and its note displayed.
        Check that the browser's link action is not prevented and that
        the highlight and **Notes** do not change in either case.
      - **±** `clearsSearchFieldOnReload`: Set **Notes** to **50%**
        before reloading. Check that the panel is hidden after reload
        and the next node selected with a note shows **Notes** at **0%**.
  - **Manual tests:**
    - In Chrome, Firefox, Safari, and Edge, open an exported file from
      the file system and inspect a long, formatted note with a table
      and a LaTeX image in a short browser window. Check that the note
      scrolls independently and leaves the map usable when it is visible.
      Check that the filled part of each icon matches the panel position,
      including when a side panel moves below the map.
- **Implementation notes:**
  - **Tradeoffs:**
    - At **100%**, hide the SVG and take it out of the panel layout
      without using `display: none`. This keeps SVG bounds measurable
      for **Fit map** and the folding controls while the map is hidden.
