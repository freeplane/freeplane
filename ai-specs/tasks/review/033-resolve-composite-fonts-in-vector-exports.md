# Task: Resolve composite fonts in vector exports

- **Task Identifier:** 2026-12-29-composite-fonts
- **Scope:** Preserve the physical face selected for Swing HTML text in
  static SVG, Dynamic SVG (HTML) and PDF. Prefer Java's physical file and
  face identity. Recover a unique full-name match when direct resolution
  is unavailable and directory lookup is enabled.
- **Motivation:** A map can look correct in Freeplane yet lose its
  typography on export. A replacement can change line breaks and glyph
  widths. With no replacement the affected labels lose selectable text.
- **Scenario:** A reader opens an exported map on another machine. The
  root still uses Segoe Print, the first “Projekte” label uses Inter Semi
  Bold and the project label uses SimHei. The reader can select and copy
  all three. With Arial configured as the replacement, ordinary SansSerif
  text uses Arial. Clearing the replacement keeps the three original
  faces and leaves unresolved text as outlines.
- **Constraints:** Keep Java 8 source compatibility, dependencies, launcher
  options, discovery preferences and embedding restrictions. Preserve
  collection support, macOS name correction, synthetic styles, missing
  glyph handling and the existing subsetting rules. Exclude support for
  the `meta` table, per-glyph fallback across composite slots and changes
  to installed-font or shapes output.
- **Briefing:** The `freeplane_plugin_svg` module selects fonts before
  measuring labels. `SvgExportText` shares this choice across all three
  exporters. A Swing composite font can use several physical faces.
  Slot zero identifies its primary face. Logical families such as
  SansSerif have their own replacement policy.
- **Research:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class SvgExportText {
      ~ resolve(Font): Font
    }
    class SvgExportFonts {
      ~ findOriginal(Font): Face
      ~ findReplacement(String, int): Face
    }
    interface FontFileLocator {
      + locate(Font): Optional<Path>
    }
    class JavaFontFileLocator {
      + locate(Font): Optional<Path>
    }
    interface "JavaFontFileLocator.FontPath" as Reader {
      + read(Font): String
    }
    class DirectoryFontFileLocator {
      + locate(Font): Optional<Path>
    }
    SvgExportText --> SvgExportFonts : selects face
    SvgExportFonts --> FontFileLocator : looks up inventory font
    FontFileLocator <|.. JavaFontFileLocator
    FontFileLocator <|.. DirectoryFontFileLocator
    JavaFontFileLocator --> Reader : reads platName
  }
  @enduml
  ```

  ```plantuml
  @startuml
  participant ScaledStyleSheet as HTML
  participant SvgExportText as Text
  participant SvgExportFonts as Fonts
  participant JavaFontFileLocator as Java
  HTML -> Text : resolve(Inter Semi Bold)
  Text -> Fonts : findOriginal(request)
  Fonts -> Fonts : inventory.get("Inter Semi Bold")
  Fonts --> Text : no match
  Text -> Fonts : findReplacement("Arial", PLAIN)
  Fonts -> Java : locate(Arial)
  Java --> Fonts : file path
  Fonts --> Text : ArialMT
  Text --> HTML : replacement for layout
  @enduml
  ```

  - On Windows with Freeplane 1.13.6 at `90cf1d83e2` and its Java
    21.0.11 runtime, fresh exports of `test2.mm` contained Arial and
    SimHei. Without a replacement only SimHei was embedded. Moving the
    links between labels did not change which faces were selected.
  - During capture, `ScaledStyleSheet.getFont` passed composite requests
    with these names. An independent Java probe found the physical names
    below in slot zero. The same resolver accepted the physical faces.

    | Swing `getPSName()` | Physical PostScript name | File |
    |---|---|---|
    | Segoe Print | `SegoePrint` | `segoepr.ttf` |
    | Inter Semi Bold | `Inter-SemiBold` | `Inter-SemiBold.otf` |
    | SimHei | `SimHei` | `simhei.ttf` |

  - The first two reported names match the full face names in the
    files. Their physical PostScript names are the keys in the Java
    inventory. The lookup already used these keys before the recent
    macOS changes. The Java locator accepts only a `PhysicalFont`.
  - A Java composite with bundled Gentium in slot zero reports
    `Gentium Basic Regular`. The physical face reports `GentiumBasic`
    and the same file used to create the font. On macOS with Zulu
    21.0.13, Swing's factory instead returns the original physical face
    because Dialog is a native font, not a Java composite. A probe
    using the JDK's physical-slot constructor reproduced the distinct
    names on that system without installing a font.
  - A collection path can identify several members. The current loader
    checks the selected member again after extraction. The directory
    index rejects duplicate names and is built lazily per discovery.
  - The README points to external help. There is no project glossary
    or architecture decision governing this internal lookup.
- **Analysis:**
  - Use the path and name from the same Java face because a composite
    display name can differ from its physical PostScript name. A path
    alone cannot distinguish collection members.
  - Keep full-name recovery exact and family-specific because selecting
    a nearby weight or normalizing punctuation can change the face.
    Keep failed validation distinct from absence so a second lookup
    cannot evade an embedding restriction.
- **Design:**

  ```plantuml
  @startuml
  set separator none
  package org.freeplane.plugin.svg {
    class "<plain>**=**</plain> SvgExportText" as Text {
      ~ <plain>**=**</plain> resolve(Font): Font
    }
    class "<plain>**±**</plain> SvgExportFonts" as Fonts {
      ~ <plain>**±**</plain> findOriginal(Font): Face
      ~ <plain>**=**</plain> findReplacement(String, int): Face
    }
    interface "<plain>**±**</plain> FontFileLocator" as Locator {
      + <plain>**±**</plain> locate(Font): Optional<LocatedFont>
      {static} + <plain>**+**</plain> isLogicalFamily(Font): boolean
    }
    class "<plain>**+**</plain> LocatedFont" as Location {
      ~ <plain>**+**</plain> path: Path
      ~ <plain>**+**</plain> postScriptName: String
    }
    class "<plain>**±**</plain> JavaFontFileLocator" as Java {
      + <plain>**±**</plain> locate(Font): Optional<LocatedFont>
    }
    interface "<plain>**±**</plain> JavaFontFileLocator.FontPath" as Reader {
      + <plain>**±**</plain> read(Font): LocatedFont
    }
    class "<plain>**±**</plain> DirectoryFontFileLocator" as Directory {
      + <plain>**±**</plain> locate(Font): Optional<LocatedFont>
    }
    Text --> Fonts : selects face
    Fonts --> Locator : uses configured mode
    Locator --> Location : identifies a face
    Locator <|.. Java
    Locator <|.. Directory
    Java --> Reader : reads physical face
  }
  @enduml
  ```

  - Use a package-private immutable result for both locators. The
    directory locator pairs the indexed path with the physical inventory
    name it searched for. Move the existing logical-family check to
    `FontFileLocator` and share it with the Java locator and catalog.
    Reject logical requests before examining any slot.
  - Keep all internal Java access in `JavaFontFileLocator`. Use the
    existing `FontUtilities.getFont2D` call. Accept a physical font
    directly. For a nonlogical `CompositeFont` call `getSlotFont(0)`
    and require a physical result. Read `PhysicalFont.platName` and
    `Font2D.getPostscriptName()` from that same object. Require a
    nonempty name and an absolute, readable regular file. Normalize
    its path. Keep the existing `java.desktop/sun.font` opening.
  - Resolve the composite-specific reflection lazily. Missing classes,
    denied access, linkage errors, unavailable slots and invalid paths
    yield a miss. Failure of the composite accessor must leave ordinary
    physical lookup usable. Keep failures local to the discovery
    instance. Never search later slots for a more convenient face.

  ```plantuml
  @startuml
  participant SvgExportText as Text
  participant SvgExportFonts as Fonts
  participant JavaFontFileLocator as Java
  participant DirectoryFontFileLocator as Directory
  Text -> Fonts : findOriginal(nonlogical request)
  opt AUTO or JAVA
    Fonts -> Java : locate(request)
    Java -> Java : physical font or composite slot zero
    Java --> Fonts : path and physical name, or miss
  end
  alt Physical match
    Fonts -> Fonts : check face at the returned path
  else DIRECTORY or AUTO miss
    Fonts -> Fonts : identify one inventory face
    opt Unique inventory match
      Fonts -> Directory : locate(physical font)
      Directory --> Fonts : path and physical name, or miss
    end
  else JAVA miss
    Fonts --> Text : unresolved
  end
  opt Candidate identified
    Fonts -> Fonts : validate and load selected member
    Fonts --> Text : eligible face or rejection
  end
  @enduml
  ```

  - In `findOriginal`, try the actual request before requiring an
    inventory hit on its reported name. Use Java's physical PostScript
    name to identify the Java-visible face and validate the file.
    Require a Java inventory entry for that physical name. A missing
    entry leaves the original unresolved. The composite name may differ.
    Do not reopen an inventory font to rediscover a successful path.
  - Keep `AUTO` as the default. Fall back to the lazy directory index
    on a Java miss, including a readable, valid file whose entries
    contain no requested physical name. In that case retain the known
    physical name. `JAVA` never scans directories. `DIRECTORY` never
    invokes the reflective locator.
  - When no physical identity is available in the directory route,
    prefer an exact PostScript key. Only on a missing key, compare
    the reported name with `getFontName(Locale.ROOT)` in the same
    `getFamily(Locale.ROOT)`. Require exactly one distinct physical
    PostScript name. Build this lookup lazily from the existing inventory.
    Do not guess from the family, remove punctuation or pick a weight.
  - Preserve the reversible italic rule for an unknown name when no
    face was identified. Keep its family, style and round-trip checks
    and the configured mode. An ambiguous match or a known rejected
    face ends original lookup. Do not retry such a face by another
    name, file, slot or style.
  - Apply `uniqueMatch` and existing metadata and byte validation to
    both routes. A malformed file, duplicate member name, forbidden
    embedding, invalid style or failed load is a rejection. For TTC
    and OTC select by physical PostScript name and extract only the
    chosen member. Preserve standalone name correction and recheck
    permissions after loading. Retain the selected face's own
    subsetting permission.
  - Keep caches local to each discovery. Reuse inspected paths and
    loaded faces across requests for the same physical member. Keep
    different paths and members distinct even when names coincide.
    A miss on a display name must not hide a later Java result.
    Retain one lazy directory scan and on-demand font loading.
  - Apply the existing exact and synthetic style rules to the original
    request. Preserve its size and transform. Leave `SvgExportText` in
    charge of replacement and outline behavior and use the same face
    for layout and embedding. Keep replacement-family enumeration
    limited to the existing eligible regular faces.
  - **Living documents:** None affected.
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.JavaFontFileLocatorTest`
      - **±** `locatesTheFileUsedToCreateTheFont` — Check both the file
        and physical PostScript name. Keep the existing JVM probe for
        actual module access because an injected reader cannot verify
        the launcher's opening. Retain the closed-module check where
        enforced and reject logical Dialog even with access.
      - **+** `locatesThePrimaryFaceOfASwingComposite` — In the open
        probe, construct a real `CompositeFont` from a one-element
        `PhysicalFont` array containing bundled Gentium. Use
        `FontAccess.setFont2D` to attach its handle to a fresh
        `FontUIResource`. Use the existing reflective access on all
        platforms. Verify the request is composite and its PostScript
        name differs from the original's. Require the locator to return
        the original file and physical PostScript name. Do not skip
        the check, rely on installed fonts or change the font registry.
      - **±** `treatsUnavailableInternalsAndNonPathsAsMisses` — Use a
        nonlogical fixture so the reader is exercised. Cover invalid
        names, non-files, denied access, reflection and linkage failures.
      - **+** `keepsPhysicalLookupAfterACompositeMiss` — Exercise an
        unavailable slot, then successfully locate a physical font
        with the same locator.
    - **±** `org.freeplane.plugin.svg.SvgExportFontsTest`
      - **+** `prefersThePhysicalFaceOfACompositeRequest` — Give the
        locator the actual request with a different reported name.
        Select the original bytes before replacement in `AUTO` and
        `JAVA`, even when a display-name match suggests another face.
        Check zero directory scans, correct layout attributes and
        reuse of the face for a subsequent physical request.
      - **+** `resolvesCompositeFontsByPhysicalFullName` — Use bundled
        faces with different full and PostScript names. With Java
        unavailable in `AUTO` or disabled in `DIRECTORY`, verify the
        unique same-family full name recovers the original. An exact
        PostScript match has priority. Keep unknown names unresolved.
      - **+** `rejectsAmbiguousCompositeFontMatches` — Reject duplicate
        full names for distinct faces in the same family and matches
        only in another family, independently of inventory order.
      - **+** `preservesEmbeddingRestrictionsForCompositeFonts` —
        Select a restricted member with an eligible lookalike available.
        Check direct and directory routes. Verify rejection without
        another search, then check configured replacement and no
        replacement through `SvgExportText.resolve`.
      - **+** `keepsDistinctPhysicalFilesWithTheSameNameSeparate` —
        Supply two paths with the same PostScript name and different
        permissions. Neither lookup order may reuse the other file's
        bytes or decision.
      - **±** `resolvesCollectionMembersInEachDiscoveryMode` — Supply
        the new location result. Include a composite targeting the
        second member of a TTC or OTC. Check the extracted face and
        fallback on a valid file without the target member.
      - **±** `rejectsAmbiguousMemberNames` — Keep rejection of duplicate
        physical names within one collection and in the directory index.
      - **±** `neverBypassesCollectionEmbeddingRestrictions` — Keep
        rejected members ineligible in every mode.
      - **±** `usesAutomaticLookupByDefault` — Retain all default-mode
        cases with the new locator result.
      - **±** `javaOnlyLookupNeverScansDirectories` — Include a composite
        miss with a possible full-name match. Require no directory access.
      - **±** `automaticLookupBuildsTheDirectoryIndexOnlyOnAMiss` —
        Keep direct successes cached across one lazy directory scan.
      - **±** `appliesEmbeddingRestrictionsInEveryMode` — Keep malformed
        and forbidden direct files from falling through to eligible copies.
      - **=** `explicitDirectoryLookupSkipsJava` — No reflective calls.
      - **=** `keepsHeavyFacesWithoutAddingBold` — Preserve actual weight.
      - **=** `recoversUprightFacesForReversibleItalicRequests` —
        Preserve reversible italic and bold italic requests.
      - **=** `rejectsUnverifiedItalicDerivations` — Reject unrelated
        families, failed round trips and known but unavailable faces.
      - **=** `rejectsUnembeddableFaces` — Preserve logical, restricted,
        bitmap-only, missing and duplicate file handling.
      - **=** `preservesEmbeddingFlagsWhenCorrectingStandaloneNames` —
        Keep macOS name correction and subsetting permission intact.
      - **=** `rechecksSubsettingPermissionAfterDiscovery` — Use the
        permission in the bytes actually loaded.
    - **=** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **=** `wrapsMixedFontHtmlUsingTheReplacementBeforeCapture` —
        Verify real Swing layout and face assignment across both SVG
        outputs when original and replacement runs share a label.
    - **=** `org.freeplane.plugin.svg.ExportPdfTest`
      - **=** `embedsOnAutomaticFallbackButOutlinesOnJavaOnlyMiss` —
        Verify that the lookup mode reaches the final PDF text and
        outline output.
  - **Manual tests:**
    - On Windows use the Freeplane runtime with Inter Semi Bold,
      Segoe Print and SimHei available. Export a copy of `test2.mm` to
      fresh files in all three formats with font embedding enabled.
      Check each affected label against its embedded face in the HTML
      manifest, SVG CSS and PDF text runs. Allow PDF subset prefixes.
      Verify the three physical names from Research, including Inter
      Semi Bold on the first “Projekte” label. Compare placement,
      wrapping and copyable text with the open map.
    - Repeat with Arial replacement cleared. Keep all three physical
      faces selectable. Check that unresolved SansSerif runs become
      outlines. Keep local maps and installed fonts out of the repository.
