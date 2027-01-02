# Task: Share glyph outlines in exported PDF

- **Task Identifier:** 2026-11-28-pdf-export
- **Scope:** After Discover user fonts and embed map text in PDF, reduce
  the size of exported PDFs by reusing repeated glyph outlines. Cover
  both settings of **Convert texts to shapes in exported PDF**. Keep the
  existing choice of selectable text, fonts and outlines in each mode.
- **Motivation:** FOP expands repeated outlines into separate drawing
  commands. Reusing the drawing can save space on large maps, but the
  extra resources can make small maps larger.
- **Scenario:** The same letter appears in different colors at several
  positions. The smaller PDF draws one stored outline at each placement
  without changing the map's appearance or any selectable text.
- **Glossary:**
  - **Glyph placement:** One drawing of a glyph in the exported map.
    - Its position, clipping, color and opacity belong to the placement.
  - **Form XObject:** A shared term from ISO 32000 (PDF) for a reusable
    drawing in a PDF.
    - One Form XObject stores one eligible outline in local coordinates.

  ```mermaid
  flowchart LR
    placement[Glyph placement] -->|may reuse| form[Form XObject]
  ```

- **Constraints:** Preserve all existing font decisions, embedded programs,
  encoding, text positions, graphics state, links and page boxes. Keep the
  same print scope. No changes to SVG output or font preferences.
- **Briefing:** The SVG plugin uses Batik to capture print artwork and
  FOP to write the PDF. Repeated SVG references alone do not reduce
  the number of paths in that file.
- **Research:**

  ```plantuml
  @startuml
  participant SVGUseElementBridge
  participant PDFGraphics2D
  participant "PDF page" as Page
  loop each use of the same outline
    SVGUseElementBridge -> PDFGraphics2D : paint referenced artwork
    PDFGraphics2D -> Page : write another copy of the path
  end
  @enduml
  ```

  - Batik 1.19 exposes `SVGUseElementBridge.buildCompositeGraphicsNode`,
    which accepts a supplied `CompositeGraphicsNode`. FOP 2.11 exposes
    the content buffer through `PDFGraphics2D.getBuffer()`. These are
    available in the bundled classes. Marking operations at this point
    and parsing them with PDFBox remains untested end to end. FOP builds
    its own `PDFDocumentGraphics2D` inside `PDFTranscoder.transcode`.
  - In the experiment, FOP expanded SVG references into copied PDF
    drawing commands. Postprocessing those commands into reusable
    drawings preserved the expanded drawing commands and matched
    rendered pixels for the checked outlined pair. The experiment did
    not prove the proposed export integration or cover all map content.

    | Map | Original, shapes off | Copied paths | Shared paths |
    | --- | ---: | ---: | ---: |
    | Small | 1,962 B | 15,480 B | 15,520 B |
    | Repeated glyphs | 10,213 B | 130,258 B | 85,263 B |
    | More distinct glyphs | 17,375 B | 752,610 B | 132,628 B |

    The shapes-off baseline used Helvetica and Times-Roman without
    embedded font files. The last two columns compare the same outlines
    and placements. The experiment did not measure shapes-on output
    or PDF with embedded fonts.
  - `ExportVectorGraphicTest.sharesGlyphPathsWithoutChangingPlacements`
    checks the intermediate SVG. It cannot detect expansion in the PDF.
- **Analysis:**
  - Identify glyph placements during rendering because arbitrary PDF
    paths can represent unrelated artwork.
  - Compare the two completed files from a single transcode because
    resource overhead can outweigh the savings.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> ExportPdf" as Export
    class "<plain>**+**</plain> PdfGlyphUseBridge" as UseBridge {
      + <plain>**+**</plain> getInstance(): Bridge
    }
    class "<plain>**+**</plain> PdfGlyphForms" as Forms {
      ~ <plain>**+**</plain> writeSmallerPdf(fopPdf: Path, destination: Path): void
    }
  }
  Export ..> UseBridge : mark glyph placements during transcode
  Export ..> Forms : compare completed files
  @enduml
  ```

  ```plantuml
  @startuml
  participant ExportPdf
  participant PdfGlyphUseBridge
  participant PdfGlyphForms
  opt local glyph references
    ExportPdf -> PdfGlyphUseBridge : identify placements during FOP painting
  end
  alt no marked placements
    ExportPdf -> ExportPdf : publish unchanged PDF
  else marked placements
    ExportPdf -> PdfGlyphForms : compare marker-free variants
    alt shared paths reduce the final size
      PdfGlyphForms --> ExportPdf : PDF with shared outlines
    else copied paths are smaller or equal
      PdfGlyphForms --> ExportPdf : PDF with copied paths
    end
  end
  @enduml
  ```

  - Register the SVG use bridge after FOP registers its standard PDF
    bridges. Only mark painting of local `<use>` elements referring to
    IDs from this export's glyph registry. Mark each such paint in the
    FOP PDF content buffer with a balanced `BMC` / `EMC` pair whose tag
    identifies the glyph. Non-glyph SVG references and artwork use
    ordinary FOP painting. No markers remain in the output.
  - Parse only the PDF generated by this export using PDFBox content
    stream tokens. Within a marked placement, share only a complete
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
    complete PDF by atomic replacement in the destination directory.
    On failure, clean up, preserve the destination and report the error.
    Preserve the verified font resources and text positions through
    publication. Check the final file after the rewrite.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.ExportPdfTest`
      - **+** `sharesRepeatedGlyphOutlinesInTheExportedPdf`: export
        repeated outlined glyphs in both modes. Verify from the actual
        page resources and `Do` operations that placements reference
        one Form XObject per shared outline. In shapes-off PDF also
        verify expected selectable text, embedded font programs, and
        text positions before and after sharing. Confirm no private
        markers remain and the selected PDF is smaller than its
        copied-path variant.
      - **+** `preservesArtworkWhenSharingOutlines`: compare the rendered PDF
        with its copied-path PDF and check the outlined glyph geometry
        against Swing. Include right-to-left HTML, attributes, tags,
        connector labels, different positions and colors, clipped text,
        and non-text artwork. Check the current root and filter
        and confirm excluded text contributes no outlines.
      - **+** `keepsTheDestinationWhenRewritingFails`: induce a rewrite
        failure, check the error, preserve the old file and leave no
        temporary files.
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
