# Task: Embed fonts or share glyph outlines in exported PDF

- **Task Identifier:** 2026-11-28-pdf-export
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
  - **Replacement font:** The family saved by **SVG replacement font**.
    - The same family applies to both SVG exports in **Embed fonts**
      and to PDF when text is not forced to shapes.
  - **Form XObject:** A shared term from ISO 32000 (PDF) for a reusable
    drawing in a PDF.
    - In this task, one Form XObject stores one glyph outline; each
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
  writes PDF with FOP. Reuse the SVG exports' view-scoped font
  resolver, face discovery, replacement selection and positioned
  glyph capture. PDF needs its own font configuration and output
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

  - The existing PDF flow is shown in the Research for Measure the
    effect of reusing glyph outlines in exports, under Add dynamic SVG
    export. `ExportPdf` generates legacy Batik SVG fonts and turns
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
    family independently of **SVG text output**. The SVG and PDF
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
    including an unavailable saved value. **SVG text output** still
    applies only to SVG.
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
        Selecting **Use installed fonts** in **SVG text output** does
        not disable PDF embedding.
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
