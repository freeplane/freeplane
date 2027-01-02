# Task: Subset embedded fonts in static SVG exports

- **Task Identifier:** 2026-12-28-static-subsetting
- **Scope:** Use Freeplane's Dynamic SVG font subsetter for static SVG
  when exporting with embedded fonts. Decide separately for each original
  or replacement face, including faces extracted from font collections.
  Keep the full embeddable face whenever the subsetter cannot safely
  produce a smaller font.
- **Motivation:** A short label can add an entire font to a static SVG.
  Removing unused outlines reduces the size of self-contained maps
  while preserving selectable text.
- **Scenario:** A reader opens a static SVG offline without the map's
  fonts installed. The nodes and a connector share one font. A second
  font prohibits subsetting. The first font takes less space and still
  draws letters used only on the connector. The second remains complete.
  Both labels wrap and fit as before and the reader can select and copy
  the same text.
- **Constraints:** Keep Java 8 compatibility and existing dependencies.
  Preserve font discovery, embedding permissions, replacement selection,
  preferences, installed-font output, shapes and shared glyph paths.
  Leave PDF generation, Dynamic SVG behavior and the subset algorithm
  unchanged. The guarantee covers the exported text. Later edits in an
  SVG editor may require glyphs absent from the embedded subset.
- **Briefing:** In `freeplane_plugin_svg`, Batik captures the print view
  for static SVG and individual pieces of artwork for Dynamic SVG (HTML).
  Both use `SvgExportText` to assign each embedded face an alias. Static
  SVG stores the font in a CSS data URL. Dynamic SVG stores it in the
  HTML manifest.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class ExportSvg {
      + export(List<NodeModel>, File): void
    }
    class ExportDynamicSvg
    class SvgExportText {
      ~ trackSelectableText(): void
      ~ recordSelectableText(Face, Element): void
      ~ addToSvg(Element): void
      ~ addToManifest(JsonObject): void
    }
    class SvgTrueTypeSubset {
      {static} ~ smallerFont(byte[], BitSet): byte[]
    }
    ExportSvg --> SvgExportText : writes CSS
    ExportDynamicSvg --> SvgExportText : tracks and writes manifest
    SvgExportText --> SvgTrueTypeSubset : manifest only
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant "SVG exporter" as Export
  participant SVGExportGraphics2D as Graphics
  participant SvgExportText as Text
  participant SvgTrueTypeSubset as Subset
  opt Dynamic SVG with embedded fonts
    Export -> Text : trackSelectableText()
  end
  loop Selectable text runs during capture
    Graphics -> Text : recordSelectableText(face, element)
    opt Tracking enabled
      Text -> Text : collect code points for this face
    end
  end
  alt Static SVG
    Export -> Text : addToSvg(root)
    Text -> Text : encode complete faces
  else Dynamic SVG
    Export -> Text : addToManifest(manifest)
    loop TrueType faces with recorded text
      Text -> Subset : smallerFont(bytes, characters)
      Subset --> Text : subset or original bytes
    end
  end
  @enduml
  ```

  - `ExportVectorGraphic.SVGExportGraphics2D` assigns the resolved face
    to each `text` or `tspan` element. Recording reads direct text nodes
    only, so a child span can use a different face from its parent.
    The per-export character sets use face identity.
  - `SvgTrueTypeSubset` removes unused TrueType outlines while retaining
    glyph IDs, metrics, layout tables, required substitutions and composite
    components. Its checks cover character support, font structure,
    subsetting permission, rewrite failures and actual size savings.
  - `SvgExportFontLayoutTest.assertCollectionSvg` expects complete
    TrueType bytes even for an eligible face. The corresponding HTML
    check already distinguishes the two permission settings.
    Static capture also includes connector labels absent from the HTML
    artwork.
  - The README points to external help. No project glossary or relevant
    architecture decision describes the embedded font payload.
- **Analysis:**
  - Collect characters during painting because replacement fonts and
    styled spans can change which face actually draws each character.
    A scan of node text would miss connector labels and could count
    text drawn as outlines.
  - Choose the bytes once per used face after capture so every run
    contributes and layout still uses the complete font. Share this
    choice with the HTML manifest so both formats honor the same
    permissions and safety checks.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> ExportSvg" as StaticSvg {
      + <plain>**±**</plain> export(List<NodeModel>, File): void
    }
    class "<plain>**=**</plain> ExportDynamicSvg" as DynamicSvg
    class "<plain>**±**</plain> SvgExportText" as Text {
      ~ <plain>**=**</plain> trackSelectableText(): void
      ~ <plain>**=**</plain> recordSelectableText(Face, Element): void
      ~ <plain>**=**</plain> addToSvg(Element): void
      ~ <plain>**±**</plain> addToManifest(JsonObject): void
    }
    class "<plain>**=**</plain> SvgTrueTypeSubset" as Subset {
      {static} ~ <plain>**=**</plain> smallerFont(byte[], BitSet): byte[]
    }
    StaticSvg --> Text : tracks and writes CSS
    DynamicSvg --> Text : tracks and writes manifest
    Text --> Subset : both formats
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant "SVG exporter" as Export
  participant SVGExportGraphics2D as Graphics
  participant SvgExportText as Text
  participant SvgTrueTypeSubset as Subset
  group Embedded fonts
    Export -> Text : trackSelectableText()
    loop Selectable text runs during capture
      Graphics -> Text : recordSelectableText(face, element)
    end
    alt Static SVG
      Export -> Text : addToSvg(root)
    else Dynamic SVG
      Export -> Text : addToManifest(manifest)
    end
    loop Each used face
      Text -> Text : base64(face)
      alt TrueType with recorded characters
        Text -> Subset : smallerFont(face.bytes, characters)
        Subset --> Text : subset or original bytes
      else Other format or no character set
        Text -> Text : use original face bytes
      end
      Text -> Text : encode once for CSS or manifest
    end
  end
  @enduml
  ```

  - In `ExportSvg.export`, enable tracking immediately before capture
    when `text != null && text.embedsFonts()`. Keep the existing capture
    and recording calls. Do not rescan the map, SVG or font directories.
  - Move the character lookup, TrueType check and byte selection from
    `SvgExportText.addToManifest` into the existing private `base64(Face)`
    method. Use it for the manifest's `data` value. `addToSvg` already
    calls it. Keep the original face bytes intact for layout and reuse.
  - Pass only `truetype` faces with recorded characters to `smallerFont`.
    Accept its result directly, including the complete face when the
    OS/2 no-subsetting bit (`0x0100`) is set, input is unsupported,
    rewriting fails or there is no saving. Keep Compact Font Format
    (CFF) faces complete. For collections use the extracted face bytes.
    A prohibition on embedding still excludes the face altogether.
  - Only the static font data may change. Preserve aliases, CSS format,
    MIME type, weight, style, text content, positions and line breaks.
    Do not add a font for runs drawn as shapes or images.
  - **Living documents:** None affected.
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **-** `subsetsAnExtractedTrueTypeFaceOnlyInDynamicSvg` — Replace
        the expectation that static SVG always embeds a complete face.
      - **+** `subsetsAnExtractedTrueTypeFaceInBothSvgExports` — Decode
        each format's payload by label and alias. Require smaller Gentium
        faces with the same glyph IDs, advances and outlines for “alpha”.
        Keep the selected Inter CFF face byte-for-byte complete, omit
        the unused member and preserve line and position checks.
      - **±** `embedsSelectedCollectionFacesInBothSvgFormats` — Have the
        collection helper return both TrueType payloads. Compare both
        with the full extracted face when subsetting is prohibited.
      - **±** `measuresStaticSvgConnectorLabelsWithTheExportFont` — Use
        different letters on nodes and the connector with one eligible
        replacement face. Decode the single embedded subset and compare
        outlines and advances for letters unique to each source with
        the original font. Retain the connector geometry checks.
      - **±** `wrapsMixedFontHtmlUsingTheReplacementBeforeCapture` —
        Check the smaller replacement face in static SVG. Verify that
        digits drawn by the inline face retain their outlines there and
        do not keep unused digit outlines in the replacement. Preserve
        wrapping, placement, notes, details and view restoration.
      - **=** `embedsUserFontsInBothSvgFormats` — Keep complete bytes for
        a standalone user font with subsetting prohibited.
      - **=** `exportsOriginalTextAsShapesWithoutDiscoveringFonts` —
        Shapes require neither discovery nor embedded fonts.
      - **=** `keepsExistingExportsWhenFontEmbeddingIsDisabled` —
        Installed-font output keeps its existing text and font references.
    - **±** `org.freeplane.plugin.svg.DynamicSvgBrowserTest`
      - **+** `keepsStaticSvgTextAlignedWithTheFullFontExport` — Export
        a multiline Gentium label. Make a control by replacing only its
        CSS font data with the original font. Require smaller decoded
        bytes and a smaller SVG for this sample. Load both locally in
        the same browser and wait for the aliased font to load. Compare
        line content, glyph positions, advances, bounds, fit in the node
        and selection. Allow differences in antialiasing at glyph edges.
      - **=** `rendersEmbeddedFontsAndSharedPathsInLocalExports` —
        Check font loading, text width, selection and shared paths in
        both formats.
      - **=** `keepsTextAlignedWithNodesInTheSmallerExport` — Preserve
        the Dynamic SVG comparison with a full-font control.
    - **=** `org.freeplane.plugin.svg.SvgTrueTypeSubsetTest`
      - **=** `removesUnusedOutlinesWithoutChangingGlyphIdsOrMetrics` —
        Preserve used outlines, positions, mapping and layout tables.
      - **=** `keepsRequiredLigaturesAndTheirCompositeComponents` —
        Retain glyphs needed for shaping and composite construction.
      - **=** `keepsTheFullFontWhenSubsettingIsForbidden` — Respect the
        no-subsetting flag.
      - **=** `keepsTheFullFontForUnsupportedOrInvalidInput` — Keep
        original bytes for unsupported text, tables or invalid data.
      - **=** `keepsTheFullFontWhenNoOutlinesCanBeRemoved` — Keep the
        original when the subsetter cannot reduce the font.
  - **Manual tests:**
    - Open a static SVG offline in a second browser without the source
      fonts installed. Compare it with the full-font control for mixed
      styles, accents, connector labels, wrapping and clipping. Search
      for and copy a label. Record the browser and both file sizes.
- **Implementation notes:**
  - **Tradeoffs:**
    - Both SVG formats use `Face.allowsSubsetting` from the PDF work
      to skip parsing faces that prohibit subsetting. The subsetter
      still checks the font bytes so its safety does not depend on
      caller metadata.
