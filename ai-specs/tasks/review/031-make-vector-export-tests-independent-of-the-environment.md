# Task: Make vector export tests independent of the environment

- **Task Identifier:** 2026-12-29-vector-tests
- **Scope:** Make SVG and PDF export checks reproducible across developer
  machines and CI. Verify decisions directly and reserve integration
  workflows for behavior that requires a real export or browser.
- **Motivation:** The same build can exercise different cases depending
  on installed fonts. Some checks require an entire export to verify one
  decision, and an expected preference fallback produces a severe log.
- **Constraints:** Refactor before testing hard-to-reach logic. Preserve
  meaningful coverage and export behavior. Never silence diagnostics or
  count skipped cases as coverage. Keep browser execution opt-in and
  headless. Map restoration and Javadoc are outside this task.
- **Briefing:** The SVG plugin supplies static SVG, dynamic SVG and PDF
  export. Its regular Java tests can use bundled fonts and offscreen
  rendering. Selenium runs separately against local files.
- **Analysis:**
  - Keep checks that need rendered output at the export boundary because
    the selected font alone does not establish what readers can see.

## Subtask: Resolve unknown SVG text output before displaying preferences

- **Status:** review
- **Scope:** Give preferences and export the same fallback for unknown
  SVG text output. Check the decision without Swing, and retain coverage
  of the preference control and both SVG exports.
- **Motivation:** A supported fallback should not pass an invalid value
  to the combo box or rely on the order of its choices.
- **Scenario:** The saved SVG text output is not recognized. Preferences
  show the installed fonts choice. Export with the same setting produces
  text without embedded fonts, even before preferences have been opened.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources.components {
      class ComboProperty {
        +setValue(value: String): void
      }
    }
    package plugin.svg {
      class SvgTextOutputProperty
      enum SvgTextOutput {
        {static} ~fromPreferences(resources: ResourceController): SvgTextOutput
      }
      SvgTextOutputProperty ..> SvgTextOutput : choices
    }
    ComboProperty <|-- SvgTextOutputProperty
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant OptionPanel
  participant ComboProperty
  participant SvgExportText
  participant SvgTextOutput
  OptionPanel -> ComboProperty : unrecognized setting
  ComboProperty -> ComboProperty : log severe and select first item
  SvgExportText -> SvgTextOutput : read same setting
  SvgTextOutput --> SvgExportText : USE_INSTALLED_FONTS
  @enduml
  ```

  Both startup preferences and file import set the control value. Import
  skips an absent key unless the old embedding checkbox is present.
  The exporter catches an invalid enum name. The existing unknown-value
  case opens a preferences panel and writes two files to verify fallback.
  README, the build guide and the architecture decisions do not define
  this setting. No project glossary was found.
- **Analysis:**
  - Resolve the value in the SVG plugin because only that plugin knows
    which choice to use. Leave generic combo box diagnostics intact.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane {
    package core.resources.components {
      class "<plain>**=**</plain> ComboProperty" as ComboProperty {
        + <plain>**=**</plain> setValue(value: String): void
      }
    }
    package plugin.svg {
      class "<plain>**±**</plain> SvgTextOutputProperty" as SvgTextOutputProperty {
        + <plain>**+**</plain> setValue(value: String): void
      }
      enum "<plain>**±**</plain> SvgTextOutput" as SvgTextOutput {
        {static} ~ <plain>**±**</plain> fromPreferences(resources: ResourceController): SvgTextOutput
        {static} ~ <plain>**+**</plain> fromValue(value: String): SvgTextOutput
      }
      SvgTextOutputProperty ..> SvgTextOutput : resolve choice
    }
    ComboProperty <|-- SvgTextOutputProperty
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant SvgTextOutputProperty as control
  participant SvgTextOutput as output
  participant ComboProperty as combo
  participant SvgExportText as export
  control -> output : resolve saved or imported value
  output --> control : recognized choice or USE_INSTALLED_FONTS
  control -> combo : select resolved name
  export -> output : resolve current preference
  output --> export : same choice
  @enduml
  ```

  Match enum names exactly, without trimming, case conversion or throwing
  for unknown input. Use the existing fallback for null and empty values.
  Do not rewrite preferences on read. Keep defaults, legacy migration and
  absent keys in imported files unchanged. No general logging changes.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **+** `SvgTextOutputTest`
      - **+** `recognizesEachSavedChoice`: each exact name selects that
        choice without Swing or resource setup.
      - **+** `usesInstalledFontsForMissingOrUnknownValues`: null, empty,
        unknown, padded and case-changed names select installed fonts.
    - **±** `SvgReplacementFontPropertyTest`
      - **±** `loadsSvgTextOutputFromSettingsFiles`: an unknown current
        value overrides the old checkbox and selects installed fonts.
        Preserve the current, legacy and unrelated-file checks.
      - **±** `usesInstalledFontsForAnUnknownSvgTextOutput`: export static
        and dynamic SVG without opening preferences or discovering fonts.
        Both contain text without embedded fonts. Verify the control also
        selects installed fonts without sending invalid input to Swing.
      - **=** `savesEachSvgTextOutputWithoutChangingTheReplacement`:
        preserve each supported choice and the replacement preference.
- **Implementation notes:**
  - **Tradeoffs:**
    - Exercise the choice directly after export. Opening the entire
      preferences panel with a mock resource controller depends on
      earlier initialization of the reset icon font. Settings import
      still exercises the panel with real application resources.

## Subtask: Exercise glyphs without outlines on every test machine

- **Status:** review
- **Scope:** Replace installed emoji font searches and assumptions with
  deterministic coverage of visible glyphs without outlines, whitespace,
  SVG image preservation, encoding failure and PDF rejection.
- **Motivation:** Machines without a matching font skip checks for missing
  artwork and damage to an existing export.
- **Briefing:** The vector exporter uses the glyph code to paint pixels
  when there is no outline. A space can have neither an outline nor
  visible pixels.
- **Research:**

  ```plantuml
  @startuml
  participant "Vector export" as export
  participant "Java font" as font
  participant "SVG output" as svg
  export -> font : read glyph outline
  alt empty outline
    export -> font : paint by glyph code and position
    alt no visible pixels
      export -> export : continue
    else PDF with visible pixels
      export -> export : report font and glyph code
    else SVG with visible pixels
      export -> svg : place painted image
    end
  else nonempty outline
    export -> svg : reuse path
  end
  @enduml
  ```

  Four checks use `findPathlessGlyph` to scan installed fonts for an emoji.
  The PDF suite already exercises the same rejection with a real letter
  and a substituted empty outline. The SVG tests also compare captured
  pixels, placement, clipping and opacity against Java painting. The build
  guide and README require no specific emoji font or font installation.
- **Analysis:**
  - Control only the absence of an outline because using real font data
    still exercises glyph reconstruction, painting and encoding.
- **Design:**

  ```plantuml
  @startuml
  participant "Bundled Gentium" as font
  participant "Java painting" as reference
  participant "Vector export" as export
  font -> reference : positioned letter
  font -> export : same letter with empty outline
  alt SVG
    export -> reference : compare decoded image at its position
  else PDF
    export -> export : distinguish visible letter from space
  end
  @enduml
  ```

  Refactor the PDF setup into shared test infrastructure in `TestFonts`.
  Load the bundled font without registering it. Preserve all real glyph
  data except the outline in the input passed to the exporter. Use the
  original vector for reference painting. Remove the search, assumptions
  and duplicate PDF rejection case. Leave production code unchanged.
  This covers the export decision, not a platform's color emoji support.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `ExportVectorGraphicTest`
      - **±** `preservesVisibleGlyphsWithoutOutlinesAsImages`: compare
        decoded and rendered pixels including position, clip and opacity.
      - **=** `keepsSpacesWithoutAddingPaths`: leave the next glyph in
        position without embedding an image or path for whitespace.
    - **±** `SvgExportFontLayoutTest`
      - **±** `exportsVisibleGlyphsWithoutOutlinesAsEmbeddedImages`:
        verify both SVG exports and both output modes against real pixels.
      - **±** `leavesDestinationUnchangedWhenAGlyphImageCannotBeEncoded`:
        verify encoding attempts, cause, font and destination preservation
        with and without a previous file.
    - **±** `ExportPdfTest`
      - **±** `stopsPdfCaptureWhenAnEmptyOutlinePaintsPixels`: accept
        whitespace, then report the PDF failure, font and glyph code
        for the visible letter.
      - **-** `reportsVisibleGlyphsWithoutAnOutline`: folded into the
        preceding case without requiring an installed emoji font.

## Subtask: Check PDF font decisions without unnecessary map exports

- **Status:** review
- **Scope:** Review the PDF cases, isolate decisions that do not need a
  map or PDF, and verify those at the narrowest meaningful boundary.
  Keep integration checks for actual PDF contents and export effects.
- **Motivation:** A map, a rendering pass and a PDF reader obscure the
  cause of a failure when the decision can be observed directly.
- **Briefing:** `ExportPdf` captures the map before a worker publishes
  the PDF. `SvgExportFonts` locates faces. `SvgExportText` decides which
  runs can remain selectable.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class ExportPdf {
      +ExportPdf()
      ~ExportPdf(worker: Executor)
      +export(branches: List<NodeModel>, chosenFile: File): void
    }
    class SvgExportText {
      {static} ~forPdf(\nshapes: boolean,\nreplacementFamily: String\n)\n: SvgExportText
      ~canExportAsText(font: Font, text: String): boolean
    }
    class SvgExportFonts {
      {static} ~discover(): SvgExportFonts
    }
    ExportPdf --> SvgExportText : PDF settings
    SvgExportText --> SvgExportFonts : conditional discovery
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant ExportPdf
  participant SvgExportText
  participant SvgExportFonts
  participant "PDF worker" as worker
  ExportPdf -> SvgExportText : shapes and replacement
  opt selectable text
    SvgExportText -> SvgExportFonts : discover
  end
  ExportPdf -> ExportPdf : capture artwork and used faces
  ExportPdf -> worker : publish captured data
  @enduml
  ```

  Of 23 PDF cases, the lookup matrix alone writes six PDFs. Direct
  catalog coverage already checks automatic hits and fallback, directory
  isolation, Java-only misses and lazy reads. The Java-only hit checks
  presence, not the bytes. The missing-glyph PDF case also verifies ink
  and extraction, but only after drawing and publishing.

  Map capture replaces a static method by matching its name. Several
  drawing cases also intercept discovery and construct a map without
  printing it. The user font regression for #2998 needs the actual program
  used for selectable text. Collections, permissions, styles, positioning,
  CFF name collisions, layout, staging, failure recovery and preservation
  of map artwork all have observable output or side effects. The README
  and build guide specify no change to font lookup or test invocation.
- **Analysis:**
  - Keep direct lookup permutations separate from publication because
    only the resulting face or its absence reaches the PDF writer.
  - Supply discovery lazily because shapes must bypass discovery and
    the worker must not search for fonts after capture.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**±**</plain> ExportPdf" as ExportPdf {
      + <plain>**±**</plain> ExportPdf()
      ~ <plain>**±**</plain> ExportPdf(\nworker: Executor,\ndiscoverFonts: Supplier<SvgExportFonts>\n)
      + <plain>**±**</plain> export(branches: List<NodeModel>, chosenFile: File): void
    }
    class "<plain>**±**</plain> SvgExportText" as SvgExportText {
      {static} ~ <plain>**±**</plain> forPdf(\nfonts: SvgExportFonts,\nreplacementFamily: String\n)\n: SvgExportText
      {static} ~ <plain>**+**</plain> forPdfShapes(): SvgExportText
      ~ <plain>**=**</plain> canExportAsText(font: Font, text: String): boolean
    }
    class "<plain>**=**</plain> SvgExportFonts" as SvgExportFonts {
      {static} ~ <plain>**=**</plain> discover(): SvgExportFonts
    }
    ExportPdf --> SvgExportFonts : supply on demand
    ExportPdf --> SvgExportText : choose PDF mode
    SvgExportText --> SvgExportFonts : resolve faces
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant ExportPdf
  participant SvgExportFonts
  participant SvgExportText
  participant "PDF worker" as worker
  alt shapes
    ExportPdf -> SvgExportText : outlines only
  else selectable text
    ExportPdf -> ExportPdf : read replacement
    ExportPdf -> SvgExportFonts : discover once
    ExportPdf -> SvgExportText : use catalog and replacement
  end
  ExportPdf -> ExportPdf : capture artwork and used faces
  ExportPdf -> worker : publish captured data
  @enduml
  ```

  Preserve the public construction path with real discovery and the
  existing background worker. Replace the internal constructor rather
  than keeping an unused overload. Keep replacement validation, settings
  timing and failure reporting intact. Shapes ignore the saved replacement.
  Update all factory callers. Do not change SVG behavior, lookup order,
  permissions, subsetting, layout or publication.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `SvgExportFontsTest`
      - **=** `usesAutomaticLookupByDefault`: direct and directory
        fallback produce the expected face bytes.
      - **=** `explicitDirectoryLookupSkipsJava`: no Java probe.
      - **±** `javaOnlyLookupNeverScansDirectories`: check the exact
        face bytes on success and absence on a miss.
      - **+** `keepsOnlyDisplayablePdfRunsSelectable`: original and
        replacement faces accept supported text but reject a run with
        a missing character, without map setup or PDF generation.
    - **±** `ExportPdfTest`
      - **-** `embedsTheSameFaceAcrossLookupModes`: move the hit matrix
        to direct lookup checks; retain PDF differences below.
      - **+** `embedsOnAutomaticFallbackButOutlinesOnJavaOnlyMiss`:
        AUTO embeds the matching program and JAVA produces visible
        outlines without selectable text or font resources.
      - **±** `embedsTheUserInstalledFaceThatPaintsTheLabel`: preserve
        the Windows directory regression, unaffected by SVG output mode.
      - **±** `outlinesAllTextWhenShapesAreEnabled`: render HTML as
        outlines with no discovery, selectable text or font resources.
      - **=** `keepsTheSettingsChosenAtExportStart`: a later export
        ignores an unavailable replacement in shapes mode.
      - **±** `embedsTheOriginalFaceAndKeepsTextSelectable`: preserve
        regular and italic programs, print size, artwork and extraction.
      - **±** `outlinesIneligibleFontsWhenNoReplacementIsSelected`:
        verify logical font ink and embedded physical text.
      - **±** `preservesThePhysicalFaceForPlainAndBoldRequests`:
        preserve ink and the same face with or without subsetting.
      - **±** `keepsSyntheticStylesSelectableWithOneEmbeddedFace`:
        retain selectable styles, positioning and ink differences.
      - **±** `outlinesARunThatTheSelectedFaceCannotDisplay`:
        retain mixed-run extraction and visible outlined text.
      - **±** `stopsPdfCaptureWhenAnEmptyOutlinePaintsPixels`:
        retain the visible glyph rejection with the shapes factory.
      - **=** `loadsOnlyTheFacesNeededByTheMap`: one directory scan,
        no unrelated full reads or worker scan, captured bytes survive.
      - **=** `rejectsUnavailableReplacementWhenShapesAreDisabled`:
        report failure without publication or destination changes.
    - **±** `SvgReplacementFontPropertyTest`
      - **±** `usesOneSavedReplacementForSvgAndPdf`: both exports honor
        the saved family and clearing it.

## Subtask: Consolidate related browser checks for exported text

- **Status:** review
- **Scope:** Review synthetic emphasis and static SVG font subsetting
  alongside text selection in the existing headless Firefox workflow.
  Share sessions where the same interaction is being verified. Preserve
  distinct rendering checks and keep the build guide accurate.
- **Motivation:** Two additional font cases each start another browser
  even though they also inspect selectable local text.
- **Briefing:** The opt-in suite uses Selenium to open local exports in
  headless Firefox. Static SVG and dynamic HTML have different selection
  controls and different boundaries for their text.
- **Research:**

  ```plantuml
  @startuml
  participant Freeplane
  participant "Local exports" as files
  participant "Headless Firefox" as browser
  Freeplane -> files : styled lines in SVG and HTML
  files -> browser : session 1, check synthetic emphasis
  Freeplane -> files : full and subset SVG
  files -> browser : session 2, check multiline layout
  Freeplane -> files : text, full and subset HTML, clipped glyphs
  files -> browser : session 3, check selection and layout
  @enduml
  ```

  `DynamicSvgBrowserTest` has eight workflows. Two independently prepare
  the same two-line label. Static bounds exclude a whitespace-only span
  but still compare its geometry. Dynamic containment includes that span.
  The emphasis case uses the same bundled font and the regular suite's
  sample exporter. It leaves HTML without checking page errors.
  The build guide lists all eight workflows. The README does not list
  individual tests.
- **Analysis:**
  - Share a session for local selectable text because the files differ
    but the reader interaction and font setup are the same.
  - Retain separate selection actions because the interactive viewer
    must not pan during selection.
- **Design:**

  ```plantuml
  @startuml
  participant Freeplane
  participant "Local exports" as files
  participant "Headless Firefox" as browser
  group One session with bundled Gentium
    Freeplane -> files : shared glyphs and synthetic styles
    files -> browser : select text and inspect styles in both formats
    Freeplane -> files : one multiline map in SVG and HTML
    loop Each format
      files -> browser : compare full and subset fonts
      browser -> browser : check selection, bounds and glyph positions
    end
    files -> browser : inspect HTML fallback and clipped glyphs
  end
  @enduml
  ```

  Reuse one temporary font file. Export both multiline samples from
  the same configured map, release it and compare each subset with its
  own full-font control. Share font readiness and geometry collection.
  Compare rendered bounds in viewport coordinates with no new tolerance.
  Retain the distinct whitespace rules, glyph data and selection checks.
  Identify the file and style on failure and check local rendering after
  dynamic interactions. Keep the other five sessions, teardown, Gradle
  isolation and the exporter unchanged.
  - **Living documents:** Update `ai-specs/how-to-build.md` for developers
    to describe six workflows, the shared text checks and how to select
    that workflow directly.
- **Test specification:**
  - **Automated tests:**
    - **±** `DynamicSvgBrowserTest`
      - **±** `readsTextAndSharedGlyphsLocally`: retain selectable text,
        local references, clipped glyphs, inactive scripts, full and
        subset HTML geometry and failed-font fallback. Check plain, bold,
        italic and bold italic selection, stroke, shear, origins, baselines
        and character positions in both formats. Compare static full and
        subset font and file sizes, lines, selection, text bounds, lengths
        and per-character geometry. Check page errors on each HTML file.
      - **-** `keepsSyntheticEmphasisSelectableInBothSvgExports`: move
        style and selection checks into the shared text workflow.
      - **-** `keepsStaticSvgTextAlignedWithTheFullFontExport`: move the
        static comparison into the same workflow.
  - **Automated checks:**
    - `browserTest` discovers six independent headless workflows and is
      not selected by the regular SVG test task.
- **Implementation notes:**
  - **Interpretations:**
    - For static SVG, check containment using the selectable text range
      in viewport coordinates. Firefox can report an element rectangle
      that extends beyond the node even when all painted pixels fit.
      Keep the element rectangle in the full and subset font comparison.
