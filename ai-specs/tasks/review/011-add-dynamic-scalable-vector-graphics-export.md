# Task: Add dynamic SVG export

- **Task Identifier:** 2026-11-13-dynamic-svg
- **Scope:** Add Dynamic SVG (HTML), measure font-dependent text
  rendering with reusable glyph outlines in the SVG plugin exports,
  and use eligible embedded faces, an optional replacement font, or
  shared glyph paths for the text already exported by SVG and PDF.
  In SVG, preserve visible glyphs without outlines as embedded images.
  Discover the SVG replacement font choices without blocking Preferences.
  Subset embedded fonts in Dynamic SVG (HTML) where the subset can
  preserve selectable text. Preserve in-scope content and supported
  summary brackets when Dynamic SVG (HTML) cannot render other brackets.
  Keep in-scope connectors in Dynamic SVG (HTML), including Simulate
  edge connectors that use the HTML viewer's parent–child edge rendering.
- **Motivation:** Provide an interactive export, preserve selectable
  text or glyph appearance without depending on recipient fonts, avoid
  storing repeated glyph outlines, and open Preferences without waiting
  for font discovery.

## Subtask: Add Dynamic SVG (HTML)

- **Status:** review
- **Scope:** Integrate the functionality of
  [Freeplane Interactive HTML Companion](https://github.com/shlomiv/freeplane-interactive-html)
  into `freeplane_plugin_svg` as an additional export option implemented
  in Java, producing one `.html` file containing SVG, CSS, and JavaScript.
  Export current content, including unsaved changes, under the current
  view root and within the current filter scope. Include folded
  descendants within that scope and initialize the viewer with the
  current folding state. Include captured node artwork,
  branch folding, expand/collapse all, search, pan, zoom, fit, single-level
  summaries, and cubic connectors. The summary and connector contracts
  in this subtask describe the initial implementation; the follow-up
  subtasks specify their changes. Preserve custom-scheme links and delegate their handling to
  the browser instead of retaining the source viewer's HTTP, HTTPS, and
  mail restriction. Preserve relative links as written so that the HTML
  and referenced files can be distributed together with the same relative
  directory structure. Links to nodes within the exported map unfold the
  target's ancestors and center the target in the viewer. The option
  label is "Dynamic SVG (HTML)". Shared file-copy and ZIP options
  are outside this task and tracked in
  [Add shared HTML export file-copy and ZIP options](../in-progress/add-shared-export-file-copy-and-archive-options.md).
- **Motivation:** Make the interactive export available from Freeplane
  without a separate Python launcher, temporary application profile, or
  scripting setup.
- **Scenario:** Current content, including unsaved changes, is exported
  under the current view root and within the current filter scope.
  Folded descendants within that scope remain available for unfolding.
  The exported HTML file opens in a browser without Freeplane and starts
  with the current folding state. Branches can be folded and unfolded.
  Node text and captured details can be searched, and the map can be
  panned, zoomed, and fitted to the available area. Activating a link to
  a node within the exported map unfolds the target's ancestors and
  centers the target in the viewer. Custom-scheme links remain present.
  Activating them delegates to the browser and any installed handler.
  Unsupported summary structures or connector shapes produce a clear
  export error rather than silently omitted elements. If requested font
  embedding cannot be completed, export continues with affected text
  dependent on fonts available on the recipient's machine and warns
  about incomplete embedding.
- **Constraints:**
  - Keep the existing SVG, PDF, and HTML export options available.
  - Reuse "Embed fonts into SVG"
    (`org.freeplane.plugin.svg.export.svg.embed_fonts`). When enabled,
    embed browser-compatible fonts where possible and warn if embedding
    is incomplete. Fonts that cannot be embedded remain dependent on
    fonts available on the recipient's machine. When disabled, use fonts
    available on the recipient's machine without an incomplete-embedding
    warning. Do not introduce independent font-export settings or apply
    the PDF-specific text-to-shapes setting to this export.
  - Support Chrome, Firefox, Safari, and Edge, including opening the
    exported artifact locally. Link behavior remains subject to browser
    restrictions and installed handlers.
  - Do not rebase relative links to the source map or HTML output
    location. Distribution must preserve the relative directory structure
    needed by those links.
  - Preserve the source map and its view state during export, including
    failed export.
  - Do not begin implementation without separate explicit approval.
    Do not change unrelated work in the repository.
- **Briefing:** `freeplane_plugin_svg` contains `Activator`, `ExportSvg`,
  and `ExportVectorGraphic`. `ExportController` and `IExportEngine` provide
  the existing export registration and invocation mechanism. The source
  exporter uses Freeplane's Swing renderer and Batik; browser interaction
  is implemented in its HTML/CSS/JavaScript viewer.
- **Research:**

  ```plantuml
  @startuml
  component "Python companion" as Companion
  component "Freeplane" as Freeplane
  component "Groovy exporter" as Exporter
  component "SVG plugin / Batik" as Svg
  artifact "HTML with SVG and JSON manifest" as Html
  component "Browser viewer" as Viewer
  Companion --> Freeplane : launch with saved map
  Freeplane --> Exporter : invoke trusted script
  Exporter --> Freeplane : read map and capture renderer state
  Exporter --> Svg : generate node artwork
  Exporter --> Html : write
  Viewer --> Html : read
  @enduml
  ```

  ```plantuml
  @startuml
  participant "Groovy exporter" as Exporter
  participant "Freeplane map view" as View
  participant "Browser viewer" as Viewer
  Exporter -> View : unfold and lay out nodes for capture
  Exporter -> View : capture node artwork and connector geometry
  Exporter -> View : restore map view state
  Exporter -> Viewer : provide HTML with artwork and manifest
  Viewer -> Viewer : calculate layout and handle interactions
  @enduml
  ```

  - Updated source baseline:
    `918c34f2c1d593b4505fbc016c554b5210e94d24`, superseding
    `7bb8d6c09e15b0a066158b511d00ee7c19056f2b`. This includes merged
    [PR #4](https://github.com/shlomiv/freeplane-interactive-html/pull/4).
    Its exporter and viewer template are byte-identical to the
    previously inspected PR head
    `b8b0dc1cd6aaa714cdec3e5c23eb992efceca420`. Node artwork uses SVG
    text through Freeplane's existing graphics class; font embedding
    remains absent.
  - Upstream commit `fa1b005006394447de4863d169ed9367f8d9ed45`
    records GPL-2.0-or-later for authored content in `LICENSE`, `NOTICE`,
    `README.md`, and the Python packaging/companion SPDX headers. This
    verifies the licensing agreement previously reported for this task.
  - `freeplane/src/viewer/resources/freeplane.properties` defaults
    `org.freeplane.plugin.svg.export.svg.embed_fonts` to `true` and
    `org.freeplane.plugin.svg.export.pdf.convert_text_to_shapes` to
    `false`. The latter is currently a PDF-specific option.
  - Batik's SVG font embedding generates SVG font elements, not WOFF or
    WOFF2 web fonts. Following the existing setting therefore does not
    establish a browser-compatible implementation by itself.
  - Source viewer limitations include custom layout, single-level
    summaries, cubic connectors, and links restricted to HTTP, HTTPS,
    and mail. Connector labels are captured but not displayed. Initial
    map folding is not included in the viewer manifest.
  - `README.md` contains general application and contribution links,
    not export-specific instructions or a project document list. No
    project `glossary.adoc` or `glossary.md`, or existing SVG-plugin
    export guide, was found.

  ```plantuml
  @startuml
  set separator none
  package "Freeplane" {
    package "org.freeplane" {
      package "view.swing.map" {
        class MapView {
          - mapScroller: MapScroller
          - nodeViewFolder: NodeViewFolder
          - filterNodeViewFolder: NodeViewFolder
          - paintingMode: PaintingMode
          - zoom: float
          - scrollsViewAfterLayout: boolean
          + getRoot(): NodeView
          + getFilter(): Filter
          + preparePrinting(): void
          + endPrinting(): void
          + setZoom(float zoom): void
        }
        class MapScroller {
          - anchor: NodeView
          - anchorContentLocation: Point
          - scrolledNode: NodeView
          - scrollingDirective: ScrollingDirective
        }
        class NodeViewFolder {
          - unfoldedNodeViews: Set<NodeView>
          + foldingWasSet(NodeView view): void
        }
        package "link" {
          class ConnectorView {
            - arrowLinkCurve: Shape
            - arrows: List<Polygon>
            - stroke: BasicStroke
            + paint(Graphics graphics): void
          }
        }
      }
      package "plugin.svg" {
        abstract class ExportVectorGraphic {
          # createSVGGraphics2D(MapView view): SVGGraphics2D
        }
        class "ExportVectorGraphic.SVGExportGraphics2D" as ExportGraphics {
          - SVGExportGraphics2D(\nSVGGeneratorContext generatorCtx,\nboolean textAsShapes\n)
          + create(): Graphics
          + drawString(String s, float x, float y): void
          + drawString(\nAttributedCharacterIterator ati,\nfloat x, float y\n)\n: void
        }
      }
    }
    MapView *-- MapScroller : scrolling state
    MapView *-- NodeViewFolder : automatic folding
    ConnectorView --> MapView : resolves endpoint views
    ExportVectorGraphic +-- ExportGraphics : private nested class
  }
  @enduml
  ```

  - `MapView.setZoom` changes pending scrolling state. View folding also
    updates automatic folding state. Restoring only zoom, node folds,
    and viewport coordinates does not establish complete restoration.
  - Constructing a `MapView` calls `setMap`, registers a map-change
    listener, and can fire map-change events. A detached export view is
    not established as free of effects on the running application.
  - Native connector geometry and the SVG graphics implementation above
    are not exposed through an existing public capture operation. The
    source exporter's reflective access is not an integration API.
  - `freeplane_plugin_svg/build.gradle` already supplies FOP 2.11 and
    FontBox 3.0.3. Upstream sources for these exact versions expose font
    file discovery, font embedding URIs, PostScript names, TrueType
    subsetting, and embedding-restriction metadata. No WOFF2 encoder was
    identified in the inspected dependencies.
  - FontBox's `OS2WindowsMetricsTable` exposes restricted-embedding,
    no-subsetting, and bitmap-only flags. These flags alone do not
    establish permission to distribute an installed font as a web font.
  - Freeplane defaults to the Java logical font `SansSerif`. Mapping
    every font used during AWT painting, including logical fonts and
    glyph substitution, to an embeddable font file has not been
    established by this research.
  - `MapViewRootLifecycleTest` and
    `MapViewJumpOutContextRestorationTest` construct Swing views with
    mocked controllers and assert view registration, root history, and
    selection. They do not exercise an export-capture operation.
  - The root Gradle build supplies JUnit 4, Mockito, and AssertJ to
    subprojects. No SVG plugin tests or browser automation dependencies
    were found in the inspected source tree and Gradle files.

  ```plantuml
  @startuml
  participant ExportAction
  participant ExportDialog
  participant ExportSvg
  participant MapView
  ExportAction -> ExportDialog : export(..., singletonList(map.getRootNode()))
  ExportDialog -> ExportSvg : export(branches, destination)
  ExportSvg -> ExportSvg : createSVGGraphics2D(currentMapView)
  ExportSvg -> MapView : preparePrinting()
  ExportSvg -> MapView : getInnerBounds()
  ExportSvg -> MapView : print(graphics)
  ExportSvg -> MapView : endPrinting()
  @enduml
  ```

  - The existing export action passes the model root, but SVG output is
    painted from the current `MapView`. The action's input alone does
    not establish that a narrowed view root or filter is ignored.
  - The companion traverses every model child from the map root, then
    requires a native view for each node. It does not define a separate
    export policy for filtered maps or a view rooted inside the map.
  - `UITools.informationMessage` has an overload accepting a message
    type, allowing a standard warning dialog without a new browser
    control.
  - `NodeViewFactory` initializes content when a view is displayable.
    Its initialization registers the node view and fires creation hooks.
    Constructing an ordinary detached view does not by itself establish
    initialized export content without lifecycle effects.
  - `NodeModel.hasVisibleContent(filter)` excludes hidden summary
    markers and content rejected by the filter.
    `subtreeHasVisibleContent(filter)` includes ancestors needed for
    matching descendants. A node can therefore be needed for the tree
    without its text belonging in the output. `Filter.FilteredElement`
    distinguishes `NODE`, `CONNECTOR`, and `NODE_AND_CONNECTOR`;
    `Filter.isVisible(ConnectorModel)` applies connector filtering.
  - `SummaryNode.getSummaryLevel(root, node)` identifies native summary
    levels relative to a view root; level-1 groups can exist under
    different parents.
  - `NodeView.addChildViews` materializes children when unfolded and
    respects the view's hidden-children state. Native view folding can
    be changed without changing `NodeModel` folding.
  - `ConnectorShape` contains `LINE`, `LINEAR_PATH`, `CUBIC_CURVE`, and
    `EDGE_LIKE`. `ConnectorView` already separates connector-line
    visibility from its geometry calculation.
  - No JSON serializer or browser-test dependency was found in the SVG
    plugin or core dependencies. Maven Central contains Gson 2.13.2
    with Java 8 base classes and Selenium Java 4.38.0. Selenium can drive
    actual Chrome, Firefox, Safari, and Edge rather than substituting
    browser engines for those browsers.
  - `freeplane` tests add viewer, editor, and external resource
    directories to their runtime classpath. The editor resources
    contain `gentium-subset.ttf` and its SIL Open Font License, providing
    a repository-owned font fixture without installing a system font.
- **Analysis:**
  - Use Java in the SVG plugin so that export does not require the
    companion launcher or renderer access through a user script.
  - License the integrated exporter and viewer under GPL-2.0-or-later
    because the source author agreed to that license for the project.
  - Reuse Freeplane's existing GPL license text because a separate copy
    is unnecessary under the same license; retain upstream attribution
    and embed the license text in independently distributed HTML.
  - Reuse the SVG font-embedding setting and keep the PDF-specific
    text-to-shapes setting separate because their existing meanings are
    specific to those export formats.
  - Allow deviations from Freeplane's layout and link behavior because
    the exported map runs in a browser rather than in Freeplane.
  - Produce one HTML file containing SVG, CSS, and JavaScript so that the
    existing browser controls can be retained.
  - Preserve custom-scheme links rather than removing them because the
    exporter does not recognize their schemes; browser restrictions and
    installed handlers determine whether activation succeeds.
  - Unfold the target's ancestors and center the target when an internal
    node link is activated so that targets inside collapsed branches can
    be reached.
  - Preserve relative links as written so that the HTML and referenced
    files remain usable when distributed with the same relative
    directory structure.
  - Track shared file-copy and ZIP options separately so that they can be
    implemented and released for existing HTML exports independently of
    this exporter.
  - Export current content, including unsaved changes, and preserve the
    current folding state in the viewer so that the output represents
    the current map state.
  - Initially support single-level summaries and cubic connectors to
    keep the feature bounded. Fail clearly for unsupported summary
    structures or connector shapes rather than silently omitting those
    elements or producing incorrect output.
  - Continue export with recipient-machine fonts for text whose font
    cannot be embedded, and warn about incomplete requested embedding so
    that an unavailable or restricted font does not prevent export.
  - Respect the current view root and filter scope, while retaining
    folded descendants within that scope, so that filtered-out content
    and content outside the current view root are not included
    unintentionally.
  - Add PDFBox IO 3.0.3 explicitly because FontBox 3.0.3 requires its
    font-file I/O and the SVG plugin disables transitive dependencies
    for FontBox.
  - Keep export workflow and its capture context in
    `MapViewExportCapture`, while preserving private view state inside
    `MapView`, so that export workflow does not enlarge `MapView` or
    require exposing its private fields.
  - Proceed to review with Chrome, Safari, and Edge verification
    deferred and existing browser-startup exception skipping unchanged.
    This exception applies to the review checkpoint; it does not count
    skipped cases as passed or remove the browser-support requirement.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.plugin.svg" {
    class "<plain>**±**</plain> Activator" as Activator {
      + <plain>**=**</plain> start(BundleContext context): void
    }
    abstract class "<plain>**±**</plain> ExportVectorGraphic" as Vector {
      {static} # <plain>**+**</plain> SVG_EMBED_FONTS: String
      # <plain>**±**</plain> createSVGGraphics2D(MapView view): SVGGraphics2D
      # <plain>**+**</plain> createSVGGraphics2D(\nDimension size,\nBiConsumer<Font, String> textObserver\n)\n: SVGGraphics2D
    }
    class "<plain>**±**</plain> ExportVectorGraphic.SVGExportGraphics2D" as Graphics {
      + <plain>**±**</plain> create(): Graphics
      + <plain>**±**</plain> drawString(String s, float x, float y): void
      + <plain>**±**</plain> drawString(\nAttributedCharacterIterator ati,\nfloat x, float y\n)\n: void
    }
    class "<plain>**±**</plain> ExportSvg" as Svg {
      # <plain>**=**</plain> createGeneratorContext(\nDocument domFactory\n)\n: SVGGeneratorContext
    }
    class "<plain>**+**</plain> ExportDynamicSvg" as Exporter {
      + <plain>**+**</plain> export(List<NodeModel> branches, File chosenFile): void
      ~ <plain>**+**</plain> capture(\nMapViewExportCapture.ExportContext context\n)\n: DynamicSvgDocument
    }
    class "<plain>**+**</plain> DynamicSvgDocument" as Document {
      ~ <plain>**+**</plain> title: String
      ~ <plain>**+**</plain> manifest: JsonObject
      ~ <plain>**+**</plain> textByFont: Map<Font, String>
      ~ <plain>**+**</plain> write(\nPath destination,\nDynamicSvgFonts.Embedding embedding\n)\n: void
    }
    class "<plain>**+**</plain> DynamicSvgFonts" as Fonts {
      ~ <plain>**+**</plain> embed(\nMap<Font, String> textByFont,\nboolean enabled\n)\n: Embedding
    }
    class "<plain>**+**</plain> DynamicSvgFonts.Embedding" as Embedding {
      ~ <plain>**+**</plain> fontFaces: JsonArray
      ~ <plain>**+**</plain> warnings: List<String>
    }
    Activator --> Exporter : registers html export
    Exporter --|> Vector
    Svg --|> Vector
    Vector +-- Graphics : creates native SVG graphics
    Exporter --> Document : captures and writes
    Exporter --> Fonts : embeds captured text fonts
    Fonts +-- Embedding : returns fonts and warnings
    Document --> Embedding : serializes fonts
  }
  @enduml
  ```

  - Register only with `addMapExportEngine`, in the same modes as the
    existing SVG export. Use extension `html` and translation key
    `export_dynamic_svg_text` with value `Dynamic SVG (HTML)`; keep the
    existing SVG, PDF, and HTML registrations unchanged. The existing
    export dialog retains destination selection and overwrite handling.
  - Add `lib 'com.google.code.gson:gson:2.13.2'` to the SVG plugin for
    structured JSON serialization. Enable `serializeNulls()` and retain
    Gson's HTML-safe escaping; serialize map data as data, not as
    JavaScript source.
  - Add `lib ('org.apache.pdfbox:pdfbox-io:3.0.3') {transitive = false}`
    to the SVG plugin alongside FontBox 3.0.3. Keep the existing FontBox
    dependency and its disabled transitive dependencies unchanged.
  - The graphics-factory overload initializes Batik without printing a
    map. Preserve the existing generator-context dispatch, precision,
    gradient handling, text rendering, and rendering hints. A missing
    observer leaves the existing SVG and PDF behavior unchanged. Move
    the existing private `SVG_EMBED_FONTS` constant from `ExportSvg` to
    its superclass so both SVG exports read the same existing key
    without duplicated declarations; its value and behavior do not
    change. Observe actual text runs, including attributed runs and graphics
    returned by `create()`. Do not record fonts for text forced to
    shapes through `GraphicsHints.FORCE_TEXT_TO_SHAPE`.

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.view.swing.map" {
    class "<plain>**±**</plain> MapView" as View {
      ~ <plain>**+**</plain> withPreservedExportState(Supplier<T> operation): T
      ~ <plain>**+**</plain> prepareForExport(): void
      ~ <plain>**+**</plain> paintNodeForExport(NodeView node, Graphics2D graphics): void
    }
    class "<plain>**+**</plain> MapViewExportCapture" as Capture {
      + <plain>**+**</plain> MapViewExportCapture(MapView view)
      + <plain>**+**</plain> capture(Function<ExportContext, T> capture): T
    }
    class "<plain>**+**</plain> MapViewExportCapture.ExportContext" as Context {
      + <plain>**+**</plain> root: NodeView
      + <plain>**+**</plain> nodes: List<NodeView>
      + <plain>**+**</plain> initialFolding: Map<NodeModel, Boolean>
      + <plain>**+**</plain> paintNode(NodeView node, Graphics2D graphics): void
    }
    class "<plain>**±**</plain> MapScroller" as Scroller {
      ~ <plain>**+**</plain> withPreservedState(Supplier<T> operation): T
    }
    class "<plain>**±**</plain> NodeViewFolder" as Folder {
      ~ <plain>**+**</plain> withPreservedState(Supplier<T> operation): T
    }
    Capture +-- Context : provides scoped capture access
    Capture --> View : preserves state and uses native painting
    View --> Scroller : preserves scrolling
    View --> Folder : preserves folding histories
  }
  @enduml
  ```

  - These operations are internal renderer integration, not additions
    to the public scripting API. Use typed access within the classes
    that own state; do not use reflection or expose mutable state
    getters for export. The SVG plugin calls `MapViewExportCapture`
    directly; `MapView` has no public capture entry point or nested
    capture context. Scope traversal, temporary unfolding and folding
    restoration, callback orchestration, and context lifetime/scope
    checks belong to `MapViewExportCapture`. Package-private operations
    in `MapView` preserve its private state, prepare native painting and
    layout, and paint node content with its private painting mode.
  - Capture runs synchronously on the Swing event dispatch thread.
    Preserve the current view root and filter; do not switch views,
    change the model root, or construct an ordinary detached map view.
    Temporarily unfold native views under the current view root and
    lay them out at zoom 1. Do not change model folding or unlock
    encrypted content. Do not clear the view's hidden-children state.
  - Retain native views needed for content visible within the filter,
    their ancestor paths, and required summary markers. Content-hidden
    ancestors carry only the tree information needed to reach retained
    descendants: no artwork, label, search text, hyperlink, or fonts.
    Subtrees without retained content are absent from the output.
    The current view root follows native root-visibility behavior.
  - Read initial folding before temporary unfolding, using an existing
    native view where present and the controller's folding state for
    descendants not yet materialized. The callback receives an immutable
    node list and folding map, valid only during capture. Painting selects
    the native node-painting mode appropriate to the node's selection
    without changing selection; capture includes content, icons, and
    details painted by the native content component, with three pixels
    of padding added by the SVG plugin.
  - Restore folds, zoom, layout, printing state, painting mode, fit and
    printing bounds, both automatic folding histories, selection-driven
    folding state, and viewport coordinates in `finally`. Restore
    pending scrolling and the post-layout scrolling flag after restoring
    layout. Copy mutable point and rectangle values when saving state.
    Preserve selection, focus, current view root, root history, filter,
    map content, undo history, and save/dirty state. Never reset the
    model's changes-since-save counter to hide a mutation.

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.view.swing.map.link" {
    class "<plain>**±**</plain> ConnectorView" as Connector {
      + <plain>**±**</plain> ConnectorView(\nConnectorModel connectorModel,\nNodeView source,\nNodeView target,\nColor bgColor\n)
      + <plain>**+**</plain> ConnectorView(\nConnectorModel connectorModel,\nNodeView source,\nNodeView target,\nColor bgColor,\nboolean paintsConnectorLine\n)
      + <plain>**=**</plain> paint(Graphics graphics): void
      + <plain>**+**</plain> getExportGeometry(): ExportGeometry
    }
    class "<plain>**+**</plain> ConnectorView.ExportGeometry" as Geometry {
      + <plain>**+**</plain> curve: CubicCurve2D
      + <plain>**+**</plain> arrows: List<Polygon>
      + <plain>**+**</plain> stroke: BasicStroke
    }
    Connector +-- Geometry : returns detached geometry
  }
  @enduml
  ```

  - The connector constructor overload parameterizes complete-line
    capture without changing the map's connector-visibility setting.
    The existing constructor delegates with its existing visibility
    calculation. Capture only connectors accepted by the current filter
    whose endpoints have retained visible content. Native painting
    supplies the cubic curve, arrow polygons, and stroke; export geometry
    is detached from mutable renderer geometry. No alternate
    connector-painting implementation.

  ```plantuml
  @startuml
  participant ExportDialog
  participant ExportDynamicSvg
  participant MapViewExportCapture
  participant MapView
  participant DynamicSvgFonts
  participant DynamicSvgDocument
  participant "HTML viewer" as Viewer
  ExportDialog -> ExportDynamicSvg : export(branches, destination)
  ExportDynamicSvg -> MapViewExportCapture : capture(callback)
  MapViewExportCapture -> MapView : withPreservedExportState(operation)
  MapView -> MapView : save private state
  MapView -> MapViewExportCapture : operation
  MapViewExportCapture -> MapViewExportCapture : record scope and folds; unfold scoped views
  MapViewExportCapture -> MapView : prepareForExport(): zoom 1 and native layout
  MapViewExportCapture -> ExportDynamicSvg : capture(context)
  ExportDynamicSvg --> MapViewExportCapture : DynamicSvgDocument
  MapViewExportCapture -> MapViewExportCapture : invalidate context; restore folds in finally
  MapViewExportCapture --> MapView : captured document or error
  MapView -> MapView : restore private state and layout in finally
  MapView --> MapViewExportCapture : captured document or error
  MapViewExportCapture --> ExportDynamicSvg : captured document or error
  alt capture and restoration succeed
    ExportDynamicSvg -> DynamicSvgFonts : embed(captured text, existing setting)
    DynamicSvgFonts --> ExportDynamicSvg : font faces and warnings
    ExportDynamicSvg -> DynamicSvgDocument : write(destination, embedding)
    DynamicSvgDocument -> DynamicSvgDocument : render HTML\nwrite temporary sibling\natomic replace
    DynamicSvgDocument --> ExportDynamicSvg : success or error
    opt successful write with incomplete embedding
      ExportDynamicSvg -> ExportDynamicSvg : show standard Freeplane warning
    end
  else capture or restoration fails
    ExportDynamicSvg -> ExportDynamicSvg : show error; leave destination untouched
  end
  Viewer -> Viewer : load inline fonts\nhonor initial folds\nlayout and fit
  @enduml
  ```

  - Accept the existing map-export input for the current map; the
    actual exported root is `MapView.getRoot()`, not the model root
    passed by the export action. Check the current map through the
    existing export controller. Do not add branch-export registration
    or read the saved `.mm` file.
  - Use the current view root's transformed plain text as the HTML
    title, or `Mind map` when empty; do not derive the title from an
    excluded model root.
  - No destination is opened until capture and restoration succeed.
    Render a UTF-8 HTML document, write a temporary sibling file, and
    replace the destination using an atomic move. Delete the temporary
    file on failure. If atomic replacement is unavailable, report an
    export error rather than using a non-atomic replacement. Restore
    the waiting cursor on every outcome. Font warnings are shown only
    after a successful write; write errors remain export errors.
  - Resolve fonts through the SVG plugin's existing FOP font-detection
    policy and inspect files with FontBox. Match physical faces by
    PostScript identity and preserve intrinsic style and weight. Use
    family names that match the captured SVG text; matching a font file
    alone does not establish that the browser uses it. Embed complete
    standalone TrueType or OpenType font files as base64 data
    in the HTML, not Batik SVG font elements. Do not subset, rename, or
    convert fonts to WOFF/WOFF2. Preserve font metadata and enforce
    restricted-embedding and bitmap-only restrictions; using whole
    files respects no-subsetting restrictions. Font metadata is not a
    claim that every font license permits redistribution.
  - Unresolved logical/composite fonts, font collections, inaccessible
    or restricted files, unsupported font formats, and text requiring
    unresolved glyph substitution use recipient-machine fonts and
    contribute family/style/reason entries to the warning when embedding
    is enabled. Never guess that an unrelated physical file is the font
    AWT used. Disabling embedding performs no font discovery and
    produces no incomplete-embedding warning.
  - The viewer loads only inline font data before initial layout and
    fit. A browser font-load failure retains usable text and adds an
    incomplete-font message to the existing status area; it does not
    prevent viewer initialization or create another control.

  The JSON manifest is an internal contract between the Java writer
  and the bundled viewer. All fields below are required; nullable
  values are explicit. Arrays preserve native sibling order where
  relevant. Coordinates are finite numbers in zoom-1 artwork units.

  ```text
  Manifest:
    rootId: string
    nodes: Node[]
    links: Link[]
    summaries: Summary[]
    fontFaces: FontFace[]
  Node:
    id: string                  # unique
    parentId: string or null    # null only for exported root
    label: string
    searchText: string
    width: number
    height: number
    artwork: string
    topOrLeft: boolean
    firstGroup: boolean
    summary: boolean
    alwaysUnfolded: boolean
    collapsed: boolean
    contentVisible: boolean
    linkHref: string or null
  Link:
    sourceId: string
    targetId: string
    resolved: LinkStyle
    geometry: LinkGeometry
  LinkStyle:
    color: string               # #rrggbb
    alpha: integer              # 0-255
    shape: string               # CUBIC_CURVE
  LinkGeometry:
    zoom: number                # 1
    sourceAnchor: Point
    targetAnchor: Point
    sourceControl: Point
    targetControl: Point
    arrowPolygons: Arrow[]
    strokeWidth: number
    strokeDash: number[]        # empty means solid
    strokeCap: integer          # 0-2, BasicStroke meanings
    strokeJoin: integer         # 0-2, BasicStroke meanings
  Point:
    x: number
    y: number
  Arrow:
    end: string                 # source or target
    points: Point[]
  Summary:
    markerId: string
    startMarkerId: string
    parentId: string
    memberIds: string[]
    summaryChildIds: string[]
  FontFace:
    family: string
    style: string               # normal or italic
    weight: integer             # 1-1000
    format: string              # truetype or opentype
    data: string                # base64 complete font bytes
  ```

  Connector endpoints refer to retained content nodes. Anchors are
  artwork-relative; controls and polygons are endpoint-relative.
  Summary IDs refer only to retained tree entries; only groups with
  retained members and summary content produce a bracket. Both writer
  and viewer require this schema; do not add compatibility paths for
  companion manifests or guess replacements for missing fields.

  - A content-hidden ancestor or marker has empty `label`, `searchText`,
    and `artwork`, zero artwork dimensions, and null `linkHref`. Preserve
    IDs, sibling order, folding, side, and summary flags only when needed
    for retained descendants or summaries. Derive searchable text using
    `TextController.getPlainTransformedTextWithoutNodeNumber` and plain
    text from `DetailModel.getDetailText` for included content nodes.
    Do not serialize excluded content in diagnostics, titles, or unused
    fields. The exported root's parent is null even when its model has
    a parent.
  - Validate the retained tree, IDs, summary references, connector
    shapes, and geometry before writing. Support level-1 summaries as
    identified by Freeplane's summary-level rules, including separate
    groups under different parents. Reject higher summary levels,
    nested/overlapping marker groups, and malformed required markers
    with an explanation identifying the affected node. Filtering out a
    member is not an unsupported structure: retain only included
    members; if no bracket remains, render any remaining summary content
    through its retained tree path. Preserve summary-marker folding.
  - Reject in-scope connectors with `LINE`, `LINEAR_PATH`, or
    `EDGE_LIKE` shapes before capture. Geometry capture must produce a
    cubic curve and the expected arrow polygons. Connectors rejected by
    the current filter or crossing outside the exported scope are absent;
    unsupported content wholly outside scope does not prevent export.
    Connector labels are not added: the source viewer does not render
    them.
  - Bundle the adapted viewer at
    `freeplane_plugin_svg/src/main/resources/org/freeplane/plugin/svg/dynamic-svg.html`.
    Retain its existing controls and keyboard/pointer interactions;
    initialize `collapsed` from the captured state, honor
    `alwaysUnfolded`, and make expand/collapse-all act on retained
    branches, including content-hidden ancestor paths. Search and
    in-scope internal node links unfold every target ancestor, update
    layout, and center the target. Ordinary folding updates node,
    summary, and connector visibility together.
  - Retained ancestor paths participate in layout without exposing
    their excluded content. Search, status counts, node artwork, and
    node links use only `contentVisible` entries. Summary layout must
    traverse retained marker paths instead of assuming every parent
    has artwork. No additional toolbar control or production test API.
  - Preserve `NodeLinks.getLinkAsString` in `linkHref` and in anchor
    attributes without rebasing or a scheme allowlist. Intercept only
    fragment links to content inside this export. Other links, including
    targets outside scope, use ordinary browser navigation. Keep the
    source viewer's separate link hit area so node-link activation
    does not toggle folding or start panning.
  - Escape the HTML title and HTML-safe JSON, parse artwork as SVG,
    remove active artwork content and event attributes, and give each
    artwork's SVG IDs a unique prefix while rewriting local references.
    Keep images inline. Permit only the bundled viewer script to
    execute; map-supplied scripts remain inactive without filtering
    custom hyperlink schemes. Do not load scripts, styles, fonts, or display
    resources from the network or rely on browser storage or a server.
  - License the adapted exporter and viewer, including Java ports of
    source exporter code, under GPL-2.0-or-later. Preserve source
    attribution in `dynamic-svg-NOTICE.txt`; state GPL version 2 or
    later under the source-author agreement. Load `/license.txt` from
    Freeplane's core resources through `ResourceController`'s class
    loader; its source is
    `freeplane/src/editor/resources/license.txt`. Do not add a separate
    GPL license file. Record source URL and inspected commit identities,
    identify modifications, and include the notice and existing license
    text in the generated HTML without adding visible controls. Do not
    label the map content or fonts with that license.
    Do not copy the Python launcher, Groovy exporter, diagnostic
    `window.probe`, or companion registration path into production.
  - Add English translation entries in
    `freeplane/src/viewer/resources/translations/Resources_en.properties`:
    `export_dynamic_svg_text`, `dynamic_svg_unsupported_summary`,
    `dynamic_svg_unsupported_connector`,
    `dynamic_svg_font_embedding_incomplete`, and
    `dynamic_svg_export_failed`. Messages identify the affected node,
    connector shape, font family/style/reason, or write error as
    applicable. Use existing translation fallback for other languages;
    do not add a second font setting. Apply the project's translation
    formatting requirements during implementation.
  - Add Selenium Java 4.38.0 as a test-only dependency of the SVG plugin.
    Use one parameterized browser suite for Chrome, Firefox, Safari,
    and Edge; these browser names select drivers, not separate behavior
    implementations. Exercise locally opened generated HTML with
    standard browser settings. Browser/driver installation and Safari
    remote-automation permission are prerequisites; never enable
    permissions, change security settings, or bypass browser policies
    automatically. Missing prerequisites block verification rather than
    count as passed tests.
  - Include the core viewer/editor/external resources on the SVG
    plugin's test runtime classpath using the existing core test
    convention. Build test fixtures with native content components and
    the existing Swing/controller fixture pattern; do not substitute
    fixed SVG for renderer-capture acceptance tests. Use the existing
    Gentium resource for deterministic font-file tests, without
    installing a system font. Add state-preservation regression tests
    before changing renderer access or the graphics factory.
  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `org.freeplane.view.swing.map.MapViewExportTest`
      - **+** `capturesCurrentViewRootAndFilterScope`: capture through
        `MapViewExportCapture` with a narrowed root and active filter
        retains matching folded descendants and needed
        ancestor paths, without including unrelated subtrees.
      - **+** `recordsFoldingBeforeTemporaryUnfolding`: existing view
        folds and not-yet-materialized descendant folds are recorded
        before capture; all captured artwork uses zoom 1.
      - **+** `restoresViewStateAfterCapture`: capture leaves folds,
        zoom, printing state, automatic folding histories,
        selection-driven folding, selection/focus, viewport, pending
        scrolling, root/history, and filter unchanged, including after
        queued Swing work is processed.
      - **+** `restoresViewStateWhenPaintingFails`: a failing native
        painter receives the same restoration guarantees.
      - **+** `preservesMapContentAndSaveState`: saved and unsaved maps
        keep content, model folds, undo history, and the exact value
        from `getNumberOfChangesSinceLastSave`; capture does not mark an
        unsaved map as saved.
      - **+** `rejectsCaptureOutsideEventDispatchThread`:
        `MapViewExportCapture.capture` rejects non-EDT capture before
        changing view state.
    - **+** `org.freeplane.view.swing.map.link.ConnectorViewExportTest`
      - **+** `capturesCompleteCubicGeometryWithoutChangingVisibility`:
        selection-only and hidden native connector settings remain
        unchanged while capture obtains complete curves and arrows.
      - **+** `returnsDetachedConnectorGeometry`: translating returned
        curves or polygons cannot mutate native geometry or connector
        model inclinations; include self-connectors and both arrow ends.
    - **+** `org.freeplane.plugin.svg.ExportVectorGraphicTest`
      - **+** `retainsExistingVectorTextAndShapeBehavior`: SVG/PDF
        generator-context options, gradients, normal text, forced text
        shapes, attributed text, and child graphics retain their
        existing behavior after the factory change.
      - **+** `observesTextRunsAcrossChildGraphics`: captured fonts/text
        include attributed runs and child graphics, but not glyphs
        painted as shapes.
    - **+** `org.freeplane.plugin.svg.ExportDynamicSvgTest`
      - **+** `registersHtmlExportWithoutReplacingExistingExports`:
        installed SVG-plugin extensions expose the new label and HTML
        extension alongside the existing SVG, PDF, and HTML options.
      - **+** `exportsUnsavedContentAndCurrentFolding`: invoke the
        registered engine with a native renderer fixture; HTML contains
        unsaved text/artwork, current view scope, and initial folds.
      - **+** `exportsVisibleDetailsFromHeadlessView`: the headless
        native fixture lays out included node details; engine-generated
        HTML contains their artwork and searchable text.
      - **+** `doesNotSerializeFilteredOutContent`: unique excluded text,
        details, hyperlinks, and unrelated subtrees are absent even
        when an excluded ancestor is needed for a matching descendant.
      - **+** `reportsUnsupportedInScopeStructures`: parameterized
        nested/malformed summary structures and non-cubic connector
        shapes produce identifying errors, no silent omission, and no
        replacement of an existing destination.
      - **+** `retainsFilteredSummaryContentAndInScopeConnectors`:
        partial groups retain included content and valid references;
        node, connector, and combined filter modes exclude rejected
        content. Excluded connectors, endpoints, and unsupported content
        do not appear or cause rejection.
      - **+** `leavesDestinationUnchangedWhenCaptureFails`: a native
        painting failure restores application state and preserves an
        existing destination byte-for-byte; no temporary output remains.
      - **+** `reportsWriteFailureWithoutReportingSuccess`: failed
        temporary writes or atomic replacement preserve an existing
        destination, clean up temporary files, and restore the cursor.
      - **+** `warnsAboutIncompleteEmbeddingAfterSuccessfulWrite`:
        requested embedding continues with available fonts, writes the
        file, and identifies incomplete embedding in a standard warning;
        disabling embedding produces no such warning.
    - **+** `org.freeplane.plugin.svg.DynamicSvgFontsTest`
      - **+** `embedsMatchingStandaloneFonts`: licensed Gentium bytes
        produce reusable font faces with intrinsic style/weight and
        retained metadata; repeated usage does not duplicate font data.
      - **+** `reportsFontsThatCannotBeEmbedded`: parameterized missing,
        restricted, bitmap-only, unsupported/collection, unresolved
        logical/composite, and glyph-substitution cases retain usable
        text and identify the font and reason.
      - **+** `embedsWholeFontsWhenSubsettingIsForbidden`: complete
        allowed font files are retained without creating subsets.
      - **+** `doesNotDiscoverFontsWhenEmbeddingIsDisabled`: no font
        discovery, embedded bytes, or incomplete-embedding warning.
    - **+** `org.freeplane.plugin.svg.DynamicSvgDocumentTest`
      - **+** `writesOneSelfContainedUtf8HtmlFile`: the generated file
        contains artwork, manifest, viewer, inline fonts, retained
        source attribution, a GPL-2.0-or-later notice for the adapted
        exporter/viewer, and the complete text from Freeplane's existing
        license resource, with no companion resources or copied documents.
      - **+** `escapesMapDataWithoutChangingLinks`: title, Unicode,
        script-closing text, SVG IDs, and custom/relative link strings
        remain data; links retain their exact serialized values.
    - **+** `org.freeplane.plugin.svg.DynamicSvgBrowserTest`
      - **+** `opensLocallyWithInitialFolding`: actual Chrome, Firefox,
        Safari, and Edge open engine-generated `file:` HTML without
        page errors or network resource requests; initial node,
        connector, and summary visibility matches the captured folds.
      - **+** `foldControlsUpdateTheRenderedMap`: click and keyboard
        node controls plus expand/collapse-all update rendered nodes,
        summaries, connectors, and arrowheads, including summary folds
        and content-hidden ancestor paths.
      - **+** `searchFindsTextAndDetailsInsideFoldedBranches`: typing
        and next-match activation reveal, highlight, and center matches;
        excluded content never becomes a match.
      - **+** `internalLinksRevealAndCenterTargets`: activate an actual
        rendered internal anchor to reveal its target through folded
        ancestors without changing excluded scope or starting panning.
      - **+** `preservesBrowserNavigationForOtherLinks`: rendered custom
        schemes and out-of-scope links retain hrefs and unprevented
        navigation; the test intercepts navigation before any external
        application can be launched.
      - **+** `relativeLinksWorkAfterMovingTheDirectoryTree`: move the
        generated HTML and a benign linked HTML fixture together;
        clicking the unchanged relative anchor opens that file.
      - **+** `panZoomAndFitUpdateTheRenderedViewport`: actual pointer,
        wheel, zoom-button, and fit-button events change the viewport
        transform and fit the rendered content.
      - **+** `loadsEmbeddedFontsAndKeepsFallbackTextUsable`: valid
        embedded font data reaches loaded browser font faces used by
        the captured SVG family names; disabled, incomplete, and
        browser-rejected embedding retain visible text
        and working controls, with the appropriate warning behavior.
      - **+** `keepsArtworkReferencesLocalAndMapScriptsInactive`:
        repeated native gradients/clip IDs remain distinct, inline
        images render, map data cannot execute script, and filtered
        ancestor content is absent from rendered text and links.
- **Implementation notes:**
  - **Tradeoffs:**
    - The capture context keeps live native views and model nodes so
      artwork uses the current renderer rather than a detached view.
      The collections are unmodifiable; contained `NodeView` and
      `NodeModel` references remain live. `paintNode` enforces callback
      lifetime and EDT checks; ordinary reads of retained references
      are restricted by the callback-only contract, not mechanically
      prevented.

## Subtask: Measure the effect of reusing glyph outlines in exports

- **Status:** in-progress
- **Scope:** Produce temporary Dynamic SVG (HTML), static SVG, and PDF
  examples that keep text in embeddable non-composite fonts and use
  paths for other outline-based glyphs. Compare file sizes with current
  output and with equivalent paths that do not reuse glyph outlines.
  Verify reuse in the final files of each format.
- **Motivation:** Decide whether to adopt font-dependent paths only
  after seeing their file sizes and verifying that outlines are reused.
- **Constraints:** Use temporary tests and examples. Do not change
  shipped exporters, repository tests, build or runtime configuration,
  coupled documentation, or dependencies. Use font files with verified
  permission for the experiment. Do not decide production font policy
  or preference behavior before reviewing the results.
- **Briefing:** The three exports are registered by `Activator` in
  `freeplane_plugin_svg`. Batik generates SVG; FOP writes PDF. The
  separate HTML and raster exports do not use these vector export paths.
- **Research:**

  ```plantuml
  @startuml
  participant ExportSvg
  participant ExportPdf
  participant ExportDynamicSvg
  participant ExportVectorGraphic
  participant PDFTranscoder
  participant DynamicSvgFonts
  ExportSvg -> ExportVectorGraphic : paint map; optional legacy SVG fonts
  ExportPdf -> ExportVectorGraphic : paint map into intermediate SVG
  ExportPdf -> PDFTranscoder : write PDF using its own text-to-shapes setting
  ExportDynamicSvg -> ExportVectorGraphic : capture node artwork and text
  ExportDynamicSvg -> DynamicSvgFonts : embed matching font files after capture
  @enduml
  ```

  - Dynamic SVG currently uses recipient fonts for text that cannot be
    embedded. Its viewer accepts `<use>` but only keeps references to
    IDs defined in the same node artwork. Cross-node reuse cannot be
    measured by sharing definitions without adapting the temporary viewer.
  - FOP's ordinary path painting writes PDF drawing commands. SVG
    references alone do not establish reuse in the final PDF; FOP also
    exposes a separate API for reusable PDF graphics (`PDFFormXObject`).
  - `ExportVectorGraphicTest` checks existing text and forced-shape
    output. `DynamicSvgFontsTest` exercises the licensed Gentium test
    font and specifies that logical fonts are not embedded. Neither
    measures reuse in output files.
- **Analysis:**
  - Test the three SVG plugin formats before changing shipped behavior
    so that verified reuse and size measurements inform the decision.
- **Design:**

  ```plantuml
  @startuml
  start
  :Export the same input with current behavior;
  :Keep eligible non-composite fonts as embedded text;
  :Get positioned glyph outlines from Java for other outline-based text;
  fork
    :Write equivalent artwork with repeated paths;
  fork again
    :Write shared paths and placement references;
    :Check references in each final output;
  end fork
  :Compare final byte counts per format and input;
  stop
  @enduml
  ```

  - Use a small map, a map with repeated glyphs across nodes, and a map
    with more distinct glyphs. Use the same input, font sizes, and export
    bounds within each comparison. Include a known embeddable physical
    font and an outline-based run that does not qualify for embedding.
    Include a Java logical-font run; use outlines only if the source
    fonts and applicable permissions can be verified. Report any case
    that cannot be exercised. Bitmap-only glyphs have no paths to reuse;
    image fallback and its file size are not evaluated here.
  - For Dynamic SVG, keep separately stored search text. In the shared
    variant, use one set of glyph definitions for the whole map in a
    temporary viewer; permit references only to those definitions and
    retain normal per-node reference restrictions. For static SVG,
    use local SVG definitions and references. For PDF, inspect the
    transcoder's output first. If it copies the paths, measure a separate
    PDF example using reusable PDF graphics and label it as an example,
    not as support in the existing PDF exporter.
  - Report each final file's byte count; compare the shared variant
    against both current behavior and repeated paths in the same
    format. Keep the outline geometry, placements, and embedded text
    the same between the two path variants. If PDF only supports reuse
    in the separate example, compare repeated paths and reusable PDF
    graphics generated by that same example separately, so the reuse
    comparison is not confounded by a different writer. Report baseline
    settings, outlines stored, and placements. Do not set a size cutoff
    or make a production change based on the measurements alone.
- **Test specification:**
  - **Automated tests:**
    - **+** `ExportGlyphReuseExperimentTest` (temporary):
      - **+** `keepsEligibleFontTextAndOutlinesOtherText`: the final
        artwork includes text backed by an embedded physical font and
        paths for outline-based text not eligible for embedding; Dynamic
        SVG retains the outlined text in its node search data.
      - **+** `sharesRepeatedGlyphsInFinalFiles`: SVG references resolve
        to one definition per shared outline, including across Dynamic
        SVG nodes; PDF placements reference the same reusable graphics
        object. Resolve the references and check the resulting outlines
        and placements against the repeated-path variant.
      - **+** `measuresFinalFileSizesForTheSameInput`: record actual byte
        counts for current output, repeated paths, and shared paths by
        format and input. Record cases that lack verified reuse as such.

## Subtask: Use a replacement font or shared paths in SVG exports

- **Status:** review
- **Scope:** When font embedding is enabled in Dynamic SVG (HTML) or
  static SVG, embed eligible original fonts used for selectable text.
  For fonts that cannot be embedded, use the selected replacement
  font or shared glyph paths if no replacement font is selected.
  Preserve visible glyphs without outlines as embedded images. Apply
  the font-face rule below to all map text each format already exports.
  This includes rendered node labels, details, notes, attribute tables
  and tags, and static SVG connector labels. Make text selection in
  Dynamic SVG (HTML) work on macOS with either embedding setting. Do
  not add content either format currently omits.
- **Motivation:** Reduce dependence on recipient fonts, keep text
  selectable where Swing supplies text and its font can be embedded,
  and avoid duplicate outlines.
- **Scenario:** A map contains plain node labels, HTML with explicitly
  styled text, visible attributes, tags, and labeled connectors. With
  "Embed fonts into SVG" enabled, both exports keep text that can be
  embedded in its original font. Where the original font cannot be
  embedded, the replacement font is used to lay out the text if one is
  selected; otherwise the export uses shared glyph paths. Static SVG
  includes connector labels; Dynamic SVG (HTML) still omits them. Text
  already drawn as positioned glyphs retains its appearance and position
  without becoming selectable. If a visible glyph has no outline, the
  export includes only that glyph as an embedded image. If even the
  image cannot be included, the export reports the error and leaves the
  destination untouched. Dynamic SVG (HTML) still finds the node by its
  original text. To select selectable text, drag while holding Command
  on macOS or Control elsewhere. A plain drag still pans the map. The
  map retains its original fonts, HTML, and layout.
- **Glossary:**
  - **Replacement font:** An optional saved font family for text whose
    original font face cannot be embedded.
    - Both SVG formats read the same selection. It does not change the
      map font and is used before export layout.
  - **Shared glyph paths:** Glyph outlines stored once per distinct
    path in an export and referenced at the positions used for painting.
    - They preserve shapes without selectable text or a recipient font.

  ```mermaid
  flowchart LR
    embed[Embed fonts into SVG] -->|keeps eligible original faces for| text[Selectable text]
    embed -->|uses when selected for other faces| replacement[Replacement font]
    replacement -->|used before layout of affected text| mapText[Map text]
    embed -->|uses for outlines when the face cannot be embedded and no replacement is selected| paths[Shared glyph paths]
    mapText -->|keeps shapes and positions when already drawn as outlines| paths
    mapText -->|keeps visible glyphs without outlines as| images[Embedded images]
  ```

- **Constraints:** Leave PDF and other export formats unchanged. Keep
  the current font and glyph behavior when font embedding is disabled.
  Do not change the saved map's font settings or HTML. Keep the new logic in new
  classes where possible and limit changes to existing classes to the
  points needed to apply the rule before layout and write each export.
- **Briefing:** The SVG plugin owns font discovery and writing. Core
  Swing view classes resolve node fonts and HTML fonts and measure node
  content before the plugin captures artwork.
- **Research:**

  ```plantuml
  @startuml
  participant MainView
  participant NodeStyleController
  participant ZoomableLabelUI
  participant ScaledEditorKit
  participant ScaledStyleSheet
  MainView -> NodeStyleController : get node font
  MainView -> ZoomableLabelUI : set label font
  ZoomableLabelUI -> ScaledEditorKit : build label HTML document
  ZoomableLabelUI -> ScaledStyleSheet : measure text with resolved HTML fonts
  @enduml
  ```

  - `NodeViewFactory` sets separate default fonts on rendered details
    and notes. A label's default font does not override an explicit
    HTML/CSS font. `ScaledStyleSheet.getFont(AttributeSet)` already
    receives the resolved font attributes, but not the text. The
    agreed font-face check does not require the text at this point.
  - `ZoomableLabelUI` rebuilds its HTML renderer on changes such as a
    new label font or CSS. An export rule can change an explicit HTML
    font without changing either property, so changing the rule needs
    to invalidate the HTML view even in that case.

  ```plantuml
  @startuml
  participant ExportDynamicSvg
  participant MapViewExportCapture
  participant MapView
  participant ExportSvg
  participant DynamicSvgFonts
  ExportDynamicSvg -> MapViewExportCapture : capture current scope
  MapViewExportCapture -> MapView : prepareForExport(): refresh and lay out
  MapViewExportCapture -> ExportDynamicSvg : paint and record fonts
  ExportDynamicSvg -> DynamicSvgFonts : check and embed fonts after capture
  ExportSvg -> MapView : preparePrinting() and print into Batik SVG graphics
  @enduml
  ```

  - `ExportVectorGraphic` observes `drawString` calls, including
    attributed text. Swing's `GlyphPainter2` can instead paint through
    `TextLayout.draw`, which can call `drawGlyphVector` without passing
    the original text. Swing can take this path for HTML containing
    Arabic or explicitly set to right-to-left. Batik paints that input
    as outlines today. A font check during layout cannot recover text
    from that call.
  - `ExportVectorGraphicTest` checks ordinary text and forced shapes
    but not positioned glyphs from HTML. `DynamicSvgBrowserTest` checks
    node search but not search for a node rendered as glyph outlines.
  - The size experiment already verified SVG path references in
    Firefox. It did not apply the replacement font before layout or
    exercise mixed-font HTML.
  - The Preferences export section contains the existing embedding
    setting. `OptionPanelBuilder.addCreator` supports registering a
    plugin-owned control without teaching the core preferences builder
    how to discover embeddable fonts. The existing `FontProperty` lists
    installed families, not embeddable families. `ComboProperty` selects
    the first choice for unknown values, which must not clear an invalid
    saved replacement font on opening Preferences. Mind Map creates
    the Preferences builder. Code Explorer extends `MModeController`
    but contributes its preferences to the Mind Map builder rather
    than creating its own.

  ```plantuml
  @startuml
  participant NodeView
  participant AttributeTable
  participant AttributeTableCellRenderer
  participant IconController
  participant TagIcon
  NodeView -> AttributeTable : update font and row heights
  AttributeTable -> AttributeTableCellRenderer : render using Swing HTML
  NodeView -> IconController : get tags under or beside the node
  IconController -> TagIcon : measure with the tag font
  @enduml
  ```

  ```plantuml
  @startuml
  participant ConnectorView
  participant TextPainter
  ConnectorView -> TextPainter : measure and paint with the connector label font
  @enduml
  ```

  - Attribute tables use a separate style and standard Swing HTML in
    their cell renderer, not the node label's `ScaledHTML` renderer.
    `AttributeTable` shares one renderer across tables.
    `setOptimalColumnWidths` uses it directly instead of calling
    `getCellRenderer`, so changing the painting path alone would not
    change fit-to-content measurements.
  - Tag icons measure text in their constructor. Static SVG prints
    connector labels. Dynamic SVG captures only connector geometry,
    arrow polygons, and styling, not label artwork.
  - `MapView.preparePrinting()` refreshes all nodes only at zoom 1.
    Static SVG normally prints at the current zoom. An export font
    rule needs a full view refresh at that zoom before measuring
    bounds. Whole-view printing also replaces `MapView.arrowLinkViews`.
  - `DynamicSvgFonts` uses FOP to find local files and FontBox to inspect
    standalone TTF/OTF faces. It currently checks character coverage and
    generates embedding warnings after painting. Static SVG instead
    asks Batik for legacy SVG font definitions. Neither determines the
    exact Java font used for layout from the bytes to be embedded.
  - A headless Java 21 probe with `SansSerif` found a space with an
    empty outline, nonempty `getGlyphPixelBounds` (1 × 1), and no painted
    pixels. Pixel bounds alone cannot tell whether an empty outline is
    a visible glyph. The probe did not have a usable color bitmap font.
  - Java 21 on macOS ARM64 can paint the test emoji through a glyph
    vector whose glyph outline is empty. Batik's default image handler
    writes embedded PNG images. The Dynamic SVG (HTML) viewer already
    admits image data URLs in node artwork.
  - The shipped Dynamic SVG (HTML) viewer uses Control for selection
    and a plain drag for panning. Firefox 160.0.1 on macOS reports a
    Control-drag as a secondary `mousedown` followed by `contextmenu`;
    the same drag fails to select text in static SVG, which has no
    viewer script. A local viewer probe using Command instead selected
    the text with a primary drag in that browser.
  - `README.md` refers readers to the external Freeplane documentation
    and has no SVG font instructions. The bundled English user guide's
    export topics cover HTML and Java Applets, not SVG font embedding.
    There is no project glossary or document list in the checkout.
- **Analysis:**
  - Put one saved replacement font choice next to "Embed fonts into SVG"
    in Preferences so both SVG formats share it without changing the
    export dialog.
  - List families with an embeddable regular face. Use the matching
    embeddable face for bold, italic, or bold italic when available;
    use the regular face otherwise rather than synthesizing a style.
  - If font embedding is enabled and the saved replacement font is no
    longer available or embeddable, stop before writing the export and
    tell the user to change or clear the preference. Do not change the
    preference or use paths in place of the saved replacement font.
  - Check embeddability per face without requiring character coverage
    for original or replacement fonts, so node labels and HTML use the
    same rule without inspecting the text. Do not convert text to paths
    solely because a font lacks a glyph. Let the browser choose another
    font for missing glyphs where supported; that can change widths or
    appearance compared with Freeplane's layout.
  - With no replacement font selected, use shared paths for text whose
    original font cannot be embedded. Preserve a visible glyph without
    an outline as an embedded image rather than failing the whole export
    or omitting it. Fail only if the image cannot be included.
  - Keep positioned glyphs as outlines or embedded images in both SVG
    formats, even when the font can be embedded, because reconstructing
    text from glyphs can lose letter shaping or change displayed order.
  - Use the same font rule for all map text each SVG format already
    exports so that separately styled text does not silently keep the
    old font behavior. Do not add connector labels to Dynamic SVG (HTML).
  - Pass a font resolver strategy to the current view so that Swing
    can measure and paint with the same selected `Font` without depending
    on SVG font eligibility, Preferences, replacement, or output policy.
  - Register the replacement font choice only in Mind Map mode because
    Code Explorer uses the Mind Map Preferences panel. Keep the export
    engines registered in both modes.
  - Use Command-drag on macOS and retain Control-drag elsewhere because
    Control-drag on macOS can be treated as a secondary click instead
    of text selection.
- **Design:**

  ```plantuml
  @startuml
  participant ExportDynamicSvg
  participant ExportSvg
  participant SvgExportText
  participant MapViewExportCapture
  participant MapView
  alt Dynamic SVG (HTML) with font embedding enabled
    ExportDynamicSvg -> SvgExportText : validate the saved replacement font
    ExportDynamicSvg -> MapViewExportCapture : capture scoped nodes at zoom 1\nwith SvgExportText::resolve
  else Static SVG with font embedding enabled
    ExportSvg -> SvgExportText : validate the saved replacement font
    ExportSvg -> MapViewExportCapture : capture the print scope at the current zoom\nwith SvgExportText::resolve
  end
  MapViewExportCapture -> MapView : install the font resolver before layout
  MapView -> SvgExportText : apply the supplied UnaryOperator<Font>
  MapViewExportCapture -> MapView : restore the previous resolver before restoring layout
  @enduml
  ```

  ```plantuml
  @startuml
  participant SVGExportGraphics2D
  participant SvgExportText
  participant Graphics2D
  participant SVGGraphics2D
  participant ExportSvg
  participant ExportDynamicSvg
  participant DynamicSvgDocument
  alt Text drawing in an embeddable face
    SVGExportGraphics2D -> SvgExportText : record the exact face used by layout
    SVGExportGraphics2D -> SVGExportGraphics2D : write selectable text referring to that face
  else Positioned glyph drawing
    opt Text drawing in an unembeddable face without replacement
      SVGExportGraphics2D -> SVGExportGraphics2D : lay out and draw as positioned glyphs
    end
    loop Each positioned glyph
      alt Nonempty outline
        SVGExportGraphics2D -> SvgExportText : record a shared path at the supplied position
      else Empty outline
        SVGExportGraphics2D -> Graphics2D : paint only this glyph into a transparent image
        opt Image contains visible pixels
          SVGExportGraphics2D -> SVGGraphics2D : embed the image at its painted position
        end
      end
    end
  end
  alt Static SVG
    ExportSvg -> SvgExportText : get used faces and paths for the SVG root
  else Dynamic SVG (HTML)
    ExportDynamicSvg -> SvgExportText : get used faces and paths for the manifest
    ExportDynamicSvg -> DynamicSvgDocument : write the complete manifest in the HTML file
  end
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "view.swing.map" {
      class "<plain>**±**</plain> MapViewExportCapture" as Capture {
        {method} + <plain>**+**</plain> capture(\nUnaryOperator<Font> fontResolver,\nFunction<ExportContext, T> capture\n)\n: T
        {method} + <plain>**+**</plain> capturePrinting(\nUnaryOperator<Font> fontResolver,\nFunction<Rectangle, T> capture\n)\n: T
      }
      class "<plain>**±**</plain> MapView" as MapView {
        {method} + <plain>**+**</plain> fontResolver(): UnaryOperator<Font>
        {method} + <plain>**+**</plain> resolveFont(Font font): Font
        {method} ~ <plain>**+**</plain> preparePrintingForExport(): void
        {method} ~ <plain>**+**</plain> withPreservedExportState(\nUnaryOperator<Font> fontResolver,\nSupplier<T> operation\n)\n: T
      }
    }
  }
  Capture --> MapView : owns capture lifetime
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "view.swing.map" {
      class "<plain>**±**</plain> ZoomableLabel" as ZoomableLabel {
        {method} ~ <plain>**+**</plain> setViewFont(Font font): void
      }
      class "<plain>**±**</plain> ZoomableLabelUI" as ZoomableLabelUI {
        {method} + <plain>**±**</plain> propertyChange(PropertyChangeEvent e): void
      }
      class "<plain>**±**</plain> MainView" as MainView {
        {method} + <plain>**±**</plain> updateFont(NodeView node): void
      }
      class "<plain>**±**</plain> NodeViewFactory" as NodeViewFactory {
        {method} ~ <plain>**±**</plain> updateDetails(\nNodeView nodeView,\nint minNodeWidth,\nint maxNodeWidth,\nUpdateCause cause\n)\n: void
        {method} ~ <plain>**±**</plain> updateNoteViewer(\nNodeView nodeView,\nint minNodeWidth,\nint maxNodeWidth,\nUpdateCause cause\n)\n: void
      }
    }
    package "core.ui.components.html" {
      class "<plain>**±**</plain> ScaledHTML" as ScaledHTML {
        {static} + <plain>**+**</plain> setFontResolver(\nJLabel label,\nFont original,\nUnaryOperator<Font> fontResolver\n)\n: void
        {static} + <plain>**+**</plain> updateUnscaledRenderer(\nJLabel label,\nFont original,\nUnaryOperator<Font> fontResolver\n)\n: void
      }
      class "<plain>**±**</plain> ScaledEditorKit" as ScaledEditorKit {
        {method} + <plain>**±**</plain> createDefaultDocument(JLabel c): Document
      }
      class "<plain>**±**</plain> ScaledStyleSheet" as ScaledStyleSheet {
        {method} ~ <plain>**+**</plain> ScaledStyleSheet(\nUnaryOperator<Font> fontResolver,\nboolean scaleFonts\n)
        {method} + <plain>**±**</plain> getFont(AttributeSet a): Font
      }
    }
  }
  MainView --|> ZoomableLabel
  NodeViewFactory --> ZoomableLabel : sets details and notes fonts
  ZoomableLabel --> ScaledHTML : supplies original default and resolver
  ZoomableLabelUI --> ScaledHTML : rebuilds renderer on resolver change
  ScaledHTML --> ScaledEditorKit : builds node, details and notes documents
  ScaledEditorKit --> ScaledStyleSheet : applies resolver after CSS
  ScaledHTML --> ScaledStyleSheet : resolves attribute cell HTML without scaling
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "view.swing.map" {
      class "<plain>**±**</plain> MapView" as MapView {
        {method} + <plain>**+**</plain> fontResolver(): UnaryOperator<Font>
        {method} + <plain>**+**</plain> resolveFont(Font font): Font
      }
      package attribute {
        class "<plain>**±**</plain> AttributeView" as AttributeView {
          {method} + <plain>**±**</plain> update(): void
        }
        class "<plain>**±**</plain> AttributeTable" as AttributeTable {
          {method} ~ <plain>**+**</plain> originalFont(): Font
          {method} ~ <plain>**+**</plain> updateFontResolver(): void
          {method} + <plain>**±**</plain> getCellRenderer(int row, int column): TableCellRenderer
        }
        class "<plain>**±**</plain> AttributeTableCellRenderer" as AttributeRenderer {
          {method} ~ <plain>**+**</plain> AttributeTableCellRenderer(\nUnaryOperator<Font> fontResolver\n)
        }
      }
    }
  }
  AttributeView --> AttributeTable : updates renderer before measuring
  AttributeTable --> AttributeRenderer : uses one renderer for sizing and painting
  AttributeTable --> MapView : obtains the view's font resolver
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "view.swing.map" {
      class "<plain>**±**</plain> MapView" as MapView {
        {method} + <plain>**+**</plain> resolveFont(Font font): Font
      }
      class "<plain>**±**</plain> MainView" as MainView {
        {method} ~ <plain>**±**</plain> updateIcons(NodeView nodeView): void
      }
      class "<plain>**±**</plain> NodeView" as NodeView {
        {method} ~ <plain>**±**</plain> updateIcons(): void
      }
      package link {
        class "<plain>**±**</plain> ConnectorView" as ConnectorView
      }
    }
    package "features.icon" {
      class "<plain>**±**</plain> IconController" as IconController {
        {method} + <plain>**+**</plain> getTagIcons(\nNodeModel node,\nUnaryOperator<Font> fontResolver\n)\n: List<TagIcon>
      }
    }
  }
  NodeView --> IconController : resolves font for tags below nodes
  MainView --> IconController : resolves font for tags beside nodes
  ConnectorView --> MapView : resolves font before measuring labels
  @enduml
  ```

  - The only font-policy input to core is a `UnaryOperator<Font>`.
    `fontResolver()` returns the current view's optional strategy
    (`null` during normal display); `resolveFont(Font)` returns the
    input unchanged when none is supplied. No core class reads SVG
    font preferences, inspects font files, or decides whether to write
    text or paths. The strategy is not registered globally or applied
    to another `MapView`.
  - Reuse the existing `NodeView` instances. Dynamic SVG still uses
    its existing temporary unfolding to create views for in-scope
    descendants when needed. `MapView` installs the strategy on the
    EDT inside its existing state-preservation scope. Update the
    materialized views through `updateAllNodeViews()` before export
    layout. Restore the previous strategy **before** updating and
    laying out the original view in `finally`. In static SVG also
    restore the connector views used for hit testing. Do not modify
    map styles, stored HTML, attribute column widths, model folding,
    undo history, or save state.
  - Resolve an HTML label's body defaults from the original node style,
    details style, or notes style, then apply the resolver after
    HTML/CSS selects each face. Using the already-replaced family to
    build body style would change CSS inheritance and could lose the
    requested style. Use the resolved default font directly for plain
    text. Rebuild HTML views and invalidate cached measurements on
    installation and removal of the resolver, including when the
    default font compares equal and only an inline font changes.
  - `AttributeView.update()` refreshes the table's renderer choice even
    if the table is hidden. While a resolver is installed, each
    `AttributeTable` uses a separate `AttributeTableCellRenderer` for
    both fit-to-content width measurement and painting. Both paths
    obtain it through `getCellRenderer`; width measurement must not
    access the normal shared renderer directly. When the resolver is
    removed, discard the separate renderer and use the untouched shared
    renderer. Resolve table fonts before measuring row heights; use
    standard Swing HTML rules and apply the resolver after CSS lookup,
    without the node-label font scaling. Preserve fixed column widths
    and existing cell clipping.
  - Resolve tag fonts before constructing `TagIcon` at either tag
    location. Resolve connector label fonts before `TextPainter`
    measures them for static SVG.
    Do not change any pre-rendered image or the way LaTeX requests
    outline painting; already-outlined text stays outlined.

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.plugin.svg" {
    class "<plain>**±**</plain> Activator" as Activator
    class "<plain>**+**</plain> SvgReplacementFontProperty" as ReplacementProperty {
      {static} ~ <plain>**+**</plain> register(OptionPanelBuilder options): void
      {method} + <plain>**+**</plain> setValue(String value): void
    }
    class "<plain>**+**</plain> SvgExportFonts" as Fonts {
      {static} ~ <plain>**+**</plain> discover(): SvgExportFonts
      {method} ~ <plain>**+**</plain> replacementFamilies(): List<String>
      {method} ~ <plain>**+**</plain> findOriginal(Font requested): Face
      {method} ~ <plain>**+**</plain> findReplacement(String family, int style): Face
    }
    class "<plain>**+**</plain> SvgExportFonts.Face" as Face {
      {field} ~ <plain>**+**</plain> family: String
      {field} ~ <plain>**+**</plain> javaFont: Font
      {field} ~ <plain>**+**</plain> style: String
      {field} ~ <plain>**+**</plain> weight: int
      {field} ~ <plain>**+**</plain> format: String
      {field} ~ <plain>**+**</plain> bytes: byte[]
    }
    class "<plain>**+**</plain> SvgExportText" as Text {
      {static} ~ <plain>**+**</plain> fromPreferences(ResourceController resources): SvgExportText
      {method} ~ <plain>**+**</plain> resolve(Font requested): Font
      {method} ~ <plain>**+**</plain> embeddedFamily(Font font): String
      {method} ~ <plain>**+**</plain> fontFaces(): Map<String, Face>
      {field} ~ <plain>**+**</plain> glyphPaths: SvgGlyphPaths
    }
    class "<plain>**+**</plain> SvgGlyphPaths" as Glyphs {
      {method} ~ <plain>**+**</plain> define(\nShape outline,\nSVGGeneratorContext context\n)\n: String
      {method} ~ <plain>**+**</plain> paths(): List<Path>
    }
    class "<plain>**+**</plain> SvgGlyphPaths.Path" as GlyphPath {
      {field} ~ <plain>**+**</plain> d: String
      {field} ~ <plain>**+**</plain> fillRule: String
    }
    class "<plain>**±**</plain> ExportVectorGraphic" as Vector {
      {method} # <plain>**-**</plain> createSVGGraphics2D(\nDimension size,\nBiConsumer<Font, String> textObserver\n)\n: SVGGraphics2D
      {method} # <plain>**+**</plain> createSVGGraphics2D(\nDimension size,\nSvgExportText text\n)\n: SVGGraphics2D
    }
    class "<plain>**±**</plain> ExportVectorGraphic.SVGExportGraphics2D" as Graphics {
      {method} + <plain>**±**</plain> drawString(String text, float x, float y): void
      {method} + <plain>**±**</plain> drawString(\nAttributedCharacterIterator text,\nfloat x,\nfloat y\n)\n: void
      {method} + <plain>**+**</plain> drawGlyphVector(GlyphVector glyphs, float x, float y): void
    }
    class "<plain>**±**</plain> ExportSvg" as Svg {
      {method} # <plain>**-**</plain> createGeneratorContext(\nDocument domFactory\n)\n: SVGGeneratorContext
    }
    class "<plain>**±**</plain> ExportDynamicSvg" as Dynamic {
      {method} ~ <plain>**-**</plain> capture(ExportContext context): DynamicSvgDocument
      {method} ~ <plain>**+**</plain> capture(\nExportContext context,\nSvgExportText text\n)\n: DynamicSvgDocument
    }
    class "<plain>**±**</plain> DynamicSvgDocument" as Document {
      {field} ~ <plain>**-**</plain> textByFont: Map<Font, String>
      {method} ~ <plain>**-**</plain> DynamicSvgDocument(\nString title,\nJsonObject manifest,\nMap<Font, String> textByFont\n)
      {method} ~ <plain>**+**</plain> DynamicSvgDocument(String title, JsonObject manifest)
      {method} ~ <plain>**-**</plain> write(\nPath destination,\nDynamicSvgFonts.Embedding embedding\n)\n: void
      {method} ~ <plain>**+**</plain> write(Path destination): void
    }
    class "<plain>**-**</plain> DynamicSvgFonts" as OldFonts {
      {method} ~ <plain>**-**</plain> embed(\nMap<Font, String> textByFont,\nboolean enabled\n)\n: Embedding
    }
    class "<plain>**-**</plain> DynamicSvgFonts.Embedding" as OldEmbedding {
      {field} ~ <plain>**-**</plain> fontFaces: JsonArray
      {field} ~ <plain>**-**</plain> warnings: List<String>
    }
  }
  Activator --> ReplacementProperty : registers Preferences choice
  ReplacementProperty --> Fonts : lists eligible families
  Fonts *-- Face
  Text --> Fonts : resolves and records used faces
  Text *-- Glyphs
  Glyphs *-- GlyphPath
  Vector *-- Graphics
  Graphics --> Text : shared by child graphics
  Svg --|> Vector
  Dynamic --|> Vector
  Dynamic --> Document : passes the complete manifest
  @enduml
  ```

  - If embedding is off, neither exporter opens a font catalog or
    applies a resolver; use the existing capture, drawing, and font
    behavior. Do not change the PDF graphics or printing path.
  - Discover with FOP and inspect faces with FontBox. Accept a readable
    standalone TTF/OTF that Java can load and that passes the existing
    OS/2 technical embedding restrictions. Match an original by
    PostScript identity and physical style. Do not guess among
    byte-distinct files with the same identity. Treat logical fonts,
    unresolved/synthetic faces, collections, and unreadable or
    restricted files as unembeddable. Do not check character coverage
    or subset the file. Load the same bytes into Java with
    `Font.createFont` and embed them, without registering the font.
    Keep the requested size and applicable font transforms. Use a
    real matching replacement face or the real regular face, with no
    synthetic style. A regular replacement face is upright at OS/2
    weight 400. For bold, match weight 700 first, then the nearest
    embeddable bold weight with the requested posture. Technical
    eligibility does not check redistribution
    permission or grant permission for either embedding or outlining.
  - Use a generated CSS family name for each captured font face, not a
    system-installed name. Use the face's intrinsic style without
    browser synthesis. Emit text at its measured position, preserving
    the graphics transform, paint, clip, and whitespace. Keep Batik's
    text output for attributed runs it can write as text, with the
    exact face for each eligible run. For an attributed run that needs
    an outline, use the font and placement from Java's layout of the
    run. Where the drawing path already uses `TextLayout`, keep its
    positioned glyphs. Preserve existing forced-outline drawing. Do not check or convert
    text solely for missing glyphs. A browser can select another font
    for missing glyphs in selectable text. A missing-glyph marker that
    Java already painted as a positioned glyph stays as painted; the
    browser cannot replace it. Dynamic SVG retains its viewer warning
    if a browser rejects a supplied font file.
  - Build a path from each painted glyph's outline relative to its own
    position. Share by serialized path and fill rule, even across
    nodes, while keeping placement, per-glyph transforms, paint, and
    clip at the drawing site.
  - For an empty outline, `SVGExportGraphics2D` isolates the glyph code
    without changing its position or transform. Paint it within its
    capture-scale pixel bounds in transparent tiles of at most 128 by
    128 pixels, using the current paint, transform, and rendering hints.
    Empty tiles produce no image. For each nonempty tile, pass Batik's
    `drawRenderedImage` the inverse capture transform composed with the
    tile's pixel origin. Use a child graphics so Batik's placement does
    not change the next drawing operation. Batik applies the current
    clip and opacity and embeds PNG data within the existing artwork.
    Do not apply the transform or opacity twice. Keep all other glyph
    positions. `SvgGlyphPaths` owns only the shared path
    definitions; image capture does not add a registry, manifest field,
    external resource, dependency, or viewer rule. If the image cannot
    be captured or encoded, report `svg_glyph_has_no_outline` before
    writing, leaving any existing destination intact.
  - `ExportSvg` writes root-level `<style>` and `<defs>` with the used
    `@font-face` data URLs and glyph paths, instead of Batik's legacy
    SVG fonts. Capture errors occur before opening the output file.
    `DynamicSvgDocument` keeps atomic replacement. Its viewer creates
    the glyph definitions with SVG DOM calls before importing node
    artwork; the only new cross-artwork reference is a `<use>` to a
    defined generated glyph ID after local-ID lookup. There is no new
    allowance for `url(...)`, other elements, missing IDs, or external
    references. Keep the script-hash CSP and in-scope original text for
    node search. A face or path is captured only when existing artwork
    uses it; discovery data and excluded content are not serialized.
  - The HTML manifest keeps `rootId`, `nodes`, `links`, `summaries`, and
    `fontFaces` as specified in [Add Dynamic SVG (HTML)](#subtask-add-dynamic-svg-html).
    Each `fontFaces` record contains `family` (generated name
    `export-font-<index>`), `style` (`normal` or `italic`), `weight`
    (integer from 1 to 1000), `format` (`truetype` or `opentype`), and
    `data` (Base64 file bytes). Add `glyphPaths`, an array of records
    containing `d` (SVG path data) and `fillRule` (`nonzero` or
    `evenodd`); the array's zero-based index yields `export-glyph-<index>`.
    Validate the new array and path data on both sides of the manifest
    boundary. Indices are assigned in order of first use. The arrays are
    empty when embedding is disabled. No other manifest field changes.
  - `Activator` registers the non-editable "SVG replacement font"
    choice in Mind Map mode only, after "Embed fonts into SVG" in
    Environment → Export. Register the PDF, SVG, and Dynamic SVG (HTML)
    export engines in both Mind Map and Code Explorer. Save the selected
    family under `org.freeplane.plugin.svg.export.svg.replacement_font`.
    The empty string is the default and the "No replacement" choice.
    List families with an embeddable regular face. If a saved choice
    has become invalid, show the saved value without listing it as an
    eligible choice. Opening and saving Preferences unchanged does not
    clear it. An export with embedding enabled reports an error naming
    that family and telling the user to change or clear the preference,
    before capture, without touching any destination or preference.
    Use `svg_replacement_font_unavailable`, `svg_glyph_has_no_outline`,
    `OptionPanel.org.freeplane.plugin.svg.export.svg.replacement_font`,
    and `svg_replacement_font_none`. Remove the no-longer-used
    `dynamic_svg_font_embedding_incomplete` desktop warning key.
  - In `dynamic-svg.html`, choose the text selection key from the
    browser's desktop platform: Command on macOS, Control elsewhere.
    Use that same key for cursor feedback, entering selection instead
    of panning on a primary press, and allowing native selection on
    `mousedown`. Keep link activation suppressed after a selection
    drag. Do not change normal link activation, plain-drag panning,
    Control-wheel zoom, or static SVG. Do not add a viewer control.
  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **+** `wrapsMixedFontHtmlUsingTheReplacementBeforeCapture`:
        for both SVG formats, compare the line breaks and measured
        dimensions of a width-limited HTML node with a reference node
        configured directly with the replacement font. Exercise inherited
        body text and an explicit inline font that needs replacement.
        Verify that selectable text uses the captured replacement face
        where necessary and keeps the eligible explicit inline face.
        Check the same font boundaries in visible details and notes.
      - **+** `laysOutAttributeTablesWithTheExportFonts`: in both
        formats, compare painting and fit-to-content widths for plain
        and HTML attribute cells against cells configured directly
        with the selected fonts. Configured fixed widths do not change.
      - **+** `restoresOriginalAttributeHtmlAfterExport`: during capture
        a second view still uses its original font and shared renderer.
        After success or a painting failure, the exported view again
        uses the same shared renderer and original font and widths.
      - **+** `measuresTagsWithTheExportFont`: export visible tags under
        and beside nodes. Tag bounds and text placements match those
        for the replacement face configured directly.
      - **+** `measuresStaticSvgConnectorLabelsWithTheExportFont`:
        static SVG includes labels positioned from replacement font
        metrics; Dynamic SVG (HTML) still omits connector labels.
      - **+** `preservesPositionedGlyphsFromRightToLeftHtml`: export a
        right-to-left HTML node whose text uses an embeddable face.
        In both formats the path shapes and positions match Swing's
        painting, without SVG text for those glyphs.
      - **+** `restoresOriginalFontsAndLayoutAfterExport`: at non-unit
        view zoom, use an HTML node whose inline font changes its line
        breaks during export while the label's default font stays the
        same. After success and an induced painting failure, assert
        that the same `NodeView` instances have their original fonts,
        HTML line breaks and measurements. Also verify connector hit
        testing, view state, map content, undo history, and save state.
      - **+** `leavesDestinationUnchangedWhenTheReplacementIsUnavailable`:
        in both formats, name the unavailable family and say how to
        change or clear it. No new file is written, a pre-existing
        destination is unchanged, and the preference is not cleared.
      - **+** `exportsVisibleGlyphsWithoutOutlinesAsEmbeddedImages`:
        both formats export a real glyph that Java paints without an
        outline. Verify the embedded PNG and its placement in the
        artwork, and verify the rest of the artwork remains vector.
      - **+** `leavesDestinationUnchangedWhenAGlyphImageCannotBeEncoded`:
        induce a Batik PNG encoding failure for a visible glyph without
        an outline in both formats. Verify the font and glyph error, no
        new destination, and an unchanged pre-existing destination.
      - **+** `keepsExistingExportsWhenFontEmbeddingIsDisabled`: both
        SVG formats use their existing fonts without discovering fonts,
        replacing text with paths, or rejecting an invalid saved choice.
    - **+** `org.freeplane.plugin.svg.SvgReplacementFontPropertyTest`
      - **+** `savesOneReplacementFontForBothSvgFormats`: exercise the
        Preferences control beside the embedding setting. List only
        families with embeddable regular faces; save a family and clear
        it with "No replacement"; both exporters read the saved value.
      - **+** `preservesUnavailableReplacementWhenPreferencesAreSavedUnchanged`:
        an invalid saved family is not listed as eligible and is not
        silently replaced on Preferences save.
    - **-** `org.freeplane.plugin.svg.DynamicSvgFontsTest`
      - **-** `embedsMatchingStandaloneFonts`: replaced by
        `embedsMatchingFaceBytesOnlyOnce`.
      - **-** `reportsFontsThatCannotBeEmbedded`: old post-capture
        warnings and coverage rejection are replaced by
        `rejectsUnembeddableFaces` and
        `doesNotRejectAnEmbeddableFaceWithMissingGlyphs`.
      - **-** `embedsWholeFontsWhenSubsettingIsForbidden`: verified by
        `embedsMatchingFaceBytesOnlyOnce` with the no-subsetting flag.
      - **-** `doesNotDiscoverFontsWhenEmbeddingIsDisabled`: verified by
        `keepsExistingExportsWhenFontEmbeddingIsDisabled` at export.
    - **+** `org.freeplane.plugin.svg.SvgExportFontsTest`
      - **+** `embedsMatchingFaceBytesOnlyOnce`: verify that the exact
        standalone file used for measurement supplies the embedded
        bytes for multiple sizes, including when subsetting is forbidden.
      - **+** `rejectsUnembeddableFaces`: reject logical fonts, ambiguous
        identities, unsupported files, and restricted or bitmap-only
        embedding flags without using font-family name alone.
      - **+** `usesMatchingReplacementFaceOrRegular`: the requested
        style uses a matching embeddable face if present, otherwise
        the regular face at the same size without synthetic styling.
      - **+** `doesNotRejectAnEmbeddableFaceWithMissingGlyphs`: both an
        original face and a selected replacement face stay eligible
        without an all-character coverage check.
    - **±** `org.freeplane.plugin.svg.ExportDynamicSvgTest`
      - **±** `registersHtmlExportWithoutReplacingExistingExports`:
        also verify that Mind Map receives the replacement font choice.
      - **+** `registersCodeExplorerExportsWithoutItsOwnPreferencesPanel`:
        install the SVG plugin's mode extension for Code Explorer with
        no Preferences builder; register all three export engines.
      - **-** `warnsAboutIncompleteEmbeddingAfterSuccessfulWrite`:
        shared paths replace the desktop warning for a logical font;
        verified by `sharesPathsForLogicalFontsWithoutExportingExcludedContent`.
      - **+** `sharesPathsForLogicalFontsWithoutExportingExcludedContent`:
        export in-scope logical-font text as paths but retain its node
        search text; excluded unique glyphs, text, and faces are absent.
    - **±** `org.freeplane.plugin.svg.DynamicSvgDocumentTest`
      - **±** `writesOneSelfContainedUtf8HtmlFile`: check the used font
        bytes and glyph paths, and retain script-hash CSP verification.
      - **±** `escapesMapDataWithoutChangingLinks`: adapt fixture to the
        manifest and preserve text/relative/custom link assertions.
      - **±** `rejectsInvalidManifestBeforeReplacingDestination`: retain
        the existing cases and reject invalid font face IDs, glyph data,
        and fill rules before replacing the destination.
    - **±** `org.freeplane.plugin.svg.ExportVectorGraphicTest`
      - **±** `retainsExistingVectorTextAndShapeBehavior`: verify legacy
        printing with embedding disabled, existing forced outlines, and
        unchanged PDF text-to-shapes behavior for both PDF settings.
      - **-** `observesTextRunsAcrossChildGraphics`: capture no longer
        records characters by font; verify the corresponding font
        identities and transforms in `capturesEmbeddedFontsAcrossChildGraphics`.
      - **+** `capturesEmbeddedFontsAcrossChildGraphics`: preserve used
        faces, styling and positions for plain and attributed drawings
        in the root and child graphics.
      - **+** `sharesGlyphPathsWithoutChangingPlacements`: repeated
        glyphs share a definition, keeping transform, clip, fill, and
        measured positions at each drawing site.
      - **+** `keepsSpacesWithoutAddingPaths`: a space that has nonempty
        pixel bounds but paints no pixels adds neither a path nor an
        image; subsequent glyphs retain their positions.
      - **+** `preservesVisibleGlyphsWithoutOutlinesAsImages`: use a
        glyph that Java paints without an outline, not a mocked glyph.
        Compare the decoded PNG pixels and their positions with Java's
        painting; verify transform, clip, and opacity at the drawing site.
    - **±** `org.freeplane.plugin.svg.DynamicSvgBrowserTest`
      - **±** `loadsEmbeddedFontsAndKeepsFallbackTextUsable`: keep the
        browser rejection warning and successful display checks,
        including a valid embedded face with a missing glyph.
      - **±** `keepsArtworkReferencesLocalAndMapScriptsInactive`: retain
        current CSP and isolation assertions. Only generated glyph
        `<use>` references resolve outside a node; other references do
        not resolve even when they name an existing glyph ID.
      - **+** `rendersEmbeddedFontsAndSharedPathsInLocalExports`: use
        actual local exports with a font not installed in the browser
        environment. Verify selection by plain drag in static SVG and
        by Command-drag on macOS or Control-drag elsewhere in Dynamic
        SVG (HTML), without panning the map during selection. Verify
        the loaded font and rendered glyph widths against the expected
        face and visible shared paths across nodes. One actual
        browser is sufficient for this checkpoint; Firefox qualifies.
        Unavailable browsers remain unverified.
      - **+** `findsOutlinedNodeByItsOriginalText`: search in a local
        Dynamic SVG (HTML) export for text from an HTML node rendered
        as positioned glyphs; the browser reveals and highlights it.
  - **Manual tests:**
    - **macOS Preferences:** In a desktop build containing this
      subtask, open Preferences → Environment → Export. Enable
      "Embed fonts into SVG", select an installed family in "SVG
      replacement font", and save and close Preferences. Open it
      again and check the saved family. Repeat with "No replacement"
      and check that the selection stays cleared.
    - **macOS font and layout check:** Use a map with a width-limited
      HTML node containing separate text in two faces: a regular face
      listed in "SVG replacement font" and the Java logical family
      `SansSerif`. If necessary, specify `font-family: SansSerif` in
      the HTML. Include visible attributes, details or notes, tags
      and a labeled connector. At a zoom other than 100%, export
      "Scalable Vector Graphic (SVG)" and "Dynamic SVG (HTML)" with
      embedding enabled. First use an eligible replacement family
      visibly different from the original face, then repeat with
      "No replacement". Check that both exports keep the eligible
      original face, use the selected replacement only where needed,
      and retain readable outlines where no replacement is selected.
      Check line wrapping, clipping and label placement, including
      the connector label in static SVG only. After each export,
      check that the map still shows the original fonts, line breaks,
      attribute widths, zoom, fold state and saved or unsaved state.
    - **Folded attribute table:** Save and reopen a map with a folded
      branch containing a node with HTML attributes. Without unfolding
      the branch in Freeplane, export Dynamic SVG (HTML) with a
      replacement selected. Open the exported file and unfold the
      branch there. Check that the attributes fit and use the same
      replacement rule. Check that the branch remains folded in
      Freeplane.
    - **Local browser check on macOS:** Open both output formats
      directly from disk in Safari, Chrome and Edge where installed.
      Drag across selectable text in SVG; in Dynamic SVG (HTML), hold
      Command while dragging. A plain drag in Dynamic SVG (HTML) still
      pans the map. With "No replacement", the outlined
      sample should not select as text, but "Search nodes…" in
      Dynamic SVG (HTML) should still reveal and highlight its node.
      Record the browser and version with any failure. Selection and
      appearance alone do not verify that the browser loaded the
      embedded face; the automated browser tests check that separately.
- **Implementation notes:**
  - **Tradeoffs:**
    - Glyph image capture uses the union of the reported pixel bounds
      and the transformed logical bounds. On macOS, a color glyph can
      paint outside its reported pixel bounds at non-unit scale. Empty
      tiles are still omitted, so the additional bounds do not cause
      invisible glyphs to add images.

## Subtask: Open Preferences without waiting for SVG font discovery

- **Status:** review
- **Scope:** Discover the eligible SVG replacement font families once at
  desktop startup without delaying Preferences. Fill the existing
  dropdown when discovery finishes without changing the selection.
- **Motivation:** Opening Preferences currently inspects font files
  synchronously even when the Export panel is not selected.
- **Scenario:** Preferences opens while the SVG replacement font choices
  are still being discovered. The dropdown shows the saved selection
  and allows No replacement. When the choices arrive, the dropdown
  keeps the current selection, including an unavailable saved family
  or a change made while discovery was running.
- **Constraints:** Keep both SVG exports' validation and capture
  unchanged. Do not cache font bytes or discover fonts in headless mode
  just to build the Preferences list. Refresh the list on restart.
- **Briefing:** The SVG plugin registers the dropdown with the Mind Map
  Preferences builder. This work changes when the choices are loaded,
  not which fonts are eligible or how Preferences saves values.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "plugin.svg" {
      class Activator
      class SvgReplacementFontProperty {
        {static} ~ register(options: OptionPanelBuilder): void
      }
      class SvgExportFonts {
        {static} ~ discover(): SvgExportFonts
        ~ replacementFamilies(): List<String>
      }
    }
    package "core.resources.components" {
      class OptionPanelBuilder
      class ComboProperty {
        + updateComboBoxEntries(\npossibles: List<String>,\ndisplayedItems: List<?>\n): void
      }
    }
  }
  Activator --> SvgReplacementFontProperty : registers in Mind Map
  SvgReplacementFontProperty --> OptionPanelBuilder : registers control creator
  SvgReplacementFontProperty --> SvgExportFonts : discovers during createControl
  ComboProperty <|-- SvgReplacementFontProperty
  @enduml
  ```

  ```plantuml
  @startuml
  participant PreferencesDialogLauncher
  participant OptionPanel
  participant IPropertyControlCreator
  participant SvgExportFonts
  PreferencesDialogLauncher -> OptionPanel : buildPanel(controls)
  OptionPanel -> IPropertyControlCreator : createControl() for each visible control
  IPropertyControlCreator -> SvgExportFonts : discover() and replacementFamilies()
  SvgExportFonts --> IPropertyControlCreator : eligible family names
  IPropertyControlCreator --> OptionPanel : dropdown
  @enduml
  ```

  The existing regression covers saving, reopening, clearing, and
  unavailable saved fonts. It does not cover discovery that is still
  running. The repository README points to external user documentation;
  there is no project glossary or living document describing this
  loading behavior.
- **Analysis:**
  - Start discovery once at desktop startup on a worker so that opening
    Preferences does not scan font files or wait for the worker.
  - Use the same selection rules before and after loading so availability
    changes do not change a saved value or an edit in the open dialog.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "plugin.svg" {
      class "<plain>**=**</plain> Activator" as Activator
      class "<plain>**±**</plain> SvgReplacementFontProperty" as Property {
        {static} ~ <plain>**±**</plain> register(options: OptionPanelBuilder): void
        {static} ~ <plain>**+**</plain> register(\noptions: OptionPanelBuilder,\nfamilies: CompletableFuture<List<String>>\n)\n: void
        {static} ~ <plain>**+**</plain> discoverFamilies(\ndiscover: Supplier<List<String>>\n)\n: CompletableFuture<List<String>>
      }
      class "<plain>**=**</plain> SvgExportFonts" as Fonts {
        {static} ~ <plain>**=**</plain> discover(): SvgExportFonts
        ~ <plain>**=**</plain> replacementFamilies(): List<String>
      }
    }
    package "core.resources.components" {
      class "<plain>**=**</plain> OptionPanelBuilder" as Builder
      class "<plain>**=**</plain> ComboProperty" as Combo {
        + <plain>**=**</plain> updateComboBoxEntries(\npossibles: List<String>,\ndisplayedItems: List<?>\n): void
      }
    }
  }
  Activator --> Property : registers in Mind Map
  Property --> Fonts : discovers on the worker
  Property --> Builder : registers control creator
  Combo <|-- Property
  @enduml
  ```

  ```plantuml
  @startuml
  participant Activator
  participant "SVG replacement font" as Property
  participant SvgExportFonts
  participant OptionPanel
  Activator -> Property : register at desktop startup
  Property ->> SvgExportFonts : discover once on daemon worker
  OptionPanel -> Property : create control without waiting
  Property --> OptionPanel : cached choices or No replacement
  OptionPanel -> Property : load saved selection
  SvgExportFonts -->> Property : immutable family names
  Property -> Property : update choices on Swing event thread
  Property -> Property : restore current selection without firing a change
  @enduml
  ```

  Capture only the family names in the completion shared by all dialogs
  for that registration. On failure, keep No replacement and any current
  value; do not retry from Preferences. Do not retain closed controls
  strongly while discovery is pending. Exports keep their existing
  discovery and validation. No new preference or label.

  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `SvgReplacementFontPropertyTest`
      - **+** `opensPreferencesWhileReplacementFontsAreBeingDiscovered`:
        hold discovery open and verify it started once off the event
        thread. Open two Preferences instances before it finishes. Verify
        one can clear the saved value and the other keeps it when the
        choices arrive on the event thread, with no synthetic change.
        Reopen with the cached choices without another scan.
      - **+** `keepsTheSavedReplacementWhenDiscoveryFails`: keep the
        saved value and No replacement after a failed scan, including
        on reopening Preferences.
      - **±** `savesOneReplacementFontForBothSvgFormats`: exercise the
        same persistence and export behavior with the choices ready.
      - **=** `preservesUnavailableReplacementWhenPreferencesAreSavedUnchanged`:
        saving without changing an unavailable value leaves it intact.
    - **=** `ExportDynamicSvgTest`
      - **=** `registersHtmlExportWithoutReplacingExistingExports`:
        Mind Map registers the preference and all three exports.
      - **=** `registersCodeExplorerExportsWithoutItsOwnPreferencesPanel`:
        Code Explorer does not require a Preferences builder.

## Subtask: Subset embedded fonts in Dynamic SVG (HTML)

- **Status:** review
- **Scope:** After capture, embed a smaller subset of each eligible font
  face when it can preserve the selectable text that uses that face.
  Keep the full face when subsetting is forbidden, cannot preserve
  rendering, or does not reduce the file size.
- **Motivation:** Whole font files can dominate the HTML size even when
  the exported map uses few characters. Keep the export self-contained
  and its text selectable without embedding unused glyphs.
- **Scenario:** A Dynamic SVG (HTML) export embeds a smaller font when
  the browser can render and select the same text in the same node
  layout. The same glyph shapes, advances, positions, wrapping, and
  fit inside nodes are preserved relative to the full-font export in
  the same browser. Small differences at glyph edges are acceptable.
  If those properties cannot be preserved, the export embeds the full
  face.
- **Constraints:** Reuse "Embed fonts into SVG" and the existing
  replacement font choice. Do not add a preference, change font
  selection or layout, or change static SVG or PDF export. Respect
  font embedding and subsetting restrictions.
- **Briefing:** `freeplane_plugin_svg` owns font discovery, capture,
  and font embedding. The subtask changes the embedded font data for
  Dynamic SVG (HTML), not font choice or layout during capture. Use
  Java 8 APIs and the existing FontBox dependency.
- **Research:**

  ```plantuml
  @startuml
  participant ExportDynamicSvg
  participant SvgExportText
  participant DynamicSvgDocument
  ExportDynamicSvg -> SvgExportText : addToManifest(manifest)
  SvgExportText -> SvgExportText : encode the full bytes of each used face
  SvgExportText --> ExportDynamicSvg : populated fontFaces and glyphPaths
  ExportDynamicSvg -> DynamicSvgDocument : write(destination)
  @enduml
  ```

  The 24-node Introduction to Quantum Mechanics sample uses Arial
  Regular and Bold. Its full-font HTML is 2,224,352 bytes. Offline
  substitutions changed only the embedded font records and, for WOFF,
  the viewer's accepted font format and script hash.

  On Linux aarch64 Firefox 160.0, the original export reproduced the
  same screenshot on reopening. Both the glyph-ID-preserving subset
  and the HarfBuzz subset changed the same 56 pixels in two text
  elements containing `Ψ`, while all 61 SVG text geometries and text
  selection matched. Subsetting only Bold, repacking the full TTF
  without `DSIG`, and wrapping the full faces in WOFF changed no
  pixels. The lossless WOFF export was 1,307,656 bytes. Retaining the
  glyphs used by FreeType to compute Greek alignment zones reduced the
  difference to 14 pixels; retaining the Greek block also left 14.
  Enlarged screenshots locate the remaining changes on the superscript
  `²`, not on `Ψ`. The experiment isolates the changes to removing
  glyphs from Regular but does not establish all rendering dependencies.
  Evidence: `build/svg-subset-pixels.oXhE81/browser.log` and
  `build/svg-subset-hinting.s3rez5/browser.log`.

  Batik's DOM group manager exposes the actual `text` and `tspan`
  elements before serialization. The bundled Gentium face is a licensed
  TrueType test fixture with short `loca` offsets; the Arial sample uses
  long offsets. FontBox reads the original font tables and character maps,
  but its subsetter renumbers glyph IDs and does not preserve the layout
  tables needed here.

  The repository README links to external user documentation. There
  is no project glossary or living document for the embedded font
  representation.
- **Analysis:**
  - Compare the subset with the full-font export in the same browser.
    Require the same selectable text, glyph shapes and text geometry
    relative to the node layout, not identical pixels, because font
    embedding is intended to keep text and nodes matched.
  - Implement font subsetting separately from the Preferences change
    so that the Preferences fix does not depend on subset eligibility
    or rendering verification.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.plugin.svg" {
    class "<plain>**±**</plain> ExportDynamicSvg" as Dynamic {
      ~ <plain>**±**</plain> capture(\ncapture: MapViewExportCapture,\nexportText: SvgExportText\n)\n: DynamicSvgDocument
    }
    class "<plain>**±**</plain> ExportVectorGraphic" as Vector
    class "<plain>**±**</plain> SvgExportText" as Text {
      ~ <plain>**+**</plain> trackSelectableText(): void
      ~ <plain>**+**</plain> recordSelectableText(face: Face, element: Element): void
      ~ <plain>**±**</plain> addToManifest(manifest: JsonObject): void
    }
    class "<plain>**+**</plain> SvgTrueTypeSubset" as Subset {
      {static} ~ <plain>**+**</plain> smallerFont(\noriginal: byte[],\ncharacters: BitSet\n)\n: byte[]
    }
  }
  Dynamic --|> Vector
  Dynamic --> Text : enables collection for Dynamic SVG HTML
  Vector --> Text : records text under the assigned face
  Text --> Subset : tries a smaller standalone TrueType font
  @enduml
  ```

  ```plantuml
  @startuml
  participant ExportDynamicSvg
  participant ExportVectorGraphic
  participant SvgExportText
  participant SvgTrueTypeSubset
  ExportDynamicSvg -> SvgExportText : trackSelectableText()
  ExportDynamicSvg -> ExportVectorGraphic : paint each visible node
  ExportVectorGraphic -> SvgExportText : record text emitted under each face
  ExportVectorGraphic --> ExportDynamicSvg : node artwork
  ExportDynamicSvg -> ExportDynamicSvg : restore live view after capture
  ExportDynamicSvg -> SvgExportText : addToManifest(manifest)
  SvgExportText -> SvgTrueTypeSubset : smallerFont(original, characters)
  SvgTrueTypeSubset --> SvgExportText : smaller font or original bytes
  SvgExportText --> ExportDynamicSvg : fontFaces and glyphPaths
  @enduml
  ```

  Collect only direct SVG text content as each face is assigned to its
  `text` or `tspan` element. Do not inspect serialized artwork or collect
  node search text. Include the exported characters and canonical
  equivalents; do not subset if the text requires unhandled character
  handling. Support left-to-right Latin and Greek text, including ordinary
  whitespace, punctuation, and digits; do not subset faces for
  right-to-left text, variation selectors, or unhandled shaping cases.

  Support static standalone TrueType fonts with `glyf` and short or long
  `loca`. Read all supported Unicode and Mac Roman character maps; keep
  the missing glyph and support glyphs for spaces and mirrored ASCII
  punctuation. Close over applicable single substitutions, ligatures,
  and reachable actions of contextual substitutions, regardless of
  whether a feature is optional or required. Keep any justification
  extenders and recursively keep composite components. Retain glyph IDs,
  advance widths, positioning and substitution tables, and outlines and
  instructions of every retained glyph. Clear only unused `glyf` entries,
  rebuild `loca` and checksums, and remove an invalidated `DSIG`.

  Keep the original bytes if the font forbids subsetting, uses an
  unsupported table, character map, or substitution lookup, cannot be
  read or rewritten safely, or the subset is not smaller. Do not change
  the manifest format, the HTML viewer, or either other export format.

  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `SvgTrueTypeSubsetTest`
      - **+** `removesUnusedOutlinesWithoutChangingGlyphIdsOrMetrics`:
        load the smaller Gentium face and compare retained outlines,
        glyph IDs, and metrics; verify that an unused outline is removed.
      - **+** `keepsRequiredLigaturesAndTheirCompositeComponents`:
        keep the glyph emitted by a required ligature and the outline
        of its component even when neither is in the source text.
      - **+** `keepsTheFullFontWhenSubsettingIsForbidden`:
        the no-subsetting flag leaves the font bytes unchanged.
      - **+** `keepsTheFullFontForUnsupportedOrInvalidInput`:
        unsupported font layout or text and invalid font data leave the
        font bytes unchanged.
      - **+** `keepsTheFullFontWhenNoOutlinesCanBeRemoved`:
        a subset that saves no space leaves the font bytes unchanged.
    - **±** `DynamicSvgBrowserTest`
      - **+** `keepsTextAlignedWithNodesInTheSmallerExport`:
        open the subset and full font variants of the same local HTML
        export, verify both faces load, and compare selectable text,
        character geometry, line positions and node bounds.
      - **=** `rendersEmbeddedFontsAndSharedPathsInLocalExports`:
        both SVG formats retain selectable embedded text and reusable
        glyph paths.
- **Implementation notes:**
  - **Tradeoffs:**
    - The subsetter bounds the number of parsed substitution rules and
      passes over them. If it reaches those limits, it keeps the full
      font rather than publishing a subset with an incomplete set of
      retained glyphs.

## Subtask: Export Dynamic SVG (HTML) without aborting on unsupported summaries

- **Status:** review
- **Scope:** Keep in-scope nodes, summary labels, and supported brackets
  in Dynamic SVG (HTML). Warn with the affected node IDs when an
  unsupported bracket is omitted. Support level-1 summaries below a
  summary label without adding support for summaries of other summary
  groups. When the source is Outline view, omit all summary brackets
  without a warning and retain the existing interactive HTML layout.
- **Motivation:** A summary bracket that Dynamic SVG (HTML) cannot
  render should not prevent exporting the rest of the map.
- **Scenario:** A map has a level-1 summary below a summary label and a
  separate summary of other summary groups. Dynamic SVG (HTML) keeps
  the level-1 brackets. It keeps the label of the summary of other
  summary groups without its bracket, and the export warning identifies
  that summary by node ID. Exporting the same map from Outline view
  keeps the in-scope nodes and labels without any brackets or summary
  warning. In either export, in-scope content remains available to fold,
  unfold, and search.
- **Constraints:** Do not guess at group membership or include excluded
  map content in the export or warning. Do not change other export
  formats or the behavior of unrelated export failures.
- **Briefing:** `ExportDynamicSvg` owns the summary manifest records.
  `MapViewExportCapture` supplies the retained views and initial folding;
  `DynamicSvgDocument` validates and atomically writes the HTML. The
  bundled viewer lays out the retained tree and draws its brackets.
- **Research:**

  ```plantuml
  @startuml
  participant NodeView
  participant SummaryEdgePainter
  participant ExportDynamicSvg
  participant DynamicSvgDocument
  participant "HTML viewer" as Viewer
  opt source layout is not Outline view
    NodeView -> SummaryEdgePainter : paint summary edges
  end
  ExportDynamicSvg -> ExportDynamicSvg : capture summaries without checking the view layout
  alt unsupported summary structure
    ExportDynamicSvg -> ExportDynamicSvg : report export error before writing
  else capture and validation succeed
    ExportDynamicSvg -> DynamicSvgDocument : write HTML with accepted summaries
    DynamicSvgDocument --> Viewer : HTML manifest
    Viewer -> Viewer : lay out and draw brackets from summary records
  end
  @enduml
  ```

  `captureSummaries` rejects a level-1 summary under a summary ancestor
  as well as higher summary levels and some missing or overlapping
  markers. The viewer builds groups per parent and already measures and
  positions summary-marker descendants recursively. It does not check
  for Outline view.

  `MMapController.addNewSummaryNodeStartEditing` marks the first
  ordinary group's start with `FirstGroupNodeFlag`. For a summary of
  other summary groups, it puts that flag on the first summarized
  summary marker instead. `SummaryLevels` identifies levels and group
  boundaries per side. A marker that starts a higher-level group can
  therefore still end a valid level-1 group. The exporter must not
  interpret that flag as the start of its own level-1 group.

  `ExportDynamicSvgTest.reportsUnsupportedInScopeStructures` currently
  expects aborts for malformed summaries and unsupported connectors.
  `retainsFilteredSummaryContentAndInScopeConnectors` checks filtered
  groups. `DynamicSvgBrowserTest` covers local HTML and folding for a
  single level-1 group, not a group below a summary label or a map
  exported from Outline view.

  `README.md` points to external documentation and does not describe
  summary export behavior. No in-repository documentation or project
  glossary describes this contract.
- **Analysis:**
  - Omit only unsupported brackets so that the rest of the export
    remains usable and supported summary relationships remain visible.
  - Include level-1 summaries below a summary label because their
    members are siblings under that label, not other summary groups.
  - Omit all summary brackets without warning from Outline view because
    Freeplane does not draw those brackets in that view.
- **Design:**

  ```plantuml
  @startuml
  participant ExportDynamicSvg
  participant MapViewExportCapture
  participant MapView
  participant SummaryLevels
  participant DynamicSvgDocument
  participant UITools
  ExportDynamicSvg -> MapViewExportCapture : capture retained tree and artwork
  MapViewExportCapture -> ExportDynamicSvg : capture callback
  ExportDynamicSvg -> MapView : getLayoutType()
  alt Outline view
    ExportDynamicSvg -> ExportDynamicSvg : leave summaries and warning IDs empty
  else Map view
    ExportDynamicSvg -> SummaryLevels : resolve levels and membership on original siblings
    ExportDynamicSvg -> ExportDynamicSvg : record supported brackets and IDs of unsupported brackets in scope
  end
  MapViewExportCapture --> ExportDynamicSvg : return after restoring the source view
  alt capture succeeded
    ExportDynamicSvg -> DynamicSvgDocument : validate and atomically write HTML
    DynamicSvgDocument --> ExportDynamicSvg : write result
  end
  alt capture or write failure
    ExportDynamicSvg -> UITools : report export failure only
  end
  ExportDynamicSvg -> ExportDynamicSvg : clear waiting cursor
  opt successful write with summary marker IDs to report
    ExportDynamicSvg -> UITools : show one warning with affected node IDs
  end
  @enduml
  ```

  - Determine groups before projecting them onto the retained export
    tree, using unfiltered `SummaryLevels` for each parent with a
    retained summary marker and the current view root. A summary is local
    to its parent and side. Do not use summary ancestry as a rejection
    condition or treat a higher-level start flag as a level-1 start.
  - For a level-1 summary, use `summarizedNodes` for its members in
    native sibling order. Find the start with `findGroupBeginNodeIndex`
    on the preceding same-side level-0 sibling. The start must precede
    the summary on that side, follow any preceding summary on that
    side, have `FirstGroupNodeFlag`, not be a summary marker, and be
    retained. This bounds each level-1 bracket to its own sibling
    range. Do not infer a missing start or merge groups across an
    excluded boundary. If the start has retained content or descendants,
    include it as the first member so the viewer does not suppress it.
  - Only emit a bracket for a group with retained members and retained
    summary children. A marker at level 0 or a start without a summary
    marker does not describe a bracket. If scope removes all members
    or all summary children, do not warn. If both remain, warn for an
    unsupported higher-level bracket or a level-1 bracket whose
    required start or membership cannot be established. Keep
    independently resolved brackets.
  - Keep the parent, content, and initial folding of nodes and labels
    for omitted brackets. The viewer uses their ordinary retained tree
    paths and does not draw a bracket. Keep `DynamicSvgDocument`, the
    manifest schema, and the viewer layout unchanged. In particular,
    Outline view exports use `summaries: []`, not a separate viewer
    layout. No changes to native view layout or other export engines.
  - Collect the summary marker IDs for the warning in a set local to
    `ExportDynamicSvg` for the current export. Use the manifest's ID
    mapping in capture order without repeats; do not assign model IDs.
    Do not put the warning or any excluded content in the HTML. After
    a successful write, show one standard Freeplane warning with the
    affected IDs; do not show it after capture or write failure. Clear
    the waiting cursor before showing the warning.
  - Replace the unused `dynamic_svg_unsupported_summary` error key
    with `dynamic_svg_omitted_summary_brackets` in
    `freeplane/src/viewer/resources/translations/Resources_en.properties`.
    The English warning is `Dynamic SVG (HTML) was exported without
    summary brackets at these nodes: {0}`. Remove the retired error
    key from existing translations; leave unrelated keys unchanged.
  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.ExportDynamicSvgTest`
      - **-** `reportsUnsupportedInScopeStructures`: the summary-abort
        expectation is obsolete. The next three cases verify the
        unchanged connector failure and the new summary outcomes.
      - **+** `rejectsUnsupportedInScopeConnectors`: the same three
        unsupported connector shapes still cause an identifying error
        and leave existing destination bytes unchanged.
      - **+** `keepsLevel1BracketsWhenOmittingASummaryOfSummaryGroups`:
        use the native marker order, with the higher-level start flag
        on the first summarized summary marker. Assert exact bracket
        membership for both level-1 groups and an independent group on
        the opposite side. Retain the higher-level label and its parent
        path. Verify a single warning containing only the higher-level
        marker ID, after the destination contains the exported HTML and
        the source view and waiting cursor have been restored.
      - **+** `omitsBracketsWithMissingStartMarkers`: export two
        level-1 summaries with no required start and an independent
        valid group. Keep their member and label content and the valid
        bracket. Warn once with both omitted summary marker IDs, without
        the valid marker ID or the ID or content of a filtered-out
        malformed summary. Assert no error dialog.
      - **+** `keepsContentOnTheFirstGroupNode`: a first-group node with
        content is the first member of its level-1 bracket, not hidden
        by the start marker reference.
      - **+** `exportsOutlineViewWithoutSummaryBracketsOrWarning`:
        export a source Outline view with supported and unsupported
        groups. Assert empty `summaries`, retained nodes and labels,
        initial folding, unchanged source layout, and no summary
        warning or error dialog.
      - **±** `retainsFilteredSummaryContentAndInScopeConnectors`:
        confirm the exact surviving membership and no warnings with
        filtering. When all members or all summary children are out
        of scope, no bracket or warning remains.
      - **±** `reportsWriteFailureWithoutReportingSuccess`: use a map
        that would otherwise produce a summary warning; failed writes
        or replacement report only an error, preserve the destination,
        clean up temporary output, and restore the waiting cursor.
      - **=** `leavesDestinationUnchangedWhenCaptureFails`: unrelated
        artwork capture failure still preserves the destination and
        restores source folding and the waiting cursor.
    - **±** `org.freeplane.plugin.svg.DynamicSvgBrowserTest`
      - **+** `opensWithLevel1BracketsBelowSummaryLabels`: open the
        actual local export with a level-1 group under a summary label.
        Verify the two bracket IDs, their placement relative to their
        own members, and the visibility of a first-group node with
        content. Use browser clicks and keys to fold branches and
        search through the summary-label subtree; verify both brackets
        follow their respective parent branches.
      - **+** `opensWithoutSummaryBracketsFromOutlineView`: open actual
        local HTML exported from Outline view with summary content.
        Verify no bracket before or after expanding, and search for and
        reveal a retained summary label.
      - **=** `opensLocallyWithInitialFolding`: ordinary summary,
        connector, and branch visibility are unchanged.
      - **=** `foldControlsUpdateTheRenderedMap`: existing summary and
        branch folding, connectors, and expand/collapse-all still work.
- **Implementation notes:**
  - **Tradeoffs:**
    - Use the existing scrollable Freeplane warning dialog so a long
      list of summary marker IDs remains readable and copyable.

## Subtask: Preserve connectors in Dynamic SVG (HTML)

- **Status:** review
- **Scope:** Preserve Line and Linear path connectors in Dynamic SVG
  (HTML), including a Line connector from a node to itself. Draw Simulate
  edge connectors between different nodes using the HTML viewer's
  parent–child edge rendering, with no arrowheads. Preserve the native
  curve for Simulate edge connectors from a node to itself. None of the
  four connector shapes requires a substitution warning.
- **Motivation:** An in-scope connector shape should not prevent export
  or remove the connection from the exported map.
- **Scenario:** A map contains a Line connector from a node to itself,
  a Linear path connector, and a Simulate edge connector between
  different nodes. The first two keep their shape. The third looks like
  a parent–child edge in the exported HTML, but does not change which
  branches fold or unfold. It is visible only while both nodes are
  visible. A Simulate edge connector from a node to itself keeps its
  Map view curve. Freeplane does not warn about any of these connectors.
- **Constraints:** Retain the current view root, filters, initial folding,
  and connector scope. Do not change the source map, other export
  formats, or unrelated export failures. Match the HTML viewer's edges,
  not the desktop edge styles. Do not add connector labels or reproduce
  the desktop's Outline view connector routing.
- **Briefing:** `freeplane_plugin_svg` owns the export, manifest checks,
  and bundled viewer. The core `ConnectorView` paints the geometry for
  Curve, Line, and Linear path; the export already uses it at zoom 1.
- **Research:**

  ```plantuml
  @startuml
  participant ExportDynamicSvg as Export
  participant ConnectorView as Native
  participant DynamicSvgDocument as Document
  participant "dynamic-svg.html" as Viewer
  Export -> Export : Select connectors with both ends in scope\nand visible to the filter
  alt Curve
    Export -> Native : Capture cubic path, arrows, and stroke
    Export -> Document : Write Curve link record
    Document -> Viewer : Bundle the link record and viewer\nin one HTML file
  else Line, Linear path or Simulate edge
    Export -> Export : Fail before writing
  end
  Viewer -> Viewer : Draw parent–child edges with a fixed style
  Viewer -> Viewer : Draw Curve connectors between visible nodes
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package plugin.svg {
      class "ExportDynamicSvg" as Export
      class "DynamicSvgDocument" as Document {
        ~ write(destination: Path): void
      }
    }
    package view.swing.map.link {
      class "ConnectorView" as Native {
        + getExportGeometry(): ExportGeometry
      }
      class "ConnectorView.ExportGeometry" as Geometry {
        + curve: CubicCurve2D
        + arrows: List<Polygon>
        + stroke: BasicStroke
      }
    }
  }
  Export --> Native : captures Curve by painting
  Native --> Geometry : returns a detached copy
  Export --> Document : supplies the manifest
  @enduml
  ```

  - With both endpoints visible, `MapView` uses `EdgeLinkView` for
    Simulate edge between different nodes in Map view. It uses the
    target's edge style and no arrows. For Simulate edge from a node to
    itself, `MapView` uses `ConnectorView`, whose default path is cubic.
  - `ConnectorView` paints a `Line2D` for Line, with its far end at the
    start inclination for a self-connector. Linear path is a move and
    three line segments, with a bend associated with each endpoint.
    Either arrow can be absent if its direction segment has zero length.
    `getExportGeometry()` currently accepts only a `CubicCurve2D`.
  - `rejectsUnsupportedInScopeConnectors` verifies the current rejection.
    `rejectsInvalidManifestBeforeReplacingDestination` treats `LINE` on
    a Curve record as invalid. The local browser tests already check
    Curve connectors and arrows through real fold controls.
  - `README.md` links user documentation but does not describe Dynamic
    SVG (HTML). No project glossary or document list was found in the
    checkout. The original export and summary subtasks describe the
    relevant export scope and failure rules.
- **Analysis:**
  - Keep all four in-scope connector shapes so that a shape does not
    erase a connection or prevent export.
  - Use the HTML viewer's parent–child edge rendering for Simulate edge
    between different nodes so it matches the edges in the exported map.
  - Keep the curve for Simulate edge from a node to itself because that
    is what Freeplane already draws in Map view. Warn in neither case.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package plugin.svg {
      class "<plain>**±**</plain> ExportDynamicSvg" as Export
      class "<plain>**±**</plain> DynamicSvgDocument" as Document {
        ~ <plain>**=**</plain> write(destination: Path): void
      }
    }
    package view.swing.map.link {
      class "<plain>**±**</plain> ConnectorView" as Native {
        + <plain>**±**</plain> getExportGeometry(): ExportGeometry
      }
      class "<plain>**±**</plain> ConnectorView.ExportGeometry" as Geometry {
        + <plain>**-**</plain> curve: CubicCurve2D
        + <plain>**-**</plain> arrows: List<Polygon>
        + <plain>**+**</plain> path: Path2D.Double
        + <plain>**+**</plain> sourceArrow: Polygon
        + <plain>**+**</plain> targetArrow: Polygon
        + <plain>**=**</plain> stroke: BasicStroke
      }
    }
  }
  Export --> Native : captures native connector paths and arrows
  Native --> Geometry : returns a detached copy
  Export --> Document : supplies shape-specific link records
  @enduml
  ```

  - In `ConnectorView`, retain the painted source and target polygons
    separately in place of the untagged list. Use those same polygons
    for hit detection; keep desktop painting and hit detection behavior.
    `ExportGeometry` copies the path and painted polygons, uses `null`
    for an unpainted arrow, and shares the immutable stroke. Do not
    change the connector model.

  ```plantuml
  @startuml
  participant ExportDynamicSvg as Export
  participant ConnectorView as Native
  participant DynamicSvgDocument as Document
  participant "dynamic-svg.html" as Viewer
  Export -> Export : Select connectors with both ends in scope\nand visible to the filter
  alt Simulate edge between different nodes
    Export -> Export : Record endpoints and Simulate edge
  else Curve, Line, Linear path or Simulate edge from a node to itself
    Export -> Native : Paint at zoom 1 and capture path, arrows, and stroke
    Native --> Export : Detached geometry
    Export -> Export : Encode geometry relative to endpoints
  end
  Export -> Document : Write the manifest with the bundled viewer
  Document -> Document : Validate the link records before atomic replacement
  loop Initial layout and each fold or unfold
    Viewer -> Viewer : Position nodes and draw parent–child edges
    alt Both endpoints visible and shape is Simulate edge
      Viewer -> Viewer : Use the parent–child edge path and stroke rules
    else Both endpoints visible and shape is Curve, Line or Linear path
      Viewer -> Viewer : Draw the captured shape and arrows\nat the current endpoints
    end
  end
  @enduml
  ```

  - Keep the four link fields listed below. `LinkStyle.shape` means the
    shape rendered by the viewer: a Simulate edge self-connector has
    `CUBIC_CURVE` with its native geometry. `EDGE_LIKE` is permitted only
    when the IDs differ. No desktop edge properties are serialized for
    it. Other manifest sections and the bundled-file contract are
    unchanged. No compatibility path is needed for previous exports,
    which include their own viewer.

  ```text
  Link:
    sourceId: string              # retained content node ID
    targetId: string              # retained content node ID
    resolved: LinkStyle
    geometry: LinkGeometry or null
  LinkStyle:
    shape: CUBIC_CURVE | LINE | LINEAR_PATH | EDGE_LIKE
    color: string                 # #rrggbb; absent for EDGE_LIKE
    alpha: integer                # 0–255; absent for EDGE_LIKE
  LinkGeometry:                   # null for EDGE_LIKE
    zoom: number                  # exactly 1
    sourceAnchor: Point
    targetAnchor: Point
    sourceControl: Point          # only for CUBIC_CURVE
    targetControl: Point          # only for CUBIC_CURVE
    sourceBend: Point             # only for LINEAR_PATH
    targetBend: Point             # only for LINEAR_PATH
    arrowPolygons: Arrow[]
    strokeWidth: number           # positive
    strokeDash: number[]          # nonnegative; empty means solid
    strokeCap: integer            # 0–2, BasicStroke meanings
    strokeJoin: integer           # 0–2, BasicStroke meanings
  Arrow:
    end: source | target          # at most one polygon per endpoint
    points: Point[]               # at least three points
  Point:
    x: number                     # finite
    y: number                     # finite
  ```

  - For native geometry, require one move and one cubic segment for
    Curve, one move and one line segment for Line, or one move and
    three line segments for Linear path. Read that sequence from the
    captured path without flattening. Anchors are relative to their
    respective node artwork, including the existing three-pixel inset.
    For a Line self-connector, both anchors use the same artwork origin;
    the target anchor is the far end of the painted line, not the
    ordinary target link point. Controls and bends are relative to the
    anchor at the same end. Preserve stroke style and opacity.
  - Curve and Linear path arrow polygons are relative to the anchor at
    their painted end. For Line, express each polygon relative to its
    anchor in coordinates along and perpendicular to the native line,
    with the along direction from source to target. In the viewer use
    the corresponding directions of the current line to place the
    polygons; do not draw arrows on a zero-length line. Preserve the
    absence of an arrow at a coincident Line or Linear path tangent
    where native rendering paints none. Keep the existing Curve arrow
    validation. Reject unexpected native geometry rather than silently
    replacing or omitting the connector.
  - Share the existing parent–child path formula through `edgePath` and
    the existing `.edge` CSS rule. Leave parent–child anchors unchanged.
    For Simulate edge, use the same anchor rules when the artwork spans
    are disjoint horizontally, taking the direction from their current
    positions. When the spans touch or overlap horizontally, use both
    right edges. In both cases use artwork mid-heights and the
    midpoint between the two anchor x coordinates for the controls.
    Keep the path in the connector layer with `.crosslink`, the existing
    endpoint attributes and title, and the existing link count. Do not
    add arrowheads or a parent–child relationship. Both endpoints must be
    visible for any connector to appear.
  - Validate shape-specific fields and endpoint references before
    writing. Keep existing scope, state restoration, and error handling;
    retain the existing summary warning. Remove the retired
    `dynamic_svg_unsupported_connector` message from English and editor
    `es`, `ja`, `sv`, and `uk_UA`. Add no connector warning or preference.
  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `ConnectorViewExportTest`
      - **±** `capturesCompleteCubicGeometryWithoutChangingVisibility`:
        check the same cubic coordinates, source and target arrows,
        and stroke with both connector visibility settings.
      - **±** `returnsDetachedConnectorGeometry`: change captured path
        and polygons for a connector between nodes and a self-connector;
        reacquisition and model inclinations are unchanged.
      - **+** `capturesTheFarAnchorOfALineSelfConnector`: the native
        path ends at the start inclination, with the target arrow at
        that end even though both endpoints refer to the same node.
      - **+** `capturesLinearPathBendsAndThePaintedArrowEnd`: both bends
        match native geometry; if only the target arrow is painted
        because the source tangent is zero, it is still a target arrow.
    - **±** `ExportDynamicSvgTest`
      - **-** `rejectsUnsupportedInScopeConnectors`: remove the old
        rejection; `exportsAllConnectorShapesWithoutWarnings` replaces it.
      - **+** `exportsAllConnectorShapesWithoutWarnings`: export one map
        containing Curve, Line between different nodes, a Line
        self-connector, Linear path, and both forms of Simulate edge.
        Verify the saved endpoint IDs, link records, shape-specific
        geometry, absence of warnings, and unchanged connector models.
      - **=** `retainsFilteredSummaryContentAndInScopeConnectors`:
        excluded and out-of-scope connectors remain absent.
      - **=** `reportsWriteFailureWithoutReportingSuccess`: retain the
        write error and absence of a post-write warning on failure.
    - **±** `DynamicSvgDocumentTest`
      - **±** `rejectsInvalidManifestBeforeReplacingDestination`:
        check unknown shape, Line with Curve controls, Linear path with
        a missing bend, Simulate edge with geometry or identical IDs,
        and malformed or non-finite points. Invalid records leave the
        destination and temporary directory unchanged.
    - **±** `DynamicSvgBrowserTest`
      - **+** `redrawsLinesAndLinearPathsWhenFoldingMovesNodes`: use real
        fold controls in the local HTML. Check straight Line segments,
        rotated arrows on the changed Line, translated self-Line
        endpoints and arrows, Linear path bends, and connector visibility
        as endpoints leave and reenter the layout.
      - **+** `drawsSimulateEdgeAsAnEdgeWithoutChangingFolding`: compare
        a Simulate edge path and computed stroke against a parent–child
        edge with the same endpoints; verify no arrows on it, a visible
        path for same-column endpoints, and a native curve for a
        Simulate edge self-connector. Fold and unfold with actual
        controls and verify both link visibility and the unchanged tree.
      - **=** `foldControlsUpdateTheRenderedMap`: keep the existing
        Curve, arrow, and folding verification.
  - **Automated checks:**
    - `check_translation`: removing the retired connector message leaves
      the translation files valid.

## Subtask: Export SVG text as shapes without embedding fonts

- **Status:** review
- **Scope:** Replace "Embed fonts into SVG" with one shared setting for
  static SVG and Dynamic SVG (HTML):
  - **Use installed fonts:** Keep the existing embedding-off behavior,
    including Batik's mapping of Java logical fonts to CSS generic
    families. Do not use the replacement font or embed font files.
  - **Embed fonts:** Keep the existing embedding and replacement rules.
    For Java composite fonts, use the selected replacement before
    layout if one is selected; with "No replacement", draw the original
    glyphs as shapes or images. Do not reference a CSS generic family
    in place of the composite font.
  - **Convert text to shapes:** Draw all exported text with its original
    fonts, using shared glyph paths or embedded images for visible
    glyphs without outlines. Do not embed font files or apply the
    replacement font. The visible text is not selectable.
  - Preserve existing saved behavior in user profiles and in older
    settings files loaded through Preferences: checked becomes
    **Embed fonts**; unchecked becomes **Use installed fonts**.
  - Preserve clipping when either SVG format draws text using shared
    glyph paths, including the glyph fallback in **Embed fonts**.
- **Motivation:** Preserve the appearance of the original glyphs
  without distributing font files or depending on the browser's
  installed fonts. Keep this choice distinct from selectable text
  that relies on installed fonts.
- **Scenario:** A map uses a standalone font and a Java composite font.
  In Preferences → Environment → Export, **SVG text output** applies to
  both SVG formats. **Use installed fonts** keeps text selectable where
  it is already exported as text; the browser chooses the fonts.
  **Embed fonts** keeps the current embedding and replacement behavior.
  **Convert text to shapes** preserves the original glyphs without
  font files or selectable text in the artwork. Dynamic SVG (HTML)
  still finds the node by its original text. When text is drawn as
  shapes, the same portions of each glyph are visible as in the map.
  On upgrade or when loading an older settings file, the saved
  checkbox selects the corresponding choice.
- **Glossary:**
  - **SVG text output:** The shared choice of how the two SVG formats
    represent map text in the exported artwork.
    - **Use installed fonts** and **Embed fonts** are the existing
      unchecked and checked behaviors, respectively.
    - **Convert text to shapes** captures the original glyphs as
      artwork without embedding font files.

  ```mermaid
  flowchart LR
    output[SVG text output] -->|offers| installed[Use installed fonts]
    output -->|offers| embedded[Embed fonts]
    output -->|offers| shapes[Convert text to shapes]
    installed -->|lets the browser render| text[Selectable text]
    embedded -->|can include| files[Font files]
    shapes -->|includes the original glyphs as| artwork[Artwork]
  ```

- **Constraints:** Preserve the original layout in **Convert text to
  shapes**. Keep Dynamic SVG (HTML) node search and text selection
  gestures unchanged. Do not change PDF, other export formats, or the
  timing of replacement font discovery and display. Keep SVG font
  policy in the SVG plugin. Do not change map text, styles, export
  scope, or state restoration.
- **Briefing:** The SVG plugin owns export text and font policy.
  Preferences uses core's XML controls and application property store.
  Both SVG exporters paint Swing artwork through Batik; only Dynamic
  SVG (HTML) adds node search metadata and a viewer.
- **Research:**

  ```plantuml
  @startuml
  actor User
  participant OptionPanel
  participant ResourceController
  participant "ExportSvg / ExportDynamicSvg" as Export
  participant SvgExportText
  participant SvgExportFonts
  participant MapViewExportCapture
  participant SVGExportGraphics2D
  User -> OptionPanel : confirm Embed fonts into SVG
  OptionPanel -> ResourceController : save boolean preference
  User -> Export : export current map
  Export -> SvgExportText : fromPreferences(resources)
  SvgExportText -> ResourceController : read embed_fonts
  alt enabled
    SvgExportText -> SvgExportFonts : discover and validate replacement
    Export -> MapViewExportCapture : capture with export font resolution
    Export -> SVGExportGraphics2D : paint with SvgExportText
  else disabled
    Export -> Export : keep original fonts for layout
    Export -> SVGExportGraphics2D : paint without SvgExportText
  end
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.plugin.svg" {
    abstract class "ExportVectorGraphic" as Vector {
      {static} # SVG_EMBED_FONTS: String
      # createSVGGraphics2D(\nDimension size,\nSvgExportText text\n)\n: SVGGraphics2D
    }
    class "ExportVectorGraphic.SVGExportGraphics2D" as Graphics {
      + drawString(String text, float x, float y): void
      + drawString(\nAttributedCharacterIterator text,\nfloat x,\nfloat y\n)\n: void
      + drawGlyphVector(GlyphVector glyphs, float x, float y): void
    }
    class "SvgExportText" as Text {
      {static} ~ fromPreferences(\nResourceController resources\n)\n: SvgExportText
      ~ resolve(Font requested): Font
      ~ trackSelectableText(): void
      ~ addToManifest(JsonObject manifest): void
      ~ addToSvg(Element root): void
    }
    class "SvgReplacementFontProperty" as Replacement {
      {static} ~ register(OptionPanelBuilder options): void
    }
  }
  Vector *-- Graphics
  Graphics --> Text : writes embedded faces and shared glyph paths
  Replacement ..> Vector : anchors the control by the checkbox key
  @enduml
  ```

  - With embedding off, Batik 1.19 maps `Dialog` and `SansSerif` to
    `sans-serif`, `DialogInput` and `Monospaced` to `monospace`, and
    `Serif` to `serif`. The browser chooses the fonts and can differ
    from Java's composite font even on the same computer.
  - With embedding on, font discovery rejects Java logical families.
    `SvgExportText.resolve` can choose a replacement before layout.
    `SVGExportGraphics2D` already paints text for a face it cannot
    embed through `TextLayout`, shares the resulting glyph paths, and
    captures visible glyphs without outlines as PNG images. This does
    not require preserving a browser font reference for those glyphs.
  - The existing `SVGExportGraphics2D.drawGlyphVector` places each
    shared glyph using `<use>` with `x` and `y`. Batik 1.19 puts the
    `clip-path` on that element. The clip moves with the glyph in the
    browser. In the uploaded `Introduction to Quantum Mechanics.html`,
    Firefox 160.0 hit-tested the bottom of the first title glyph but not
    three higher points inside its outline and inside the intended clip.
    The two SVG exporters already share this drawing method. Batik can
    also put a drawing transform on the `<use>` itself when it differs
    from the enclosing group's transform.
  - `MapViewExportCapture` already supports capture with no font
    resolver and restores the view. Static SVG with embedding on uses
    its printing entry point at the current zoom. Dynamic SVG (HTML)
    captures the scoped live node view at zoom 1 and derives search
    text separately from the node artwork.
  - `OptionPanelBuilder` uses `preferences.xml` to put the checkbox
    after the PDF text-to-shapes control. `SvgReplacementFontProperty`
    uses `addCreator` to insert the replacement font control after
    the checkbox. Its asynchronous discovery is independent of export
    and does not depend on the checkbox.
  - `ApplicationPropertyStore` separates saved values from defaults;
    `ResourceController.isPropertySetByUser` and `removeUserProperty`
    can distinguish and remove an old saved preference. The AI plugin
    already migrates a preference when installing a mode extension.
    The SVG checkbox currently defaults to `true`. A separate route,
    **Save** and **Load** in Preferences, stores and loads values by
    the current control's exact property key. `OptionPanel.loadOptions`
    owns that lookup; `PropertyBean` has no file-load lookup method.
  - `SvgReplacementFontPropertyTest` exercises the rendered controls
    and real property storage. `SvgExportFontLayoutTest` captures both
    formats and verifies replacement layout, the legacy text output,
    image fallback, and destination preservation. `DynamicSvgBrowserTest`
    already verifies loaded fonts, selection and search in local files.
  - `README.md` links to external documentation and does not describe
    SVG font preferences. The bundled English user guide discusses
    HTML and Java Applet export but not SVG font preferences. There is
    no project glossary or separate living document list.
- **Analysis:**
  - Use one shared **SVG text output** setting because the three
    choices are mutually exclusive.
  - Apply the replacement font only in **Embed fonts** because an
    unembedded replacement may not be available to the browser and
    may change the proportions of the original composite font.
  - Keep the original composite font's glyphs when **Embed fonts**
    has **No replacement** so that the browser need not resolve a
    generic family to render that text.
  - Retain the saved checkbox behavior on upgrade so that existing
    profiles do not change font output without a new selection.
  - Also map the checkbox in older settings files loaded through
    Preferences so that loading a file saved with font embedding off
    does not leave **Embed fonts** selected instead.
  - Keep the clip in drawing coordinates because glyph placement must
    not clip text that is inside the intended clip. Move any drawing
    transform Batik puts on the `<use>` with the clip so both retain the
    original drawing coordinates.
- **Design:**

  ```plantuml
  @startuml
  actor User
  participant Activator
  participant SvgTextOutput
  participant ResourceController
  participant OptionPanel
  participant SvgTextOutputProperty
  Activator -> SvgTextOutput : migrate saved checkbox before registering exporters
  SvgTextOutput -> ResourceController : store the choice and remove the old key
  opt Load a settings file
    User -> OptionPanel : Load
    OptionPanel -> SvgTextOutputProperty : get the value from the file
    opt Only the checkbox is present
      SvgTextOutputProperty -> SvgTextOutput : map the old value
    end
    OptionPanel -> SvgTextOutputProperty : select the value if present
  end
  User -> OptionPanel : click OK
  OptionPanel -> ResourceController : store the chosen value
  @enduml
  ```

  ```plantuml
  @startuml
  actor User
  participant "ExportSvg / ExportDynamicSvg" as Export
  participant SvgExportText
  participant SvgTextOutput
  participant MapViewExportCapture
  participant SVGExportGraphics2D
  User -> Export : export current map
  Export -> SvgExportText : fromPreferences(resources)
  SvgExportText -> SvgTextOutput : read SVG text output
  alt Use installed fonts
    SvgExportText --> Export : no export text context
    Export -> SVGExportGraphics2D : keep existing text drawing and font references
  else Embed fonts
    SvgExportText --> Export : embedding context with font resolver
    Export -> MapViewExportCapture : capture with the font resolver before layout
    Export -> SVGExportGraphics2D : embed eligible text or draw glyph artwork
  else Convert text to shapes
    SvgExportText --> Export : artwork context without a font resolver
    Export -> MapViewExportCapture : capture with the original fonts and layout
    Export -> SVGExportGraphics2D : draw text with TextLayout
    SVGExportGraphics2D -> SVGExportGraphics2D : share glyph paths or\ninclude visible glyph images
  end
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane" {
    package "core.resources.components" {
      class "<plain>**±**</plain> OptionPanel" as Preferences
      abstract class "<plain>**±**</plain> PropertyBean" as Property {
        # <plain>**+**</plain> readValueFromPreferencesFile(Properties properties): String
      }
      class "<plain>**=**</plain> ComboProperty" as Combo
    }
    package "plugin.svg" {
      class "<plain>**±**</plain> Activator" as Activator
      enum "<plain>**+**</plain> SvgTextOutput" as Output {
        {field} <plain>**+**</plain> USE_INSTALLED_FONTS
        {field} <plain>**+**</plain> EMBED_FONTS
        {field} <plain>**+**</plain> CONVERT_TEXT_TO_SHAPES
        {static} ~ <plain>**+**</plain> PROPERTY: String
        {static} ~ <plain>**+**</plain> LEGACY_PROPERTY: String
        {static} ~ <plain>**+**</plain> fromPreferences(\nResourceController resources\n)\n: SvgTextOutput
        {static} ~ <plain>**+**</plain> fromLegacyValue(String value): SvgTextOutput
        {static} ~ <plain>**+**</plain> migratePreference(ResourceController resources): void
      }
      class "<plain>**+**</plain> SvgTextOutputProperty" as SvgProperty {
        {static} ~ <plain>**+**</plain> register(OptionPanelBuilder options): void
        # <plain>**+**</plain> readValueFromPreferencesFile(Properties properties): String
      }
      class "<plain>**±**</plain> SvgReplacementFontProperty" as Replacement {
        {static} ~ <plain>**±**</plain> register(\nOptionPanelBuilder options,\nCompletableFuture<List<String>> families\n)\n: void
      }
    }
  }
  Preferences --> Property : reads file values per control
  Combo --|> Property
  SvgProperty --|> Combo
  Replacement --|> Combo
  Activator --> Output : migrates saved profiles
  Activator --> SvgProperty : registers the SVG text output control
  SvgProperty --> Output : maps the old checkbox if needed
  Replacement ..> Output : anchors the control by PROPERTY
  @enduml
  ```

  - `OptionPanel` delegates the **Load** lookup to `PropertyBean`.
    The default implementation returns the value for the control's
    current key. Only the SVG text output control overrides it.
    Core does not know either SVG property key or the mapping.

  ```plantuml
  @startuml
  set separator none
  package "org.freeplane.plugin.svg" {
    class "<plain>**±**</plain> SvgExportText" as Text {
      {static} ~ <plain>**±**</plain> fromPreferences(\nResourceController resources\n)\n: SvgExportText
      ~ <plain>**+**</plain> embedsFonts(): boolean
      ~ <plain>**+**</plain> fontResolver(): UnaryOperator<Font>
      ~ <plain>**=**</plain> resolve(Font requested): Font
      ~ <plain>**=**</plain> trackSelectableText(): void
      ~ <plain>**=**</plain> addToManifest(JsonObject manifest): void
      ~ <plain>**=**</plain> addToSvg(Element root): void
    }
    abstract class "<plain>**±**</plain> ExportVectorGraphic" as Vector {
      {static} # <plain>**-**</plain> SVG_EMBED_FONTS: String
      # <plain>**=**</plain> createSVGGraphics2D(\nDimension size,\nSvgExportText text\n)\n: SVGGraphics2D
    }
    class "<plain>**±**</plain> ExportVectorGraphic.SVGExportGraphics2D" as Graphics {
      + <plain>**±**</plain> drawString(String text, float x, float y): void
      + <plain>**±**</plain> drawString(\nAttributedCharacterIterator text,\nfloat x,\nfloat y\n)\n: void
      + <plain>**±**</plain> drawGlyphVector(GlyphVector glyphs, float x, float y): void
    }
    class "<plain>**±**</plain> ExportSvg" as Svg
    class "<plain>**±**</plain> ExportDynamicSvg" as Dynamic
  }
  Svg --|> Vector
  Dynamic --|> Vector
  Vector *-- Graphics
  Graphics --> Text : shares glyph capture across child graphics
  Svg --> Text : obtains the resolver for printing
  Dynamic --> Text : obtains the resolver and tracks embedded text
  @enduml
  ```

  - Remove the checkbox from `preferences.xml`. In Mind Map mode,
    register a non-editable combo in the same location, immediately
    after `org.freeplane.plugin.svg.export.pdf.convert_text_to_shapes`.
    Keep **SVG replacement font** immediately below the combo, with
    its existing editability, saved value, and asynchronous behavior.
    The choice applies to the next export after clicking **OK** in
    Preferences. **Cancel** discards the change. Reset restores the
    current default, **Embed fonts**. The setting only affects the two
    SVG exporters.
  - Persist the enum names as the combo's values under
    `org.freeplane.plugin.svg.export.svg.text_output`, with the order
    shown in the class diagram. Set the default to `EMBED_FONTS` in
    `freeplane.properties`. An unrecognized value uses
    `USE_INSTALLED_FONTS`, the first combo option, so exporting cannot
    unexpectedly embed font files. Use these keys in
    `Resources_en.properties`:
    - `OptionPanel.org.freeplane.plugin.svg.export.svg.text_output`:
      `SVG text output`.
    - `OptionPanel.svg_text_use_installed_fonts`: `Use installed fonts`.
    - `OptionPanel.svg_text_embed_fonts`: `Embed fonts`.
    - `OptionPanel.svg_text_convert_text_to_shapes`: `Convert text to shapes`.
  - Remove the old checkbox key from defaults and translations. Read
    `org.freeplane.plugin.svg.export.svg.embed_fonts` only during
    profile migration or when loading a settings file. At SVG
    extension installation in either Mind Map or Code Explorer, use
    that mode controller's `ResourceController`.
    If the old key is explicitly saved and the new key is not, map
    the old value as the previous checkbox did (`true`, ignoring
    case, is **Embed fonts**; otherwise **Use installed fonts**). An
    explicitly saved new value takes precedence. Remove the old user
    value after migration; normal application saves persist the
    result. Do not write a new user value when neither key is saved,
    force a preferences-file write on startup, or consult the old
    key during export. Repeated installation does not change the result.
  - **Load** prefers the new key if the file contains both keys. If
    only the old key is present, apply the same mapping as for profile
    migration. If neither is present, retain the current selection.
    Loading changes the pending selection, not the saved profile;
    **OK** commits it and **Cancel** does not. **Save** writes only the
    new key for this setting, without modifying the file that was
    loaded unless the user chooses it as the destination. All other
    controls keep the same exact-key lookup and behavior.
  - Only **Embed fonts** discovers faces or validates the replacement
    during export. It retains original-face eligibility, replacement
    selection before layout, glyph fallback and Dynamic SVG (HTML)
    subsetting. **Use installed fonts** passes the existing null
    `SvgExportText` and keeps the current Batik SVG output.
  - In **Convert text to shapes**, keep `SvgExportText` only for
    sharing paths and writing glyph definitions. It has no font
    catalog, does not read the replacement preference and has no
    font resolver. Use the existing preserved-state printing entry
    point for static SVG and the existing scoped capture entry point
    for Dynamic SVG (HTML), both with no font resolver. Do not change
    export selection or the map's font settings.
  - For this choice only, pass nonempty plain or attributed draw
    strings to `TextLayout.draw` on the current graphics, using the
    original font or original attributes and current font render
    context. This keeps layout, paint and placement and sends
    glyphs through the existing `drawGlyphVector` path even for
    drawings requesting shapes. Keep glyphs already supplied as
    glyph vectors, reuse path definitions at their painted positions,
    and retain the PNG fallback and failure behavior for visible
    glyphs without outlines. Do not add a path or image for invisible
    glyphs. Do not rewrite existing images or artwork.
  - In `SVGExportGraphics2D.drawGlyphVector`, let Batik add and style
    each glyph's `<use>`. When that element has a clip, move its
    `clip-path` and any `transform` on it to a `<g>` that wraps the
    element in the same drawing order. Leave `x`, `y`, and the other
    styles on the `<use>` so glyph placement and per-glyph opacity do
    not change. Leave unclipped glyphs and the PNG fallback unchanged.
    Do this while building the SVG, not by rewriting the exported file.
  - Static SVG writes shared glyph definitions but no `@font-face`
    rules in **Convert text to shapes**. Dynamic SVG (HTML) keeps the
    existing `glyphPaths` array and an empty `fontFaces` array. Node
    search metadata remains scoped and separate from the painted text.
    Do not add selectable SVG text to the artwork to support search,
    change the manifest schema, or change the viewer.
  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **=** `org.freeplane.core.resources.components.OptionPanelTest`
      - **=** `loadedValueCancelsPendingRemoval`: retain the exact-key
        load behavior for an existing control with a pending reset.
    - **±** `org.freeplane.plugin.svg.SvgReplacementFontPropertyTest`
      - **+** `loadsSvgTextOutputFromSettingsFiles`:
        Send a settings file through the same loader as **Load**.
        Check old `true`, old `false`, both keys present, current key
        alone, and neither key. Assert the combo selection, that the
        profile is unchanged before **OK**, and that applying the
        change persists it without retaining the old key. Check that
        settings saved from the panel use only the current key.
      - **+** `migratesTheSavedEmbeddingChoiceBeforeOpeningPreferences`:
        Load profiles with checked, unchecked, or no saved checkbox;
        install the SVG extension and check the rendered combo and
        stored settings after save and reopen. Repeat installation to
        verify the old key is removed and a new profile uses the
        default without requiring a saved value.
      - **+** `keepsTheSavedSvgTextOutputWhenTheOldCheckboxIsPresent`:
        Load both keys, install the extension and save again. The
        new choice wins and the old key is removed.
      - **+** `savesEachSvgTextOutputWithoutChangingTheReplacement`:
        Select each choice in the registered combo, apply it through
        the existing Preferences save path, and reopen. Check the
        displayed choice and stored value, the unchanged replacement
        control and saved font, and reset to **Embed fonts**.
      - **+** `usesInstalledFontsForAnUnknownSvgTextOutput`: an unknown
        saved value selects the first combo item and both exporters
        emit text without discovering or embedding fonts.
      - **±** `savesOneReplacementFontForBothSvgFormats`: use the new
        preference fixture and control anchor; retain save and clear.
      - **±** `preservesUnavailableReplacementWhenPreferencesAreSavedUnchanged`:
        use the new preference fixture; retain the saved-value check.
      - **±** `opensPreferencesWhileReplacementFontsAreBeingDiscovered`:
        use the new preference fixture and control anchor; retain the
        nonblocking discovery and selection checks.
      - **±** `keepsTheSavedReplacementWhenDiscoveryFails`: use the
        new preference fixture and control anchor; retain the
        saved-value check on discovery failure.
    - **±** `org.freeplane.plugin.svg.ExportVectorGraphicTest`
      - **+** `convertsPlainAndAttributedTextToSharedGlyphPaths`: paint
        plain and attributed text, including right-to-left text,
        through root and child graphics in **Convert text to shapes**.
        Compare glyph placements and outlines with the original Java
        layout; repeated glyph outlines share a definition. Verify
        text/background paint and clipping, no text or font definitions,
        and no added artwork for spaces.
      - **±** `retainsExistingVectorTextAndShapeBehavior`: remove the
        retired checkbox from setup; keep existing forced-shape, SVG
        installed-font and PDF font and shape assertions.
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **+** `exportsOriginalTextAsShapesWithoutDiscoveringFonts`:
        Export both formats with eligible and logical fonts, wrapped
        HTML, and a saved but unavailable replacement. Verify no
        font discovery, font files or text in the exported artwork.
        Compare original glyph placement, line breaks and node or
        print bounds with capture using the original fonts. Check
        restored view layout and zoom after export.
      - **±** `keepsExistingExportsWhenFontEmbeddingIsDisabled`:
        exercise **Use installed fonts** and check that both formats
        retain selectable text and the CSS generic families for serif,
        sans-serif and monospace. Keep the no-discovery, no-replacement
        and no-font-data assertions.
      - **±** `exportsVisibleGlyphsWithoutOutlinesAsEmbeddedImages`:
        verify image placement in **Embed fonts** and **Convert text
        to shapes** with a real outline-free glyph where available.
      - **±** `leavesDestinationUnchangedWhenAGlyphImageCannotBeEncoded`:
        retain the error and destination checks for that glyph in
        both **Embed fonts** and **Convert text to shapes**.
      - **±** `wrapsMixedFontHtmlUsingTheReplacementBeforeCapture`:
        retain the replacement layout and inline face checks with
        the three-choice preference in place of the checkbox.
      - **±** `leavesDestinationUnchangedWhenTheReplacementIsUnavailable`:
        retain the error and destination checks in **Embed fonts**.
      - **±** `laysOutAttributeTablesWithTheExportFonts`: retain table
        layout and paint checks with the new preference.
      - **±** `usesTheReplacementInAttributeTablesCreatedDuringUnfolding`:
        retain replacement checks for temporary views in **Embed fonts**.
      - **±** `measuresTagsWithTheExportFont`: retain tag placement
        checks with the new preference.
      - **±** `measuresStaticSvgConnectorLabelsWithTheExportFont`:
        retain the connector label measurement check with the new
        preference.
      - **±** `preservesPositionedGlyphsFromRightToLeftHtml`: retain
        positioned glyphs with **Use installed fonts** and **Embed
        fonts**.
      - **±** `restoresOriginalFontsAndLayoutAfterExport`: retain
        restoration after success and failure in **Embed fonts**.
    - **±** `org.freeplane.plugin.svg.ExportDynamicSvgTest`
      - **±** `registersHtmlExportWithoutReplacingExistingExports`:
        verify both SVG controls are registered in their new order;
        retain all existing export registrations.
      - **±** `registersCodeExplorerExportsWithoutItsOwnPreferencesPanel`:
        supply the mode's resource controller for profile migration
        without requiring a Preferences builder.
      - **±** `sharesPathsForLogicalFontsWithoutExportingExcludedContent`:
        retain the **Embed fonts** case with **No replacement** and
        verify the same scope limits in **Convert text to shapes**.
    - **±** `org.freeplane.plugin.svg.DynamicSvgBrowserTest`
      - **+** `findsNodesWhenArtworkTextIsDrawnAsShapes`: open the local
        export with originally embeddable text in **Convert text to
        shapes**. Search for that text with the viewer's node search;
        verify it reveals the folded node and the node has shared
        glyph paths but no SVG text or embedded font faces.
      - **+** `clipsSharedGlyphsInDrawingCoordinates`: open unmodified
        local static SVG and Dynamic SVG (HTML) exports with a glyph
        positioned across the clip boundary with a drawing transform on
        its `<use>` before the fix. Check that the browser hit-tests the
        glyph inside the intended clip but not outside it, at points
        inside its outline. Exercise **Convert text to shapes**
        and the logical-font glyph fallback in **Embed fonts**. Require
        this test to reproduce the failure before changing the renderer.
      - **±** `rendersEmbeddedFontsAndSharedPathsInLocalExports`:
        use the new saved preference and retain checks for the loaded
        font, text selection, glyph widths, and no pan during selection
        in both formats.
      - **=** `keepsTextAlignedWithNodesInTheSmallerExport`: verify
        unchanged font subsetting, text selection and geometry in
        **Embed fonts**.
  - **Automated checks:**
    - `check_translation`: the four SVG text output labels and removal
      of the obsolete checkbox label leave valid translation files.
- **Implementation notes:**
  - **Tradeoffs:**
    - Profile migration uses the writable properties view when the
      migrated value equals the current default. `setProperty` skips
      such writes; using it alone would turn an explicitly saved
      checkbox choice into an implicit default.
    - Each clipped glyph gets its own group. This preserves the paint
      order when glyph paths and PNG glyphs are interleaved and leaves
      opacity on each glyph rather than applying it to a group of
      glyphs. Unclipped glyphs get no additional markup.

## Subtask: Embed fonts or share glyph outlines in exported PDF

- **Status:** backlog
- **Scope:** Apply the same per-face embedding and replacement rule as
  the SVG exports to map text PDF already paints. "Convert texts to
  shapes in exported PDF" still overrides that rule. In either mode,
  share glyph outlines in the final PDF where doing so makes the same
  artwork smaller. Extend the existing replacement font preference to
  PDF; do not change SVG artwork or other export formats.
- **Motivation:** Preserve the fonts and layout of the exported map,
  retaining selectable text where PDF can use the chosen face and
  avoiding duplicate outlines when PDF cannot preserve text as text.
- **Scenario:** A map uses an embeddable face and a Java composite font.
  With "Convert texts to shapes in exported PDF" off, PDF embeds the
  eligible face and keeps its text selectable. For the composite font,
  PDF lays out the text with the saved replacement font if one is
  selected; otherwise it preserves Swing's glyph outlines. Text that
  Swing already drew as positioned glyphs stays outlined. If a selected
  face cannot display a run, PDF preserves the glyphs Swing painted
  instead of substituting a different font after layout. With the
  option on, PDF outlines all map text using the original layout,
  regardless of the replacement font setting. Either mode keeps the
  positions, colors and clipping of outlined glyphs. Selectable text
  uses the selected embedded face and fits the layout Swing produced.
  Share repeated outlines only when the resulting PDF is smaller than
  the same PDF with copied paths.
- **Glossary:**
  - **Replacement font:** The saved family defined in the SVG subtask.
    - The same family applies to both SVG exports when embedding is
      enabled and to PDF when text is not forced to shapes.
  - **Form XObject:** A shared term from ISO 32000 (PDF) for a reusable
    drawing in a PDF.
    - In this subtask, one Form XObject stores one glyph outline; each
      placement references it with that placement's graphics state.

  ```mermaid
  flowchart LR
    subgraph pdf[PDF]
      replacement[Replacement font] -->|used before layout of affected| text[Map text]
      placement[Glyph placement] -->|references| form[Reusable drawing]
      form -->|stores| glyph[Glyph outline]
    end
  ```

- **Constraints:** Preserve the current PDF export scope, page sizing,
  links and other non-text artwork. Do not change the saved map, its
  fonts, the editor layout, or the saved replacement value. Do not add
  another preference or font discovery path. Do not use production
  reflection or treat technical embeddability as redistribution
  permission. Keep PDF-specific code in `freeplane_plugin_svg`.
- **Briefing:** `ExportPdf` captures the current map view with Batik and
  writes PDF with FOP. Reuse the view-scoped font resolver, face
  discovery, replacement selection and positioned glyph capture from
  the SVG subtask. PDF needs its own font configuration and output
  verification; SVG `@font-face` rules do not configure FOP.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package "Freeplane PDF export" {
    package org {
      package freeplane.plugin.svg {
        abstract class ExportVectorGraphic {
          # createSVGGraphics2D(MapView view): SVGGraphics2D
        }
        class ExportPdf {
          + export(List<NodeModel> branches, File chosenFile): void
          # createGeneratorContext(\nDocument domFactory\n)\n: SVGGeneratorContext
        }
      }
      package apache.fop.svg {
        class PDFTranscoder {
          + createBridgeContext(String svgVersion): BridgeContext
        }
        class PDFGraphics2D {
          + getBuffer(): StringBuffer
          + fill(Shape shape): void
        }
      }
    }
  }
  ExportVectorGraphic <|-- ExportPdf
  ExportPdf ..> PDFTranscoder : transcodes the intermediate SVG
  PDFTranscoder ..> PDFGraphics2D : paints the SVG
  @enduml
  ```

  - The existing PDF flow is shown in the glyph outline experiment's
    Research. `ExportPdf` generates legacy Batik SVG fonts and turns
    FOP automatic font discovery off when shapes are enabled. When
    shapes are disabled, it configures FOP font auto-detection.
  - FOP 2.11 accepts explicit `embed-url`, `embedding-mode` and
    `font-triplet` entries through `PDFTranscoder.configure`. The bundled
    `DefaultConfiguration` does not expose attribute setters; the
    public `DefaultConfigurationBuilder` can read generated XML. The
    exact alias-to-face mapping is inspectable through `FontInfo` and
    `LazyFont`. This verifies API availability, not successful embedding
    or placement for the planned PDF capture. FOP 2.11's
    `PDFFactory.makeFontFile()` can log an embedding I/O failure and
    return no font stream. The repository contains the licensed
    Gentium TrueType fixture but no OpenType/CFF fixture.
  - Batik 1.19 exposes `SVGUseElementBridge.buildCompositeGraphicsNode`,
    which accepts a supplied `CompositeGraphicsNode`. FOP 2.11 exposes
    the content buffer through `PDFGraphics2D.getBuffer()`. These are
    available in the bundled classes; marking operations at this point
    and then parsing them with PDFBox has not yet been tested end to
    end. FOP constructs its own `PDFDocumentGraphics2D` inside
    `PDFTranscoder.transcode`, not through a graphics factory hook.
  - In the experiment, FOP expanded SVG references into copied PDF
    drawing commands. Postprocessing those commands into reusable
    drawings preserved the expanded drawing commands and matched
    rendered pixels for the checked outlined pair. The experiment did
    not prove the proposed export integration or cover all map content.

    | Map | Current PDF, shapes off | Copied paths | Shared paths |
    | --- | ---: | ---: | ---: |
    | Small | 1,962 B | 15,480 B | 15,520 B |
    | Repeated glyphs | 10,213 B | 130,258 B | 85,263 B |
    | More distinct glyphs | 17,375 B | 752,610 B | 132,628 B |

    The shapes-off baseline used Helvetica and Times-Roman without
    embedded font files. The last two columns compare the same outlines
    and placements; they do not compare against the existing PDF
    export with shapes on or against PDF with embedded fonts.
  - `ExportVectorGraphicTest.retainsExistingVectorTextAndShapeBehavior`
    checks the existing Batik text/shape behavior, not the final PDF.
    `sharesGlyphPathsWithoutChangingPlacements` checks intermediate
    SVG definitions and placements, not FOP's output streams. Map
    painting does not create SVG anchors for node hyperlinks;
    preserving PDF annotations does not mean adding clickable links
    where the existing PDF export has none.
  - `freeplane_plugin_svg/build.gradle` packages FOP 2.11, FontBox 3.0.3,
    and PDFBox IO 3.0.3, but not PDFBox itself. The repository has no
    project glossary or document list. `README.md` links to the
    external user documentation and has no PDF export instructions.
    The bundled export help has no instructions for this preference.
- **Analysis:**
  - Apply the SVG per-face rule with shapes off so PDF preserves
    eligible text and uses outlines rather than unverified font
    substitutions. Shapes on is an override, not an embedding policy:
    it keeps the original layout and outlines all text. Sharing only
    with shapes on would leave composite and non-embeddable fonts in
    shapes-off PDF to independent FOP font detection.
  - Share the saved replacement family rather than add a PDF-only
    preference so the two formats do not silently choose different
    replacements. Keep the saved key and change the visible label so
    its PDF effect is explicit.
  - Keep eligibility per face. Check only the actual selectable run
    in PDF at paint time, and outline a run whose selected face cannot
    display it. Unlike a browser viewing SVG, PDF has no fallback that
    can preserve the already laid out glyphs without writing them.
    Do not use another replacement after layout or convert eligible
    text to outlines merely because another run is outlined.
  - Configure FOP with the selected face rather than rely on automatic
    font detection, which need not pick the same file as Swing. Use
    the SVG acceptance rule for selectable text: the selected face is
    embedded, the text is selectable, and it fits Swing's layout.
    Individual glyph positions do not have to match Swing exactly.
    Verify this before implementing sharing.
  - Postprocess the FOP output using PDFBox so FOP still handles text
    encoding, page sizing, graphics state and links. Intermediate SVG
    references alone do not survive FOP. Writing forms directly through
    FOP would avoid a postprocessing pass, but the current transcoder
    has no graphics factory hook. Scanning all PDF paths would not
    identify which paths came from glyphs.
  - Publish shared paths only when the complete file is smaller than
    the same export with copied paths because sharing made the small
    prototype larger. Do not compare size across exports with different
    text representations to decide whether to share.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package "PDF print capture" {
    package org.freeplane.plugin.svg {
        abstract class "<plain>**±**</plain> ExportVectorGraphic" as Vector {
          # <plain>**=**</plain> createSVGGraphics2D(MapView view): SVGGraphics2D
          # <plain>**±**</plain> createSVGGraphics2D(\nDimension size,\nSvgExportText text\n)\n: SVGGraphics2D
          # <plain>**+**</plain> createSVGGraphics2D(\nDimension size,\nSvgExportText text,\nSvgGlyphPaths glyphPaths\n)\n: SVGGraphics2D
        }
        class "<plain>**±**</plain> ExportPdf" as Export {
          + <plain>**±**</plain> export(List<NodeModel> branches, File chosenFile): void
          # <plain>**-**</plain> createGeneratorContext(\nDocument domFactory\n)\n: SVGGeneratorContext
        }
        class "<plain>**±**</plain> SvgExportText" as Text {
          {static} ~ <plain>**+**</plain> forPdf(ResourceController resources): SvgExportText
          ~ <plain>**+**</plain> canExportAsText(Font font, String text): boolean
          ~ <plain>**=**</plain> resolve(Font requested): Font
          ~ <plain>**=**</plain> fontFaces(): Map<String, Face>
          ~ <plain>**±**</plain> addToSvg(Element root): void
        }
        class "<plain>**±**</plain> SvgGlyphPaths" as Paths {
          ~ <plain>**+**</plain> addDefinitionsToSvg(Element root): void
        }
    }
  }
  Vector <|-- Export
  Export ..> Text : resolves faces before layout
  Vector ..> Paths : records positioned glyphs
  Text --> Paths : writes definitions
  @enduml
  ```

  - With shapes off, `SvgExportText.forPdf` reads the saved replacement
    family independently of "Embed fonts into SVG". The SVG and PDF
    captures share font selection and glyph capture. The PDF capture
    checks the actual resolved text run with `Font.canDisplayUpTo`
    before emitting selectable text. Preserve the Swing glyph shapes
    for runs that do not pass, including Swing's missing glyph if that
    is what Swing paints. For bidirectional or shaped text keep the
    glyph positions Swing supplies; do not reconstruct text from its
    glyph IDs. With shapes on, pass a glyph registry without
    `SvgExportText` and convert plain and attributed text through
    Swing `TextLayout`. No PDF branch writes SVG fonts or `@font-face`
    rules. The existing SVG capture rules do not change.

  ```plantuml
  @startuml
  set separator none
  package "PDF output" {
    package org {
      package freeplane.plugin.svg {
        class "<plain>**±**</plain> ExportPdf" as Export
        class "<plain>**+**</plain> PdfExportFonts" as Fonts {
          ~ <plain>**+**</plain> PdfExportFonts(Map<String, Face> faces, Path directory)
          ~ <plain>**+**</plain> configuration(): Configuration
          ~ <plain>**+**</plain> verifyBindings(FontInfo fontInfo): void
          ~ <plain>**+**</plain> verifyEmbeddedFaces(Path pdf): void
        }
        class "<plain>**+**</plain> PdfGlyphTranscoder" as Transcoder {
          ~ <plain>**+**</plain> PdfGlyphTranscoder(\nSet<String> glyphIds,\nPdfExportFonts fonts\n)
          + <plain>**+**</plain> createBridgeContext(String svgVersion): BridgeContext
        }
        class "<plain>**+**</plain> PdfGlyphUseBridge" as UseBridge {
          ~ <plain>**+**</plain> PdfGlyphUseBridge(Set<String> glyphIds)
          + <plain>**+**</plain> getInstance(): Bridge
          + <plain>**+**</plain> buildCompositeGraphicsNode(\nBridgeContext context,\nElement element,\nCompositeGraphicsNode node\n)\n: CompositeGraphicsNode
        }
        class "<plain>**+**</plain> PdfGlyphForms" as Forms {
          {static} ~ <plain>**+**</plain> writeSmallerPdf(Path fopPdf, Path destination): void
        }
      }
      package apache {
        package batik.bridge {
          class "<plain>**=**</plain> SVGUseElementBridge" as BatikBridge
        }
        package fop.svg {
          class "<plain>**=**</plain> PDFTranscoder" as FopTranscoder
        }
        package pdfbox.pdmodel {
          class "<plain>**=**</plain> PDDocument" as PdfDocument
        }
      }
    }
  }
  Export ..> Transcoder : transcodes text and outlines
  Export ..> Forms : publishes PDF
  Export ..> Fonts : checks completed PDF font resources
  FopTranscoder <|-- Transcoder
  Transcoder --> Fonts : checks exact font bindings
  Transcoder ..> UseBridge : marks glyph paths
  BatikBridge <|-- UseBridge
  Forms ..> PdfDocument : reads and writes PDF
  @enduml
  ```

  ```plantuml
  @startuml
  participant ExportPdf
  participant MapViewExportCapture
  participant SvgExportText
  participant PdfGlyphTranscoder
  participant PdfExportFonts
  participant PdfGlyphUseBridge
  participant PdfGlyphForms
  alt Convert texts to shapes in exported PDF is off
    ExportPdf -> SvgExportText : create font resolver
    ExportPdf -> MapViewExportCapture : capture printing with font resolver
    MapViewExportCapture -> SvgExportText : resolve faces before layout
    MapViewExportCapture --> ExportPdf : selectable text and glyph outlines
  else Convert texts to shapes in exported PDF is on
    ExportPdf -> MapViewExportCapture : capture printing without font resolver
    MapViewExportCapture --> ExportPdf : glyph outlines using original fonts
  end
  ExportPdf -> PdfGlyphTranscoder : transcode after restoring the view
  opt selectable text uses embedded faces
    PdfGlyphTranscoder -> PdfExportFonts : configure and check exact faces
  end
  PdfGlyphTranscoder -> PdfGlyphUseBridge : mark generated glyph placements
  PdfGlyphTranscoder --> ExportPdf : completed temporary PDF
  opt selectable text uses embedded faces
    ExportPdf -> PdfExportFonts : check embedded font programs before publication
  end
  alt no glyph placements to mark
    ExportPdf -> ExportPdf : publish FOP output unchanged
  else glyph placements to compare
    ExportPdf -> PdfGlyphForms : compare completed PDFs
    alt shared glyph paths reduce the final file size
      PdfGlyphForms --> ExportPdf : publish PDF with shared glyph paths
    else copied paths are smaller or equal
      PdfGlyphForms --> ExportPdf : publish PDF with copied paths
    end
  end
  @enduml
  ```

  - Keep `org.freeplane.plugin.svg.export.svg.replacement_font` and its
    empty default. Change the label to "Replacement font for SVG and
    PDF" and update the existing `svg_replacement_font_unavailable`
    message to use that label. A saved unavailable replacement stops
    shapes-off PDF before capture and leaves the preference and
    destination unchanged. Shapes-on PDF ignores the replacement,
    including an unavailable saved value. The existing "Embed fonts
    into SVG" setting still applies only to SVG.
  - Snapshot the PDF shapes preference and relevant replacement at
    export start. Run both capture modes on the Swing event dispatch
    thread with `capturePrinting(...)`, preserving the current print
    bounds translation, scale and maximum page dimensions. Keep PDF
    transcode, verification and file writing off that thread. Skip
    invisible empty glyphs using the existing `SvgGlyphPaths` check.
    If a visible glyph has no outline, report
    `pdf_glyph_has_no_outline` with the font and glyph number and do
    not replace the destination.
  - For shapes-off PDF, register only faces used in selectable text.
    `PdfExportFonts` writes the same immutable bytes used to load each
    face into an export-private directory, then generates FOP
    `<font embed-url="…">` and `<font-triplet>` entries via
    `DefaultConfigurationBuilder`. Use full embedding to avoid reusing
    a subset of a font that forbids subsetting. Use one generated alias
    per exact face. Use `normal` style and weight `400` for each alias
    in both the intermediate PDF SVG and FOP configuration; the
    loaded file, not simulated style, determines the glyph shapes.
    Do not reread the original font path or enable FOP font
    auto-detection. Check each exact alias in `FontInfo` and load the
    configured font, verifying its source and PostScript identity.
    Before publishing, use PDFBox to inspect the completed FOP PDF's
    font resources and confirm that the expected faces have embedded
    font programs. This check detects a missing embedded face; it
    does not prove which face FOP used for each run. Report
    `pdf_font_embedding_failed` with the expected face if FOP cannot
    load, match or embed it, and leave the destination unchanged.
    Set `KEY_STROKE_TEXT` in shapes-on PDF for any text FOP still
    receives from SVG artwork; PDF map text in that mode is drawn as
    outlines before FOP sees it.
  - At the first checkpoint, test the completed FOP PDF before
    implementing outline sharing. Read the font actually used by each
    tested selectable text run and check it against the expected
    embedded original or replacement face. Check text extraction and
    test that the rendered text stays on the same lines without new
    clipping or overlap. These are acceptance tests, not checks run
    on every export. For a missing glyph and a Swing-positioned run,
    compare the outlines and placements against Swing. Use licensed
    standalone TrueType and OpenType/CFF faces; the latter requires an
    approved fixture. Stop at this checkpoint if FOP fails these
    checks. Then test the output after sharing: it must preserve
    FOP's embedded font resources, text encoding and text positions.
  - Register the SVG use bridge after FOP registers its standard PDF
    bridges. Only mark painting of local `<use>` elements referring to
    IDs from this export's glyph registry. Mark each such paint in the
    FOP PDF content buffer with a balanced `BMC` / `EMC` pair whose tag
    identifies the glyph. Non-glyph SVG references and artwork use
    ordinary FOP painting. No markers remain in the output.
  - Parse only the PDF generated by this export using PDFBox content
    stream tokens; do not scan raw PDF bytes or process arbitrary
    user-supplied PDFs. Within a marked placement, share only a complete
    single filled path with an empty current path at entry and exact
    matching path operands and fill rule in local coordinates. Leave
    clipping, transforms, paint, and graphics state operators in the
    page stream. Do not share unsupported paint, nonmatching paths,
    or ambiguous groups. Leave singleton paths inline. Use one
    non-transparency-group Form XObject for each shared path, with a
    bounding box containing the outline and without color, clipping,
    placement, or opacity operators. Register it as a page resource
    and replace the eligible path and its fill with `Do` at each
    placement. Keep all other drawing commands, annotations, resources,
    and page boxes unchanged in meaning.
  - Compare the completed PDF with sharing against a marker-free PDF
    with copied paths from the same FOP output, using identical PDFBox
    save and compression settings. Publish the copied-path PDF on a
    tie or when no paths qualify. If there are no glyph placements to
    mark, publish the FOP output without rewriting it. Report each
    mode's size against its own copied-path variant and against the
    previous export of the same small, repeated-glyph and varied-glyph
    maps. Keep intermediate files on disk, reuse the single FOP
    transcode, and clean up after either outcome. Publish the selected
    complete PDF by atomic replacement in the destination directory. Report capture, transcode, rewrite or publish
    failure through the existing export error path and leave any prior
    destination intact; do not silently revert to a different renderer.
  - Package `org.apache.pdfbox:pdfbox:3.0.3` in the SVG plugin with the
    already explicit FontBox and PDFBox IO dependencies, subject to
    dependency approval and the Java 8 and OSGi packaging checks.
  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `org.freeplane.plugin.svg.ExportPdfTest`
      - **+** `embedsTheOriginalFaceAndKeepsTextSelectable`: export
        supported standalone TrueType and OpenType faces with shapes
        off. Use distinct text in regular and styled faces in the
        same PDF. Match each extracted run to the embedded font
        program it actually uses and verify its layout and print size.
        Turning SVG embedding off does not disable PDF embedding.
      - **+** `laysOutTheReplacementBeforeWritingSelectableText`:
        export text in a composite or non-embeddable font with a saved
        replacement and shapes off. Verify the line breaks and that
        the text fits the layout with the replacement without clipping
        or overlap, including HTML with explicit fonts. Check the
        extracted text uses the embedded replacement face, not merely
        that the face appears in the PDF's font resources.
      - **+** `outlinesIneligibleFontsWhenNoReplacementIsSelected`:
        with shapes off, composite and non-embeddable fonts retain the
        shapes and positions Swing painted. Eligible text beside them
        remains selectable and uses its original face.
      - **+** `outlinesARunThatTheSelectedFaceCannotDisplay`: exercise
        an eligible original face and a replacement face with missing
        glyphs. Verify the affected run keeps Swing's outlines rather
        than silently substituting an FOP font or changing line breaks.
        Another run in the same PDF using the face stays selectable.
      - **+** `outlinesAllTextWhenShapesAreEnabled`: even with eligible
        original faces and a saved replacement, PDF retains the
        original layout, emits no selectable map text, and embeds no
        font for map text. An unavailable saved replacement does not
        prevent this export.
      - **+** `rejectsUnavailableReplacementWhenShapesAreDisabled`:
        report the family and how to change or clear it, retain the
        saved value, and leave the destination untouched.
      - **+** `rejectsAnUnusableFopFontBinding`: if an alias cannot
        load the exact selected face in FOP, report which face failed
        and leave the destination untouched instead of substituting.
      - **+** `rejectsAnUnembeddedFaceAfterFopAcceptsItsBinding`:
        verify a missing embedded font program is detected in the
        completed PDF even when the font binding succeeds. Report the
        expected face and leave the destination untouched.
      - **+** `sharesRepeatedGlyphOutlinesInTheExportedPdf`: export
        repeated outlined glyphs in both modes. Verify from the actual
        page resources and `Do` operations that placements reference
        one Form XObject per shared outline. In shapes-off PDF also
        verify expected selectable text, embedded font programs, and
        text positions before and after sharing. Confirm no private
        markers remain and the selected PDF is smaller than its
        copied-path variant.
      - **+** `preservesOutlinedMapArtwork`: compare the rendered PDF
        with its copied-path PDF and check the outlined glyph geometry
        against Swing. Include right-to-left HTML, attributes, tags,
        connector labels, different positions and colors, clipped text,
        and non-text artwork. Check the current root and filter
        and confirm excluded text contributes no outlines.
      - **+** `keepsTheViewAndDestinationWhenPdfExportFails`: induce
        capture and write failures and verify the displayed map state,
        saved settings, and pre-existing destination remain unchanged;
        no temporary files are left. Verify view restoration also
        after successful capture.
      - **+** `reportsVisibleGlyphsWithoutAnOutline`: use a font known
        to paint a glyph without an outline; verify the font and glyph
        are reported and the destination is preserved. A runtime with
        no such font does not verify this case.
    - **+** `org.freeplane.plugin.svg.PdfGlyphFormsTest`
      - **+** `keepsCopiedPathsWhenSharingDoesNotSaveSpace`: use an
        actual small PDF whose Form XObject overhead exceeds the
        savings. The selected PDF retains inline paths without markers.
      - **+** `doesNotShareUnmarkedOrUnsupportedPaths`: identical
        unmarked artwork, singleton paths, nonmatching fill rules and
        marked placements with unsupported paint remain inline. Check
        that inherited paint, clipping and transform commands remain
        unchanged and that rendered pixels match the copied-path PDF.
      - **+** `keepsPageBoxesAndLinkAnnotations`: sharing preserves
        the page boxes and link annotations already in the PDF.
    - **±** `org.freeplane.plugin.svg.SvgReplacementFontPropertyTest`
      - **+** `usesOneSavedReplacementForSvgAndPdf`: select and clear
        the preference through the existing control. Verify the
        persisted key is unchanged and the same saved family is
        applied to SVG and shapes-off PDF. The label names both
        formats and no separate PDF replacement control appears.
    - **±** `org.freeplane.plugin.svg.ExportVectorGraphicTest`
      - **±** `retainsExistingVectorTextAndShapeBehavior`: retain the
        existing intermediate SVG behavior checks except for the
        obsolete expectation that shapes-on PDF uses Batik SVG fonts.
        `sharesRepeatedGlyphOutlinesInTheExportedPdf` verifies the new
        PDF behavior at the final file boundary.
      - **=** `sharesGlyphPathsWithoutChangingPlacements`: SVG still
        shares outlines without changing their placements.
