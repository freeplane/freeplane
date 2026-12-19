# Task: Reduce SVG font discovery time and memory

- **Task Identifier:** 2026-11-29-font-discovery
- **Scope:** Implement and measure metadata-only SVG font discovery at
  desktop startup and during **Embed fonts** export in SVG and Dynamic
  SVG (HTML). Limit the fonts eligible for embedding to faces available
  to Java. Do not change PDF export or on-screen map rendering.
- **Motivation:** In two macOS recordings the startup worker took 5.24 s
  and 6.16 s. JFR allocation samples attributed about 11.4 GiB of
  cumulative allocation to the worker in each recording, about 96% of
  it in FOP auto-detection. This is cumulative allocation, not retained
  or peak memory. **Embed fonts** repeats the discovery at export.
- **Scenario:** For the trial, desktop startup still prepares the
  **SVG replacement font** list in the background. An export with
  **Embed fonts** looks for the original faces it needs and embeds
  verified matches available to Java. If an original face cannot be
  embedded and no replacement is used, Freeplane keeps the existing
  shapes fallback. **Use installed fonts** and **Convert text to shapes**
  do not look for font files to embed during export.
- **Constraints:** Keep the Java 8 target and existing dependencies.
  Keep the **SVG replacement font** control and saved preference for
  the trial. Do not introduce a cross-export cache or change how the
  browser renders the export.
- **Briefing:** The `freeplane_plugin_svg` module owns both SVG
  exporters and the Preferences control. Font resolution can change the
  fonts used during the export layout, so verify the output of both
  exporters, not just the list of replacement fonts. See the
  Preferences and font resolution subtasks of Add dynamic SVG export.
- **Research:**

  ```plantuml
  @startuml
  participant Activator
  participant SvgReplacementFontProperty
  participant SvgExportText
  participant SvgExportFonts
  participant FontManager
  participant FontBox
  alt Desktop startup
    Activator -> SvgReplacementFontProperty : register Preferences control
    SvgReplacementFontProperty ->> SvgExportFonts : discover on worker
  else Export with Embed fonts
    SvgExportText -> SvgExportFonts : discover before resolving map fonts
  end
  SvgExportFonts -> FontManager : autoDetectFonts with cache disabled
  FontManager --> SvgExportFonts : parsed font entries
  SvgExportFonts -> SvgExportFonts : discard collection faces\nread standalone files
  SvgExportFonts -> FontBox : parse the standalone font bytes
  @enduml
  ```

  - FOP reads a TrueType collection to list its faces and reopens the
    collection for each face it loads. SVG export then rejects those
    faces. Java's public font API exposes names but not the file path,
    bytes, or embedding flags for an installed font.
  - FOP 2.11's `FontFileFinder.find()` lists system font file URLs
    without parsing them. FontBox 3.0.3's `parseTableHeaders()` returns
    the PostScript name, family and OS/2 metrics. PDFBox IO 3.0.3
    provides `RandomAccessReadBufferedFile`. These dependencies already
    ship with the plugin.
  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class SvgExportFonts {
      {static} ~ discover(): SvgExportFonts
      ~ SvgExportFonts(Collection<URI> files)
      ~ replacementFamilies(): List<String>
      ~ findOriginal(Font requested): Face
      ~ findReplacement(String family, int style): Face
    }
    class "SvgExportFonts.Face" as Face {
      ~ byte[] bytes
    }
  }
  SvgExportFonts *-- Face : keeps loaded faces
  @enduml
  ```

  - `SvgExportFontsTest` checks original-face matching and rejects
    unsupported and restricted files, but does not check when bytes
    are read. `SvgExportFontLayoutTest.fontDiscovery` currently supplies
    file URLs through `FontDetectorFactory`. `ExportDynamicSvgTest`,
    `SvgReplacementFontPropertyTest` and `DynamicSvgBrowserTest` also
    rely on FOP font detection mocks. The existing `gentium-subset.ttf`
    and `listcontrols.ttf` fixtures provide distinct TrueType faces.
  - The desktop export dialog calls `IExportEngine.export` synchronously
    after the destination is confirmed. `ExportController` exposes
    the registered engines for timing the same call without including
    the file chooser or time taken to select the destination.
  - `README.md` points to external user documentation. No project
    glossary or living documentation for SVG font discovery was found.
    The backlog task Embed fonts or share glyph outlines in exported PDF
    assumes it can reuse the saved SVG replacement font.
- **Analysis:**
  - Prioritize discovery time and memory over finding every usable font.
  - Check metadata-only discovery at both startup and **Embed fonts**
    export before deciding whether to retain discovery at startup.
  - Read candidate file metadata before filtering by availability to
    Java because the public Java font API does not expose file paths.
  - Measure actual desktop startup and export on the Mac used for the
    baseline so that the comparison uses the same OS and installed fonts.
- **Design:**

  ```plantuml
  @startuml
  participant SvgReplacementFontProperty
  participant SvgExportText
  participant SvgExportFonts
  participant GraphicsEnvironment
  participant FontFileFinder
  participant "TTFParser or OTFParser" as FontBox
  alt Desktop startup
    SvgReplacementFontProperty ->> SvgExportFonts : discover on the existing worker
  else Export with Embed fonts
    SvgExportText -> SvgExportFonts : discover before resolving fonts
  end
  SvgExportFonts -> GraphicsEnvironment : getAllFonts()
  GraphicsEnvironment --> SvgExportFonts : Java font faces
  SvgExportFonts -> FontFileFinder : list candidate paths
  loop Standalone TrueType and OpenType candidates only
    SvgExportFonts -> FontBox : read metadata using\nbuffered random access
    FontBox --> SvgExportFonts : identity, style, weight\nand embedding flags
    SvgExportFonts -> SvgExportFonts : keep only matches to Java faces
  end
  alt Desktop startup
    SvgExportFonts -->> SvgReplacementFontProperty : replacement family names
  else Export with Embed fonts
    SvgExportText -> SvgExportFonts : findOriginal for a requested font
    opt Matching candidate
      SvgExportFonts -> SvgExportFonts : read full bytes and validate the face
    end
    SvgExportFonts --> SvgExportText : verified face or no match
  end
  @enduml
  ```

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> SvgExportFonts" as Fonts {
      {static} ~ <plain>**±**</plain> discover(): SvgExportFonts
      ~ <plain>**±**</plain> SvgExportFonts(\nCollection<URI> files,\nCollection<Font> availableFonts\n)
      ~ <plain>**±**</plain> replacementFamilies(): List<String>
      ~ <plain>**±**</plain> findOriginal(Font requested): Face
      ~ <plain>**±**</plain> findReplacement(String family, int style): Face
    }
    class "<plain>**+**</plain> SvgExportFonts.FontMetadata" as FontMetadata {
      ~ <plain>**+**</plain> Path path
      ~ <plain>**+**</plain> String postScriptName
      ~ <plain>**+**</plain> String family
      ~ <plain>**+**</plain> boolean italic
      ~ <plain>**+**</plain> int weight
      ~ <plain>**+**</plain> boolean openType
    }
    class "<plain>**=**</plain> SvgExportFonts.Face" as Face {
      ~ <plain>**=**</plain> byte[] bytes
    }
  }
  Fonts *-- FontMetadata : keeps matching file metadata
  Fonts *-- Face : keeps faces verified for this export
  @enduml
  ```

  - Keep the existing installed directories and local classpath font
    resources as candidate sources. Use `FontFileFinder.find()` and the
    existing `ClasspathResource` MIME types, without `FontManager`,
    `FontAdder`, or any other FOP font parser in SVG discovery. Skip
    `.ttc` and `.pfb` files before opening them. Reject non-standalone
    signatures before calling the FontBox parser. Do not change FOP
    discovery in PDF or the previous font logging change.
  - Use FontBox `parseTableHeaders()` over a
    `RandomAccessReadBufferedFile`, with `TTFParser` or `OTFParser`
    selected by signature. Close each file after inspection. Match the
    PostScript name to `GraphicsEnvironment.getAllFonts()` and use the
    Java face's family name for Preferences. Apply the existing OS/2
    restricted-embedding and bitmap-only flags and weight range of 1
    through 1000. Deduplicate repeated paths. If different paths claim
    the same PostScript name, omit that name rather than read full
    files to compare them or guess which to embed.
  - Keep `org.freeplane.plugin.svg.export.svg.replacement_font` as the
    saved family name, with **No replacement** as the empty value. On
    the existing startup worker, derive the sorted list from matching
    upright weight-400 faces. The worker does not load full font bytes.
    Keep Preferences usable while the worker runs and preserve a saved
    value even when it is no longer listed. Check full embeddability
    when export loads the selected replacement; an unavailable saved
    family still reports the existing export error.
  - For **Embed fonts**, keep a separate lookup per export. Match the
    original by PostScript name and existing physical-style checks. Keep
    replacement selection by family, posture and weight, falling back
    to its regular face as before. Read full bytes only for a candidate
    requested for original or replacement resolution. Verify the file's
    identity, style and embedding flags again against the bytes being
    used, then load those same bytes in Java and embed them. Keep a
    loaded face or its failed validation for that export so repeated
    requests do not reread the file. Preserve the existing outcome for
    unembeddable original faces.
  - **Living project documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.SvgExportFontsTest`
      - **+** `doesNotOpenCollectionFilesDuringDiscovery`: a `.ttc`
        candidate path is not opened by discovery.
      - **+** `keepsOnlyFacesAvailableToJava`: give discovery two valid
        standalone files and only one corresponding Java face. Only
        that face can be resolved or listed as a replacement.
      - **+** `readsFullBytesOnlyForTheRequestedFace`: with two paths
        and two corresponding Java faces, discovery and listing the
        replacement families do not load complete font bytes. Resolving
        one face loads only its file. Resolving it again does not reread
        it. The selected bytes match the source file.
      - **+** `rejectsAFileThatChangesAfterDiscovery`: change the
        embedding flags after metadata was read. Resolving the matching
        face does not embed bytes that now forbid embedding.
      - **±** `rejectsUnembeddableFaces`: keep coverage for restricted,
        bitmap-only, missing, unsupported, and ambiguous source files.
        Supply the candidate Java faces explicitly.
      - **±** `embedsMatchingFaceBytesOnlyOnce`: retain exact bytes and
        one embedded face across size and transform changes.
      - **±** `usesMatchingReplacementFaceOrRegular`: retain the
        existing replacement style and regular fallback rules.
      - **±** `doesNotRejectAnEmbeddableFaceWithMissingGlyphs`: keep
        the existing behavior for a selected face with missing glyphs.
    - **±** `org.freeplane.plugin.svg.SvgReplacementFontPropertyTest`
      - **±** `savesOneReplacementFontForBothSvgFormats`: use the new
        discovery with explicit Java faces; verify the list, saved
        family, clearing, and replacement resolution.
      - **=** `opensPreferencesWhileReplacementFontsAreBeingDiscovered`:
        keep the coverage for one worker, nonblocking Preferences and
        preserving a saved or edited value while the list is populated.
      - **±** `usesInstalledFontsForAnUnknownSvgTextOutput`: verify the
        fallback uses installed fonts without the new discovery.
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **±** `wrapsMixedFontHtmlUsingTheReplacementBeforeCapture`:
        preserve embedded original and replacement faces and layout in
        both SVG formats with the metadata-based lookup.
      - **±** `laysOutAttributeTablesWithTheExportFonts`: retain export
        layout with the resolved faces in attribute tables.
      - **±** `usesTheReplacementInAttributeTablesCreatedDuringUnfolding`:
        use the replacement in attribute tables created during capture.
      - **±** `restoresOriginalAttributeHtmlAfterExport`: retain the
        original displayed attribute HTML after export uses a replacement.
      - **±** `measuresTagsWithTheExportFont`: measure tags using the
        same face embedded in the export.
      - **±** `measuresStaticSvgConnectorLabelsWithTheExportFont`:
        retain connector label measurement using the export face.
      - **±** `preservesPositionedGlyphsFromRightToLeftHtml`: retain
        positioned glyphs without reconstructing the text.
      - **±** `restoresOriginalFontsAndLayoutAfterExport`: keep the
        displayed fonts and layout after export using resolved faces.
      - **±** `leavesDestinationUnchangedWhenTheReplacementIsUnavailable`:
        retain the existing error for a replacement that cannot load.
      - **±** `exportsVisibleGlyphsWithoutOutlinesAsEmbeddedImages`:
        retain the image fallback when no face can be embedded and the
        glyph has no outline.
      - **±** `leavesDestinationUnchangedWhenAGlyphImageCannotBeEncoded`:
        retain the destination when the image fallback fails.
      - **±** `exportsOriginalTextAsShapesWithoutDiscoveringFonts`:
        verify that shapes export does not call the new discovery.
      - **±** `keepsExistingExportsWhenFontEmbeddingIsDisabled`: verify
        that installed-font export does not call the new discovery.
    - **±** `org.freeplane.plugin.svg.ExportDynamicSvgTest`
      - **±** `sharesPathsForLogicalFontsWithoutExportingExcludedContent`:
        keep the shapes fallback for logical fonts without embedding.
    - **±** `org.freeplane.plugin.svg.ExportVectorGraphicTest`
      - **±** `capturesEmbeddedFontsAcrossChildGraphics`: provide the
        fixture face explicitly and retain embedded faces across children.
      - **±** `sharesGlyphPathsWithoutChangingPlacements`: preserve
        placement with an empty set of embeddable faces.
      - **±** `keepsSpacesWithoutAddingPaths`: preserve spacing without
        emitting a path or image for a space.
      - **±** `preservesVisibleGlyphsWithoutOutlinesAsImages`: keep the
        image fallback when there is no embeddable face.
    - **±** `org.freeplane.plugin.svg.DynamicSvgBrowserTest`
      - **±** `loadsEmbeddedFontsAndKeepsFallbackTextUsable`: provide the
        fixture face explicitly and keep fallback text usable.
      - **±** `rendersEmbeddedFontsAndSharedPathsInLocalExports`: retain
        the embedded font and shapes checks in the browser with fixtures
        supplied to the new discovery.
      - **±** `keepsTextAlignedWithNodesInTheSmallerExport`: supply the
        same fixture face and retain alignment when subsetting.
      - **±** `findsOutlinedNodeByItsOriginalText`: keep search by the
        original text with no embeddable face.
      - **±** `findsNodesWhenArtworkTextIsDrawnAsShapes`: retain search
        in the shapes export while supplying the available fixture face.
      - **±** `clipsSharedGlyphsInDrawingCoordinates`: retain the clipping
        checks with fixtures supplied to the new discovery.
  - **Manual tests:**
    - On the same Mac, compare baseline and trial with the same JDK,
      font installation, map, preferences and JFR settings. Launch a
      fresh JVM for each startup recording. Compare elapsed worker time
      from the start and end of `SVG replacement font discovery` and
      JFR sampled allocation weight on that worker. Report heap and
      process peaks separately from worker allocation.
    - With **Embed fonts** enabled, time the synchronous export engine
      call for each format with the same map, after startup discovery
      has finished. Measure elapsed time and JFR allocation during that
      call. Exclude chooser interaction, and verify that each output
      contains the expected embedded face and shapes fallback. Include
      standalone TrueType and OpenType examples when installed; state
      which were exercised. Compare the baseline and trial; do not use
      Linux measurements as macOS measurements.
