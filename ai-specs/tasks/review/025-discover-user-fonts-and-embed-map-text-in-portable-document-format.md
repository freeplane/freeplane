# Task: Discover user fonts and embed map text in PDF

- **Ticket:** [#2998](https://github.com/freeplane/freeplane/issues/2998)
- **Scope:** Include fonts installed for the current user in the existing
  discovery used by SVG, Dynamic SVG (HTML) and the replacement font list.
  Use the same discovery for PDF. Keep directory lookup as the default
  and allow an experimental Java lookup with or without directory fallback.
  Embed the selected faces for selectable map text, preserve other runs
  as outlines and keep **Convert texts to shapes in exported PDF** as
  an override. Share the saved replacement
  font. Defer PDF glyph sharing to Share glyph outlines in exported PDF.
- **Motivation:** A map can look correct in Freeplane while its PDF uses
  Times in place of Inter. Preserve the map's typography and selectable
  text without paying for a second scan of installed fonts by FOP.
- **Scenario:** A Windows user installs Inter 18pt Medium for their own
  account and exports the map from #2998. With shapes off, a regular
  label stays selectable in Inter. For a face that cannot be embedded,
  the saved replacement font determines the layout if selected. Without
  a replacement, that text keeps its original outlines. A run missing a
  glyph keeps the shapes painted on screen. Neighboring supported text
  stays selectable. With shapes on, all map text keeps its original
  outlines regardless of the replacement font. In automatic mode, if
  Java supplies a file for one face but no path for another, the second
  face can still be found in a font directory.
- **Glossary:**
  - **Replacement font:** The family saved for SVG and PDF export.
    - It applies to both SVG formats in **Embed fonts** mode and to PDF
      with shapes off when the original face is ineligible.
  - **Selectable text:** Map text that a reader can select and extract
    from the PDF.
    - It uses the embedded original face or the resolved replacement.

  ```mermaid
  flowchart LR
    family[Replacement font] -->|can supply the face for| text[Selectable text]
  ```

- **Constraints:** Keep the Java 8 target and the current print scope,
  page geometry, annotations, non-text artwork and editor state. Keep PDF
  changes in `freeplane_plugin_svg` apart from translations. Confine
  reflection to the experimental Java locator. No build-time dependency
  on JDK internals, automatic module opening, broad home or working
  directory scans, new UI preference or cross-export cache. Respect
  embedding restrictions and redistribution rights separately.
- **Briefing:** The SVG plugin paints the map through Batik. PDF adds a
  second step, Apache FOP transcoding. Font selection during layout and
  the font program used for the final PDF text can diverge.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org {
    package freeplane.plugin.svg {
      abstract class ExportVectorGraphic {
        # createSVGGraphics2D(view: MapView): SVGGraphics2D
        # createSVGGraphics2D(\nsize: Dimension,\ntext: SvgExportText\n)\n: SVGGraphics2D
      }
      class ExportPdf {
        + export(branches: List<NodeModel>, chosenFile: File): void
        - createPdfTranscoder(): PDFTranscoder
        {static} - createFontConfiguration(): DefaultConfiguration
        # createGeneratorContext(\ndomFactory: Document\n)\n: SVGGeneratorContext
      }
      class SvgExportText {
        ~ resolve(requested: Font): Font
        ~ fontFaces(): Map<String, Face>
      }
      class SvgExportFonts {
        {static} ~ discover(): SvgExportFonts
        ~ findOriginal(requested: Font): Face
        ~ findReplacement(family: String, style: int): Face
      }
    }
    package apache.fop.fonts {
      class FontDetectorFactory {
        {static} + createDefault(): FontDetector
      }
      package autodetect {
        class "FontFileFinder" as Finder
      }
    }
  }
  ExportVectorGraphic <|-- ExportPdf
  ExportVectorGraphic --> SvgExportText : optional SVG text handling
  SvgExportText --> SvgExportFonts : resolve faces
  SvgExportFonts ..> Finder : list files
  ExportPdf ..> FontDetectorFactory : via FOP auto-detection
  FontDetectorFactory ..> Finder : list files
  @enduml
  ```

  ```plantuml
  @startuml
  participant "SVG embedding" as Svg
  participant SvgExportFonts
  participant FontFileFinder
  participant ExportPdf
  participant PDFTranscoder
  Svg -> SvgExportFonts : discover available faces
  SvgExportFonts -> FontFileFinder : list system files
  SvgExportFonts -> SvgExportFonts : match headers to Java fonts
  Svg -> SvgExportFonts : load requested faces
  alt PDF shapes off
    ExportPdf -> PDFTranscoder : intermediate SVG and auto-detect
    PDFTranscoder -> FontFileFinder : list files via FOP detector
    PDFTranscoder -> PDFTranscoder : match fonts after layout
  else PDF shapes on
    ExportPdf -> PDFTranscoder : Batik SVG fonts with auto-detection off
  end
  @enduml
  ```

  - All 141 nodes in the attached map request Inter 18pt Medium. On
    Windows 11 with Freeplane 1.13.6 and only that face installed for
    the current user, Java resolved `Inter18pt-Medium`. The default PDF
    used Times for 144 of 148 text runs and contained no Inter. Shapes
    preserved the appearance but lost selection. Supplying the directory
    to FOP in isolation restored Inter but lost style distinctions.
  - FOP 2.11 lists system fonts and some user folders, including
    `~/Library/Fonts` and `~/.fonts`. It misses the Windows per-user
    directory and Linux's user data fonts directory. Freeplane's copy
    of `FontDetectorFactory` suppresses FOP's working directory scan.
  - AWT exposes face names but no source path. On Windows, reading
    `PhysicalFont.platName` returned existing files for 319 physical
    entries in JetBrains Runtime 21 and 278 in Zulu 21. A reflection-only
    probe compiled with `--release 8` located the Gentium fixture on both
    with the package opened. Both denied access without that option.
    The packaged launchers do not currently open `sun.font`. The installed
    Windows `app/freeplane.cfg` and `app/freeplaneConsole.cfg` both contain
    the existing Swing opening. The extra console launcher inherits the
    JVM options because `freeplaneConsole.properties` sets only
    `win-console=true`.
  - Source inspection shows that macOS `CFont` can leave the field null
    and Unix `NativeFont` can hold an X11 name. A composite font has no
    single source file. The Windows tests do not establish portability.
    The bundled runtime also supplies separate fonts in `java.home/lib/fonts`.
  - Reduce SVG font discovery time and memory excluded PDF. The prior
    macOS startup measurements attributed about 96% of the worker's
    sampled allocations to FOP. SVG now reads FontBox headers, filters
    by Java PostScript names and validates full bytes on demand. Its
    preference worker lists replacement families separately from export.
  - `MapViewExportCapture.capturePrinting` scopes layout and restores
    the view. SVG already tracks aliases for used faces, records glyph
    positions and renders visible glyphs without outlines as images.
    `ExportPdf` reads the shapes option during capture and again on the
    worker. It opens the destination before transcoding succeeds.
  - FOP accepts explicit font URLs, embedding modes and font triplets
    through `DefaultConfigurationBuilder`. Its transcoder exposes the
    configured font information at bridge creation. `PDFFactory` can
    log a font I/O failure and omit the embedded stream. The plugin
    packages FontBox and PDFBox IO 3.0.3 but lacks a PDF reader.
  - `SvgExportFontsTest` uses fixture files and explicit Java faces.
    `SvgReplacementFontPropertyTest` saves and reopens the control.
    `ExportVectorGraphicTest` checks Batik flags and intermediate SVG,
    leaving final PDF font use untested. The repository has Gentium
    TrueType data and no standalone OpenType/CFF fixture. The installed
    JetBrains Runtime ships `Inter-Regular.otf` and `Inter-Italic.otf`
    with CFF tables and OFL 1.1 notices. These differ from the issue's
    static Inter 18pt TrueType files.
  - `README.md` links to external help. Neither the bundled help nor the
    documentation checkout describes this preference. No project glossary
    or living document list was found.
- **Analysis:**
  - Default to directory discovery because JDK internals can be inaccessible
    or have different meanings across runtimes.
  - Keep the opening opt-in because it grants reflective access to every
    unnamed module in that JVM, including other plugins. Selecting a mode
    inside Freeplane cannot supply a missing JVM startup option.
  - Keep Java-only lookup available for measuring coverage. In automatic
    mode defer directory lookup until a face needs it so that reliable
    direct paths can save an entire scan.
  - Share validation across modes so that changing the lookup strategy
    cannot relax identity or embedding checks.
  - Add the missing user font folders to the existing search because
    Java can resolve a face even when FOP cannot find its file.
  - Use the optimized SVG lookup and bind only used faces explicitly
    so that FOP cannot repeat discovery or guess a style after layout.
  - Share the saved replacement family so that users can choose the
    same fallback for both formats. Keep the shapes override independent.
  - Decide eligibility per face and glyph coverage per run so that one
    missing character does not cost the whole page selectable text.
  - Check font bindings and the completed PDF because a successful
    transcode alone cannot guarantee embedding.
  - Defer PDF glyph sharing because file size can be optimized separately
    once the text and artwork are correct.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> SvgExportFonts" as Fonts {
      {static} ~ <plain>**±**</plain> discover(): SvgExportFonts
      ~ <plain>**±**</plain> replacementFamilies(): List<String>
    }
    interface "<plain>**+**</plain> FontFileLocator" as Locator {
      + <plain>**+**</plain> locate(font: Font): Optional<Path>
    }
    class "<plain>**+**</plain> DirectoryFontFileLocator" as Directory {
      + <plain>**+**</plain> locate(font: Font): Optional<Path>
    }
    class "<plain>**+**</plain> JavaFontFileLocator" as JavaLookup {
      + <plain>**+**</plain> locate(font: Font): Optional<Path>
    }
  }
  Fonts --> Locator : select candidates for validation
  Locator <|.. Directory
  Locator <|.. JavaLookup
  @enduml
  ```

  - Read `-Dorg.freeplane.export.fontDiscovery=MODE` once per discovery
    instance, including the background replacement list. Use these exact
    values. An absent, unreadable or unknown value selects `DIRECTORY`.
    No mode modifies the source map or its saved settings.

    | Mode | How each physical face gets a candidate |
    | --- | --- |
    | `DIRECTORY` | Use the directory index. Never probe JDK internals. |
    | `JAVA` | Try Java only. A miss leaves this face unavailable. |
    | `AUTO` | Try Java first. On a miss use the directory index. |

  - Start with Java-visible faces. Skip logical and composite fonts as
    original candidates. For export, resolve requested faces and any
    selected replacement family on demand. The preference worker needs
    all eligible regular families, so it can encounter misses unrelated
    to the map. Give each discovery instance its own lazy directory
    index, built at most once. A successful direct lookup for one face
    stays valid if a different face later requires the index.
  - In the Java locator, resolve `sun.font.FontUtilities.getFont2D(Font)`
    and `sun.font.PhysicalFont.platName` reflectively. Guard class and
    member access, invocation, security and linkage failures. Treat missing
    members or denied access as unavailable for that instance. Null,
    non-file, relative, invalid, unreadable and mismatched paths are
    misses for the affected face. Never interpret a native font name as
    a relative path.
  - For an opt-in launch on Java 11–23, supply both
    `--add-opens=java.desktop/sun.font=ALL-UNNAMED` and
    `-Dorg.freeplane.export.fontDiscovery=AUTO` (or `JAVA`) to the JVM
    running Freeplane. Omit the opening on Java 8. Keep standard launches
    unchanged. With access denied, `AUTO` falls back to directories and
    `JAVA` reports a miss. No `--add-exports` for `sun.font` is needed.
  - Use the following locations for an explicitly enabled run or build.
    Choose the one that starts the application. Do not duplicate options
    in packaging steps, generated files or a second launcher layer.
    - Windows installer builds use `win.dist.gradle` in
      `jpackage_winapp_${javaRuntime}` for both GUI and console. macOS
      uses `mac.dist.gradle` in `jpackage_macosxapp_${architecture}` for
      both Intel and Apple silicon. In each app-image command, follow
      the Swing example with two `--java-options` entries, one for
      `--add-opens` and one for `java.desktop/sun.font=ALL-UNNAMED`.
      Supply the mode in its own `--java-options` entry.
    - Unix and Linux packages use `freeplane_framework/script/freeplane.sh`.
      Supply `JAVA_OPTS` for the invocation or use the existing Java 11+
      block for an opt-in build. Both final Java commands consume it.
      The Linux package links `/usr/bin/freeplane` to this script.
    - In `freeplane_framework/script/freeplane.bat`, put the options
      before `-jar` on a modular JVM. Arguments in `%*` go to Freeplane.
    - For Windows Launch4j runs use `freeplane_framework/launch4j/`
      and the matching `freeplane.l4j.ini` or `freeplaneConsole.l4j.ini`,
      one option per line. PortableApps uses
      `freeplane_framework/portableApps/portable.ini` for both files
      via `copyWindowsPortableInstallerFiles` in `win.dist.gradle`.
      For a dedicated modular-Java build, the alternative is a separate
      `<jre><opt>` entry per option in each of `freeplaneGui.lj4.xml`
      and `freeplaneConsole.lj4.xml` under `freeplane_framework/launch4j/`.
      Keep the shared Java 8 templates free of the opening.
    - In `freeplane_debughelper/build.gradle`, supply `jvmArgs` in
      `run` and `runDist`. Set them before the debug tasks copy arguments.
      Both `debug` and `debugDist` currently copy `run.allJvmArgs`.
    - For Eclipse set `org.eclipse.jdt.launching.VM_ARGUMENTS` under
      `freeplane_debughelper/eclipse/` in a local copy of
      `freeplane.launch`, `freeplane dist.launch`, `freeplane mac.launch`
      or `freeplane dist mac.launch`. In IntelliJ IDEA set `VM_PARAMETERS`
      in `freeplane.xml` or `freeplane_dist.xml` under
      `freeplane_debughelper/idea/runConfigurations/`.
    - For `freeplane_debughelper/msdos/freeplaneDebug.bat` use the Java
      command before `-jar` on a modular JVM. Leave `freeplaneDebugJDK.bat`
      alone because it explicitly invokes Java 8.
    - For direct Java launches supply JVM options before `-jar` or the
      main class. For embedded or headless use configure the host JVM
      before startup. `Launcher` runs Freeplane in that same process.
  - In `freeplane_plugin_svg/src/test/java/org/freeplane/plugin/svg/`
    pass the opening only to the enabled child JVM in
    `JavaFontFileLocatorTest.locatesTheFileUsedToCreateTheFont`. Keep
    both forks independent of inherited `JAVA_TOOL_OPTIONS`,
    `JDK_JAVA_OPTIONS` and `_JAVA_OPTIONS`. Leave compiler arguments,
    the Gradle daemon and shared test JVM settings unchanged.
  - Verify the candidate's PostScript identity before accepting the path.
    An exact Java path needs no directory disambiguation. Reject ambiguous
    directory matches. A known restriction, unsupported format or synthetic
    style makes the face ineligible in every mode. Never retry a rejected
    face through a different path to bypass those checks. Apply the same
    replacement and outline rules after lookup in all three modes.

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> SvgExportFonts" as Fonts {
      {static} ~ <plain>**±**</plain> discover(): SvgExportFonts
      ~ <plain>**±**</plain> findOriginal(requested: Font): Face
      ~ <plain>**±**</plain> findReplacement(family: String, style: int): Face
    }
    class "<plain>**=**</plain> SvgExportFonts.Face" as Face {
      ~ <plain>**=**</plain> javaFont: Font
      ~ <plain>**=**</plain> bytes: byte[]
      ~ <plain>**=**</plain> format: String
    }
    class "<plain>**±**</plain> SvgExportText" as Text {
      {static} ~ <plain>**+**</plain> forPdf(\nshapes: boolean,\nreplacementFamily: String\n)\n: SvgExportText
      ~ <plain>**=**</plain> resolve(requested: Font): Font
      ~ <plain>**+**</plain> canExportAsText(font: Font, text: String): boolean
      ~ <plain>**=**</plain> fontFaces(): Map<String, Face>
    }
    class "<plain>**±**</plain> ExportVectorGraphic.SVGExportGraphics2D" as Graphics {
      + <plain>**±**</plain> drawString(text: String, x: float, y: float): void
      + <plain>**±**</plain> drawString(\ntext: AttributedCharacterIterator,\nx: float,\ny: float\n)\n: void
      + <plain>**±**</plain> drawGlyphVector(\nglyphs: GlyphVector,\nx: float,\ny: float\n)\n: void
    }
  }
  Graphics --> Text : choose text or artwork per run
  Text --> Fonts : original or replacement font
  Fonts ..> Face : validate when requested
  @enduml
  ```

  - The directory index combines system and classpath files with
    `lib/fonts` under `java.home` when present. Index each file's metadata
    once and reuse it for matching and validation.
    On Windows add `%LOCALAPPDATA%\Microsoft\Windows\Fonts`. On Linux
    add `$XDG_DATA_HOME/fonts`, using `~/.local/share/fonts` if the data
    home is absent, empty or relative. Preserve macOS discovery. Skip a
    missing or invalid Windows base. Only use absolute, readable font
    directories. Skip inaccessible entries without losing other sources.
    Never fall back to listing the base directory itself.
  - Retain normalized path deduplication, Java availability, style and
    embedding checks. For both locators inspect headers
    for standalone candidates, skip collections and fully load only faces
    requested for original or replacement resolution. Revalidate their
    bytes once per export. Keep the existing background preference list
    and SVG output modes. Only the pool of eligible faces changes for SVG.
  - Keep `org.freeplane.plugin.svg.export.svg.replacement_font` and the
    empty default. Label it **Replacement font for SVG and PDF** under
    Preferences → Environment → Export. Update the existing unavailable
    family message and translation resources. Keep property files in
    the project encoding and run `gradle format_translation` after edits.
    Preserve the stored value until explicitly changed or cleared.
    **SVG text output** remains specific to SVG. The PDF shapes checkbox
    still defaults to off.

  ```plantuml
  @startuml
  participant ExportPdf
  participant SvgExportText
  participant MapViewExportCapture
  participant PdfExportFonts
  participant PdfFontTranscoder
  ExportPdf -> ExportPdf : snapshot PDF settings and current view
  alt shapes off
    ExportPdf -> SvgExportText : discover faces and validate replacement font
    ExportPdf -> MapViewExportCapture : print with resolver
    MapViewExportCapture -> SvgExportText : resolve before layout
    MapViewExportCapture --> ExportPdf : selectable text and outlines, view restored
  else shapes on
    ExportPdf -> MapViewExportCapture : print original layout without resolver
    MapViewExportCapture --> ExportPdf : outlines only, view restored
  end
  group PDF worker
    ExportPdf -> PdfExportFonts : configure only used faces
    ExportPdf -> PdfFontTranscoder : write temporary PDF
    opt selectable text
      PdfFontTranscoder -> PdfExportFonts : verify bindings before painting
    end
    PdfFontTranscoder --> ExportPdf : complete PDF
    ExportPdf -> PdfExportFonts : verify embedded programs
    ExportPdf -> ExportPdf : publish only after successful checks
  end
  @enduml
  ```

  - Capture the current map on the Swing event dispatch thread with
    `capturePrinting`, using the existing bounds translation, point
    conversion and 19,200-unit dimension limits. Restore the view and
    cursor on success and failure. Transfer only captured artwork, face
    data and settings to the worker. Dispose graphics after capture.
    Use one export-scoped `SvgExportText` for both modes. Keep the PDF
    mode on that instance so child graphics apply the same rules.
  - With shapes off, a saved unavailable family stops export before
    capture. Report `svg_replacement_font_unavailable` with the family
    and the updated control label. Reuse SVG's exact face selection,
    including the regular fallback for an unavailable replacement style.
    Resolve replacements before measuring plain text and HTML.
  - For PDF, require a resolved face and `Font.canDisplayUpTo` returning
    `-1` for the actual run. Keep Swing's positions for bidirectional,
    already shaped, forced-outline and unsupported runs. Preserve missing
    glyphs as painted. Avoid a second replacement after layout. Keep
    eligible neighboring runs selectable where Swing supplies text.
    Preserve line breaks and avoid new clipping or overlap. Selectable
    text may differ in individual glyph positions within those bounds.
  - With shapes on, ignore even an unavailable replacement and skip
    discovery. Render original plain and attributed map text through
    `TextLayout`. Stroke residual SVG artwork text with `KEY_STROKE_TEXT`.
    In both modes use existing SVG glyph definitions for intermediate
    outlines only. Skip invisible spaces. For a visible glyph without
    an outline, report `pdf_glyph_has_no_outline` with font and glyph
    number and abort. Keep the SVG image fallback unchanged.

  ```plantuml
  @startuml
  set separator none
  package org {
    package freeplane.plugin.svg {
      class "<plain>**±**</plain> ExportPdf" as Export {
        + <plain>**±**</plain> export(branches: List<NodeModel>, chosenFile: File): void
        - <plain>**±**</plain> createPdfTranscoder(\nfonts: PdfExportFonts,\nshapes: boolean\n)\n: PDFTranscoder
        {static} - <plain>**-**</plain> createFontConfiguration(): DefaultConfiguration
        # <plain>**-**</plain> createGeneratorContext(\ndomFactory: Document\n)\n: SVGGeneratorContext
      }
      class "<plain>**+**</plain> PdfExportFonts" as Fonts {
        ~ <plain>**+**</plain> PdfExportFonts(faces: Map<String, Face>, directory: Path)
        ~ <plain>**+**</plain> configuration(): Configuration
        ~ <plain>**+**</plain> verifyBindings(fontInfo: FontInfo): void
        ~ <plain>**+**</plain> verifyEmbeddedFaces(pdf: Path): void
      }
      class "<plain>**+**</plain> PdfFontTranscoder" as Transcoder {
        + <plain>**+**</plain> createBridgeContext(version: String): BridgeContext
      }
    }
    package apache {
      package fop {
        package svg {
          class "<plain>**=**</plain> PDFTranscoder" as Fop
        }
        package fonts {
          class "<plain>**-**</plain> FontDetectorFactory" as Override {
            {static} + <plain>**-**</plain> createDefault(): FontDetector
            {static} + <plain>**-**</plain> createDisabled(): FontDetector
          }
        }
      }
      package pdfbox.pdmodel {
        class "<plain>**=**</plain> PDDocument" as Document
      }
    }
  }
  Fop <|-- Transcoder
  Export ..> Transcoder : transcode captured artwork
  Export ..> Fonts : configure and verify
  Transcoder --> Fonts : check actual FOP bindings
  Fonts ..> Document : inspect embedded programs
  @enduml
  ```

  - Disable FOP auto-detection in both modes, including an empty face
    set. Remove the plugin's obsolete `FontDetectorFactory` override
    and PDF's Batik font embedding override. Preserve FOP's library
    classes. Emit neither CSS font data nor SVG font elements for PDF.
  - Give each face used by selectable text one alias. Use normal style
    and weight 400 for that alias in both the intermediate SVG and the
    FOP triplet. Use the actual styled face bytes. Write the validated
    bytes to private per-export files without reopening installed paths.
    Generate escaped `embed-url` and `font-triplet` entries using
    `DefaultConfigurationBuilder` with full embedding, including fonts
    that prohibit subsetting. Do not bind unused or outlined faces.
  - At bridge creation, check each alias in the actual FOP font table.
    Load the binding and verify the source and PostScript identity.
    Check the completed document for the expected embedded font programs,
    including descendant fonts. Reject absent, empty or mismatched
    programs. Report `pdf_font_embedding_failed` with the face on any
    binding or embedding failure. Verify individual runs in tests.
  - Transcode, verify and publish off the event dispatch thread. Stage
    the PDF beside the destination, close it before inspection and
    atomically replace the destination only on success. On capture,
    transcode, verification or publication failure, preserve any
    existing file and report the error on the event dispatch thread.
    Clean temporary files and font data on every exit.
  - Package `org.apache.pdfbox:pdfbox:3.0.3` alongside the matching
    FontBox and PDFBox IO libraries. Verify Java 8 compatibility and
    OSGi loading. Use the bundled Gentium fixture and add unmodified
    Inter Regular and Italic OpenType/CFF test resources with provenance,
    copyright and OFL 1.1 text. Keep the issue archive out of the build.
    Verify actual font use, extraction and rendered layout for both
    font formats before accepting the PDF path. If FOP cannot preserve
    them, stop and revisit the design before changing fallback rules.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `org.freeplane.plugin.svg.JavaFontFileLocatorTest`
      - **+** `locatesTheFileUsedToCreateTheFont`: use a known fixture
        loaded by file. In a forked JVM with access enabled, verify
        the actual file identity on a supported OpenJDK runtime. On
        Java 17+ repeat with the package closed and expect a safe miss.
      - **+** `treatsUnavailableInternalsAndNonPathsAsMisses`: simulate
        missing members, linkage failures, denied access, composite faces,
        null, native names, invalid paths and inaccessible files.
    - **±** `org.freeplane.plugin.svg.SvgExportFontsTest`
      - **+** `usesDirectoryLookupByDefault`: unset, invalid, unreadable
        and explicit directory settings find a runtime-only fixture
        without invoking the reflective locator.
      - **+** `javaOnlyLookupNeverScansDirectories`: exercise matching
        and missing Java paths for original faces and replacement families.
        No directory enumeration occurs even if reflection is unavailable.
      - **+** `automaticLookupBuildsTheDirectoryIndexOnlyOnAMiss`:
        verify zero scans for all hits and one for multiple misses,
        including a mismatched file and inaccessible internals. Verify
        exact direct matches survive later ambiguous directory entries.
      - **+** `appliesEmbeddingRestrictionsInEveryMode`: verify a
        restricted, unsupported or synthetic face remains ineligible
        even when another file with the same name is present. Exercise
        the preference list and actual replacement selection.
      - **+** `discoversFacesInTheCurrentUsersFontDirectory`: use
        temporary Windows and Linux directory trees, supplied environment
        values and Java faces. Exercise system and classpath candidates
        alongside the new directories. Check Linux overrides and fallback,
        unchanged macOS sources, the replacement list and exact face
        resolution. Ignore fonts beside the font directory.
      - **+** `keepsSystemFontsWhenUserFontsAreInaccessible`: absent,
        invalid and denied paths leave existing sources usable. Deduplicate
        repeated paths. Reject conflicting files with the same PostScript
        name across sources.
      - **=** `readsFullBytesOnlyForTheRequestedFace`: discovery reads
        metadata and repeated requests reuse the validated face.
      - **=** `rejectsAFileThatChangesAfterDiscovery`: recheck rights
        before loading a face.
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **+** `embedsUserFontsInBothSvgFormats`: with a fixture available
        only in a simulated user fonts directory, verify the embedded
        program used by the label in SVG and Dynamic SVG (HTML).
        Keep original line breaks. Supply all sources explicitly so
        tests never enumerate host fonts.
    - **+** `org.freeplane.plugin.svg.ExportPdfTest`
      - **+** `embedsTheUserInstalledFaceThatPaintsTheLabel`: exercise
        default PDF export through actual print capture and FOP. Present
        a Java-visible standalone TrueType face only in the temporary
        Windows user fonts directory. Wait for publication. Extract a
        unique regular label and inspect its text operations and decoded
        embedded program. Require the fixture's PostScript name and
        selectable text. Times, paths alone or an unused font resource
        fail this regression for #2998.
      - **+** `loadsOnlyTheFacesNeededByTheMap`: with no replacement,
        provide a used face and unrelated fixtures. Verify at most one
        directory pass, no full reads of unrelated files, no FOP scan
        and only the used program embedded. Change the source file after
        capture and confirm the original validated bytes are embedded.
      - **+** `embedsTheSameFaceAcrossLookupModes`: exercise each mode
        with a matching direct and indexed fixture. Repeat with access
        denied. Verify automatic mode still embeds through the directory
        and Java-only mode preserves outlines with no replacement saved.
      - **+** `embedsTheOriginalFaceAndKeepsTextSelectable`: export
        supported standalone TrueType and OpenType/CFF faces with shapes
        off. Use distinct text in regular and styled faces in the
        same PDF. Match each extracted run to the embedded font
        program it actually uses and verify its layout and print size.
        Check full embedding for a face with subsetting prohibited.
        Selecting **Use installed fonts** in **SVG text output** does
        not disable PDF embedding.
      - **+** `laysOutTheReplacementBeforeWritingSelectableText`:
        export text in a composite or non-embeddable font with a saved
        replacement and shapes off. Verify the line breaks and that
        the text fits the layout with the replacement without clipping
        or overlap, including HTML with explicit fonts. Check the
        extracted text uses the embedded replacement face.
      - **+** `outlinesIneligibleFontsWhenNoReplacementIsSelected`:
        with shapes off, composite and non-embeddable fonts retain the
        shapes and positions Swing painted. Eligible text beside them
        remains selectable and uses its original face.
      - **+** `outlinesARunThatTheSelectedFaceCannotDisplay`: exercise
        an eligible original face and a replacement face with missing
        glyphs. Verify Swing's outlines and line breaks are preserved.
        Another run in the same PDF using the face stays selectable.
      - **+** `outlinesAllTextWhenShapesAreEnabled`: even with eligible
        original faces and a saved replacement, PDF retains the
        original layout, emits no selectable map text, and embeds no
        font for map text. An unavailable saved replacement does not
        prevent this export. Check neither discovery path runs.
      - **+** `rejectsUnavailableReplacementWhenShapesAreDisabled`:
        report the family and how to change or clear it, retain the
        saved value, and leave the destination untouched.
      - **+** `rejectsAnUnusableFopFontBinding`: if an alias cannot
        load the exact selected face in FOP, report which face failed
        and leave the destination untouched instead of substituting.
      - **+** `rejectsAnUnembeddedFaceAfterFopAcceptsItsBinding`:
        detect a missing, empty or mismatched font program in the
        completed PDF even when the font binding succeeds. Report the
        expected face and leave the destination untouched.
      - **+** `keepsTheSettingsChosenAtExportStart`: change preferences
        between capture and transcode. Verify the original choices govern
        the file and the next export uses the new choices.
      - **+** `preservesOutlinedMapArtwork`: compare Swing placements and
        rendered PDF for right-to-left HTML, attributes, tags, connector
        labels, clipping and colors. Check current root, folding, filter,
        excluded text, page boxes, existing links and non-text artwork.
      - **+** `keepsTheViewAndDestinationWhenPdfExportFails`: induce
        capture, transcode and publication failures. Preserve the map,
        settings and destination. Check view restoration and temporary
        file cleanup after success and failure.
      - **+** `reportsVisibleGlyphsWithoutAnOutline`: use a font known
        to paint a glyph without an outline. Report the font and glyph,
        preserve the destination and accept invisible spaces. A runtime
        without a suitable font leaves the visible case unverified.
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
        Verify both PDF settings leave Batik font embedding off and
        retain existing SVG behavior.
      - **=** `sharesGlyphPathsWithoutChangingPlacements`: intermediate
        SVG definitions preserve positions.
  - **Manual tests:**
    - On Windows, repeat the #2998 desktop export with Inter 18pt Medium
      installed only for the current user, using the attached map and an
      isolated profile. Compare normal labels with the editor, search
      for them and check the embedded face. Check synthetic styles by
      appearance. Enable shapes and verify the same layout without
      selectable map text. Restore the initial font installation.
    - Compare the three modes on Windows, Linux and macOS where available.
      Within each comparison keep the runtime, map, profile and font set
      fixed. Record access flags, face coverage, directory scans, elapsed
      time and sampled allocations. Separate the startup preference worker
      from cold and warm exports through publication. Include the old
      exporter as a baseline and identify untested platforms.
- **Implementation notes:**
  - **Tradeoffs:**
    - PDFBox can expose the full OpenType program through either
      `FontFile2` or `FontFile3`. Compare the decoded stream with the
      captured bytes so that a matching font name alone cannot hide a
      substituted or truncated program. This costs a temporary byte
      array for each program as it is verified.
