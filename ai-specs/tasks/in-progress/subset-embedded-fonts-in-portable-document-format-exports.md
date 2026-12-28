# Task: Subset embedded fonts in PDF exports

- **Task Identifier:** 2026-12-28-font-subsetting
- **Scope:** Use Apache FOP to subset each embeddable face used for
  selectable PDF text when the font permits it. Embed the full face when
  subsetting is prohibited. Cover original and replacement fonts, including
  individual faces extracted from TrueType and OpenType collections.
- **Motivation:** A short label can add nearly a megabyte to a PDF when the
  font contains thousands of unused glyphs. Reduce that cost while keeping
  the map readable, searchable and portable.
- **Scenario:** A map uses two fonts. One allows subsetting. The other
  permits embedding only as a full face. A reader without either font
  installed sees both labels in their intended styles and can copy them.
  The PDF carries a subset of the first face and the entire second face.
  Exporting the same map as shapes still produces outlines without fonts.
- **Constraints:** Preserve Java 8 compatibility, current dependencies,
  discovery modes, embedding restrictions, replacement selection, layout,
  outlines and the existing PDF preferences. Leave SVG, Dynamic SVG and
  Share glyph outlines in exported PDF outside this change. Do not add a
  second font search, a new preference or production PDF verification.
- **Briefing:** The `freeplane_plugin_svg` module captures the print view
  through Batik. The export worker gives FOP the captured artwork and one
  font file per alias. Two aliases can refer to distinct faces with the
  same internal Compact Font Format (CFF) name.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class SvgExportFonts {
      ~ findOriginal(Font): Face
      ~ findReplacement(String, int): Face
    }
    class "SvgExportFonts.Face" as Face {
      ~ javaFont: Font
      ~ format: String
      ~ bytes: byte[]
    }
    class SvgExportText {
      ~ fontFaces(): Map<String, Face>
    }
    class PdfExportFonts {
      ~ configuration(): Configuration
    }
    SvgExportFonts --> Face : validates and loads
    SvgExportText --> Face : assigns aliases
    PdfExportFonts --> Face : stages complete bytes
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant ExportPdf
  participant SvgExportText
  participant PdfExportFonts
  participant PDFTranscoder
  ExportPdf -> SvgExportText : fontFaces() after print capture
  SvgExportText --> ExportPdf : used aliases and faces
  ExportPdf -> PdfExportFonts : configuration()
  PdfExportFonts --> ExportPdf : full embedding for every alias
  ExportPdf -> PDFTranscoder : configure and transcode with auto fonts off
  ExportPdf -> ExportPdf : publish the staged PDF on success
  @enduml
  ```

  - At `1ea155889d`, `SvgExportFonts` checks the OS/2 metrics again
    when loading the selected bytes. It rejects restricted and bitmap-only
    fonts. The loaded face does not carry the no-subsetting bit.
    `FontCollection` extracts one complete standalone face at a time.
  - [OpenType OS/2 permissions](https://learn.microsoft.com/en-us/typography/opentype/spec/os2#fstype)
    define bit 8 (`0x0100`) independently of embedding permission.
    FontBox 3.0.8 exposes `OS2WindowsMetricsTable.FSTYPE_NO_SUBSETTING`.
    [FOP 2.12 font configuration](https://xmlgraphics.apache.org/fop/2.12/fonts.html)
    accepts `subset` and `full` per font. FOP can package subset CFF data
    differently from the source OpenType file.
  - Only Dynamic SVG calls `SvgTrueTypeSubset.smallerFont`. It returned
    the original bytes for the samples below. Static SVG embeds full faces.
  - A standalone FOP 2.12 comparison used selectable text extracted from
    the #2998 map for Inter and a short label for Cambria. These are PDF
    sizes in bytes for text samples, not complete map exports.

    | Face | Full | Subset |
    | --- | ---: | ---: |
    | Inter 18pt Medium, TrueType | 194,874 | 14,155 |
    | Cambria from a collection | 914,899 | 15,190 |
    | Inter Regular, OpenType/CFF | 166,985 | 12,763 |

    Poppler rendered each pair identically at 90 dpi. PDFBox extracted
    identical Inter text. For Cambria, ordinary spaces replaced nonbreaking
    spaces. The CFF subset lacked an explicit `ToUnicode` map despite
    successful extraction. The samples did not cover complex shaping.
  - `ExportPdfTest.Labels` currently compares every decoded program with
    the complete source. `BindingObserver` expects full mode for every
    alias. The existing fixtures can vary OS/2 flags and create collections
    with shared CFF names.
  - `README.md` links to external help. No project glossary, living
    document list or architecture decision covering PDF subsetting was
    found.
- **Analysis:**
  - Choose the mode independently per face because a single document can
    contain fonts with different permissions.
  - Use FOP's subsetter because FOP maps the final glyphs into the PDF and
    supports both TrueType and CFF.
  - Retain byte equality for full faces. Check subsets through the glyphs
    and text they produce because FOP can renumber glyphs and rewrite names.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> SvgExportFonts" as Fonts {
      ~ <plain>**=**</plain> findOriginal(Font): Face
      ~ <plain>**=**</plain> findReplacement(String, int): Face
    }
    class "<plain>**±**</plain> SvgExportFonts.Face" as Face {
      ~ <plain>**=**</plain> javaFont: Font
      ~ <plain>**=**</plain> format: String
      ~ <plain>**=**</plain> bytes: byte[]
      ~ <plain>**+**</plain> allowsSubsetting: boolean
    }
    class "<plain>**=**</plain> SvgExportText" as Text {
      ~ <plain>**=**</plain> fontFaces(): Map<String, Face>
    }
    class "<plain>**±**</plain> PdfExportFonts" as PdfFonts {
      ~ <plain>**±**</plain> configuration(): Configuration
    }
    Fonts --> Face : captures permission with bytes
    Text --> Face : assigns aliases
    PdfFonts --> Face : reads permission and bytes
  }
  @enduml
  ```

  - Derive the immutable permission while loading the final standalone
    bytes, including those extracted from a collection. Use the OS/2
    metrics already validated for that face. Subsetting is allowed when
    `(metrics.getFsType() & OS2WindowsMetricsTable.FSTYPE_NO_SUBSETTING) == 0`.
    This is a bit test, independent of other flags. Missing or invalid
    metrics and prohibited embedding still exclude a face. Never turn
    those cases into full embedding.

  ```plantuml
  @startuml
  participant ExportPdf
  participant PdfExportFonts
  participant PDFTranscoder
  ExportPdf -> PdfExportFonts : configuration()
  loop each used alias
    PdfExportFonts -> PdfExportFonts : stage the complete face
    alt subsetting allowed
      PdfExportFonts -> PdfExportFonts : set embedding-mode to subset
    else subsetting prohibited
      PdfExportFonts -> PdfExportFonts : set embedding-mode to full
    end
  end
  PdfExportFonts --> ExportPdf : configuration for all aliases
  ExportPdf -> PDFTranscoder : configure and transcode captured artwork
  PDFTranscoder --> ExportPdf : staged PDF
  ExportPdf -> ExportPdf : publish on success
  @enduml
  ```

  - With **Convert texts to shapes in exported PDF** off, use the same
    rule for each selectable TrueType or OpenType/CFF face. Preserve the
    explicit `embed-url` and unique alias with style `normal` and weight
    `400`. Assign the XML attribute on each `font` element. Keep automatic
    font discovery disabled. Do not reread the installed file, pre-subset
    the staged bytes or group aliases by PDF font name.
  - The PDF must preserve the chosen faces, positions, visible glyphs and
    searchable text. Check extracted characters against the input label,
    including spaces and accents. FOP may change internal names, glyph
    numbers and program format. Keep unused faces and outlined runs out
    of the font list. With shapes enabled, embed no map fonts.
  - Keep asynchronous publication and cleanup. A failed stage or transcode
    must report the error and preserve any existing destination. Validate
    the output in tests. A fidelity failure blocks acceptance of the
    change even if the PDF is smaller.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.SvgExportFontsTest`
      - **+** `readsSubsettingPermissionFromTheLoadedFace` — Use
        `FontFixture.embeddingFlags` for standalone and collection faces.
        Allow `0x0000` and `0x0008`. Keep `0x0100` and `0x0108` embeddable
        only in full. Change only the no-subsetting bit after discovery
        and check that the loaded face reflects the new restriction.
        Reject `0x0102` and `0x0300` even with that bit set.
      - **=** `neverBypassesCollectionEmbeddingRestrictions` — Missing or
        invalid metrics, restricted and bitmap-only faces remain excluded.
    - **±** `org.freeplane.plugin.svg.ExportPdfTest`
      - **+** `subsetsOnlyPermittedFacesInOnePdf` — Export a map with
        selectable TrueType and CFF labels. Swap the permission flags
        between the faces. For each label, use `Labels` to check the
        resource actually used. Check that the font program is embedded.
        Require exact decoded bytes for each full face, including a member
        extracted from a collection.
        For subsets, verify that unused glyphs are omitted. Render with
        PDFBox and compare glyph shapes, placement and text against the
        same artwork with both faces embedded in full. Make the control
        with no-subsetting flags on the test fonts. Use the existing
        Gentium and Inter fixtures with short labels. Require
        smaller decoded programs for these sparse samples and a smaller
        PDF for the Inter sample. Avoid fixed sizes or ratios.
      - **+** `preservesSelectableTextAndGlyphsInSubsets` — Compare an
        Inter CFF subset with full embedding for accented letters, arrows,
        inequality signs and repeated glyphs at different sizes. Check
        the actual Unicode text, page bounds and rendering. Include a
        TrueType composite glyph where supported by the fixture. For
        input with ordinary spaces, expect U+0020 even if the full PDF
        yields U+00A0. Compare with the source text without stripping
        spaces. A `ToUnicode` entry or a name prefix alone cannot prove
        the subset renders or copies correctly.
      - **-** `bindsEachAliasToItsOwnFullFont` — The universal full-mode
        expectation is obsolete. The following case replaces it.
      - **+** `bindsEachAliasToItsOwnFontAndEmbeddingMode` — Adapt
        `BindingObserver` to check distinct FOP keys, exact staged URIs
        and the expected mode per alias in a mixed document.
      - **±** `embedsTheOriginalFaceAndKeepsTextSelectable` — Check the
        regular and italic subsets against the right labels and rendered
        styles. Keep the full-byte check for Gentium with bit 8 set.
      - **±** `embedsOnlyTheCollectionMembersUsedByTheMap` — Verify
        selectable labels from the two selected members, with no third
        resource and no collection container embedded.
      - **±** `keepsCollectionFacesWithSharedCffNamesDistinct` — Check
        the two selected members by label, binding and distinct PDF
        objects even when their CFF names coincide.
      - **±** `keepsBothFacesSelectableWhenTheirCffNamesMatch` — Preserve
        both registration and painting orders. Check that alternating
        runs reuse the correct distinct objects without depending on
        FOP's spelling of the embedded names.
      - **±** `laysOutTheReplacementBeforeWritingSelectableText` — Check
        wrapping, placement and the replacement's own subsetting permission
        with and without its no-subsetting flag.
      - **=** `embedsTheUserInstalledFaceThatPaintsTheLabel` — Keep the
        current-user font check through the updated subset-aware `Labels`.
      - **=** `embedsTheSameFaceAcrossLookupModes` — Keep the selected
        face and the existing behavior when Java lookup is unavailable.
      - **=** `loadsOnlyTheFacesNeededByTheMap` — Use captured bytes after
        the original file changes. Keep unrelated fonts out of the PDF.
      - **=** `outlinesIneligibleFontsWhenNoReplacementIsSelected` — Keep
        eligible text selectable alongside outlined styles.
      - **=** `outlinesARunThatTheSelectedFaceCannotDisplay` — A missing
        glyph leaves the neighboring supported run selectable.
      - **=** `outlinesAllTextWhenShapesAreEnabled` — No text or fonts.
      - **=** `keepsTheSettingsChosenAtExportStart` — Keep the captured
        choices through publication.
      - **=** `preservesDestinationWhenStagingAFontFails` — Preserve the
        existing destination and clean up temporary files.
      - **=** `keepsTheViewAndDestinationWhenPdfExportFails` — Preserve
        view state and existing output on export failure.
  - **Manual tests:**
    - Compare the #2998 map and a map using installed collection faces
      in a second PDF viewer on a machine without the source fonts.
      Compare with full embedding for layout, accents, symbols, selection,
      search and copy. Include complex-script text that was selectable in
      the baseline. Record the viewer, font versions and size differences.
      Check that shapes mode still preserves the original appearance.
