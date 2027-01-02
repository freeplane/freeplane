# Task: Subset more TrueType fonts in SVG exports

- **Task Identifier:** 2026-12-29-truetype-subsetting
- **Scope:** Extend the existing TrueType subsetter used by static SVG
  and Dynamic SVG (HTML) to cover the font structures found in the
  Windows versions of SimHei, Arial and Segoe Print in `test2.mm`.
  Also cover fonts that use alternate or reverse chaining substitutions
  beyond the examples in this map.
- **Motivation:** Four embedded fonts account for nearly 15 MB in each
  export. Small labels should not need thousands of unused outlines.
- **Scenario:** A reader opens either exported map without installing
  the author's fonts. The file is smaller, and the reader can still
  select and copy the same labels with their original line breaks.
- **Constraints:** Keep text selectable and preserve layout, glyphs,
  font selection and embedding permissions. Keep full embedding when
  subsetting is forbidden, unsafe or offers no saving. Leave PDF, CFF
  outlines, character coverage, settings and dependencies unchanged.
  Keep local maps and installed fonts out of the repository.

## Subtask: Subset fonts with a metadata table
- **Status:** review
- **Scope:** Allow otherwise supported TrueType fonts with an OpenType
  `meta` table to yield smaller embedded fonts in both SVG formats.
- **Motivation:** SimHei alone adds about 13 MB of Base64 data for
  one label with 16 distinct characters.
- **Scenario:** The label “BBD / Ramses sicherstellen” fits on one line
  in SimHei. Both exports retain that face and its metadata while
  omitting unused outlines.
- **Briefing:** In `freeplane_plugin_svg`, `SvgExportText` collects the
  characters used by each face. Both SVG formats use the same TrueType
  subsetter. A rejected table causes full embedding for that face.
- **Research:**
  - On Windows, `test2.svg` is 15,069,403 bytes and `test2.html` is
    15,185,272 bytes with Arial replacement. Both contain the entire
    9,745,792-byte SimHei. Its embedding flags permit subsetting.
  - The only unrecognized SimHei table is `meta` (102 bytes).
    In a local probe with this table removed from an in-memory copy,
    the existing subsetter produced 237,052 bytes for the label.
    Removing it alone did not enable Arial or Segoe Print subsetting.
  - The [OpenType metadata format][meta] uses offsets relative to the
    table start. The existing font writer copies retained tables and
    rebuilds the directory and checksums. The current subsetter keeps
    glyph IDs stable while removing unused outlines.
  - `SvgTrueTypeSubsetTest` checks outlines and metrics with bundled
    Gentium. `FontFixture` supports adding tables to the same face.
    `SvgExportFontLayoutTest` reads embedded fonts from both outputs.
  - README points to external help. There is no project glossary or
    architecture decision governing this internal format support.
- **Analysis:**
  - Preserve the metadata bytes because moving the table as a unit
    leaves its internal offsets valid.
  - Start with `meta` because it accounts for the SimHei fallback
    and both remaining faces also need it.
- **Design:**
  - Add the exact, case-sensitive tag `meta` to the supported tables
    in `SvgTrueTypeSubset`. This is the only production change. Treat
    the table as opaque data. Retain its complete payload byte for
    byte through the existing writer. Do not select by font name.
  - With embedding enabled, a permitted TrueType face containing
    `meta` and otherwise supported tables and text follows the same
    subsetting rules as a face without it. When smaller, embed the
    resulting font as Base64 in the static SVG CSS and Dynamic SVG
    manifest. Keep used outlines, glyph IDs, metrics and selectable
    text intact. Do not include an additional copy of the full face.
  - Preserve all other checks. For an embeddable face, an unknown
    table, unsupported input, failed read or rewrite, a subsetting
    restriction or no size reduction still yields the original bytes.
    A face prohibited from embedding remains ineligible.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.SvgTrueTypeSubsetTest`
      - **+** `preservesMetadataWhenRemovingUnusedOutlines` — Add a
        synthetic version 1 `meta` table with language records to bundled
        Gentium using `FontFixture`. Require a smaller loadable font,
        identical metadata bytes, an unchanged used outline and an
        empty previously nonempty unused outline.
      - **+** `keepsTheFullFontForAnUnknownTableAlongsideMetadata` —
        Adding a separate unrecognized table to the same eligible
        fixture must return the original byte array.
      - **±** `keepsTheFullFontWhenSubsettingIsForbidden` — Cover both
        the original fixture and the one with metadata. Require the
        original bytes when the no-subsetting bit is set.
      - **=** `removesUnusedOutlinesWithoutChangingGlyphIdsOrMetrics`
        — Preserve IDs, positions and used outlines for both offset
        sizes in fonts without metadata.
      - **=** `keepsTheFullFontForUnsupportedOrInvalidInput` —
        Preserve fallback for unsupported text, substitutions and
        truncated input.
      - **=** `keepsTheFullFontWhenNoOutlinesCanBeRemoved` — Preserve
        the original bytes if subsetting cannot reduce the font.
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **±** `subsetsAnExtractedTrueTypeFaceInBothSvgExports` — Use
        the same metadata fixture in the existing collection workflow.
        Check both serialized fonts are smaller and retain the metadata.
        Preserve checks for selectable text, placement, glyphs and
        the replacement face. This catches loss during extraction or
        full embedding by either exporter.
  - **Manual tests:**
    - On Windows export a copy of `test2.mm` with embedding and Arial
      replacement to fresh static SVG and Dynamic SVG files. Compare
      their sizes with the baseline. Decode SimHei in each, verify a
      smaller font with unchanged metadata and compare the selectable
      label “BBD / Ramses sicherstellen” with the native map. Check
      that all four faces still load and the root wraps as before.

## Subtask: Subset fonts with extension and multiple substitutions
- **Status:** review
- **Scope:** Support the extension lookups in Arial's glyph substitution
  table and any other structures needed to subset this face safely in
  both SVG formats. Also handle unused empty type 2 sequences such
  as those in SansSerifCollection. Verify that required substitutions
  still render.
- **Motivation:** Arial adds about 1.39 MB when used as a replacement.
- **Scenario:** A reader opens the exported map in a browser. Arial
  labels such as “Zukunftsfähigkeit des Ramses prüfen” are selectable
  and retain their accents, spacing and line breaks. Each export embeds
  a smaller Arial font. Labels using SansSerifCollection can also
  embed a subset when the empty sequences cannot apply to the text.
- **Constraints:** Requires metadata support because this Arial contains
  `meta`. Leave unsupported substitution rules on the full-font path.
- **Briefing:** The glyph substitution table (GSUB) describes how
  a text renderer can replace glyphs. An extension lookup points to
  another subtable. A multiple substitution replaces one glyph with
  a sequence. The subsetter must keep outlines for glyphs used after
  shaping as well as those mapped directly from characters.
- **Research:**

  ```plantuml
  @startuml
  start
  :Read a GSUB lookup;
  if (Context or chained context?) then (yes)
    :Consider its actions via the lookup list;
  elseif (Single or ligature?) then (yes)
    :Collect possible output glyphs;
  else (other, including extensions)
    :Return the full font;
    stop
  endif
  :Continue scanning lookups;
  stop
  @enduml
  ```

  - With metadata support, `test2.mm` produced a 2,391,359-byte static
    SVG and a 2,507,113-byte Dynamic SVG. Both still embed the exact
    1,045,956 bytes of the installed Arial. Its 691,162 bytes of
    outlines account for most of the font. Both exports use the same
    50 distinct Arial characters, including ä, ö and ü.
  - All 92 lookups in this Arial use type 7. Their 196 extension
    subtables reference 40 single substitutions, 30 ligature subtables,
    120 chained contexts and 6 multiple substitution subtables.
    The latter include sequences of two and five glyphs. Some outputs
    repeat the input glyph. Lookup 68 also contains four type 4
    records with a component count of one. The original reader
    rejects counts below two.
  - [OpenType GSUB][gsub] defines the extension format under lookup
    type 7 and multiple substitution under type 2. Context rules call
    other lookups. The existing subsetter collects their possible
    outputs without evaluating which contexts will match.
  - [OpenType GSUB][gsub] prohibits a zero output count in a type 2
    sequence. The installed SansSerifCollection has 17 such sequences
    covering nine distinct inputs. None is reachable from the sample
    `alpha beta 012`. Rejecting the font while reading the count
    forces both SVG exporters to embed all 3,775,516 bytes.
  - `SvgTrueTypeSubsetTest` already verifies required ligatures and
    their components. Its unsupported-input case changes a lookup
    type to 2 without constructing a multiple substitution. The
    collection test in `SvgExportFontLayoutTest` checks both serialized
    fonts using bundled Gentium with metadata.
  - README points to external help. No project glossary or architecture
    decision governs this internal change.
- **Analysis:**
  - Handle extension and multiple substitution together because the
    first unsupported lookup keeps the entire face. Both are needed to
    reduce Arial in these exports.
  - Use the same rules for direct and extended subtables because the
    extension only changes how to locate a rule.
  - Accept one-component ligatures because the first input is already
    present in the coverage table. With no further inputs to read,
    the existing glyph retention rule applies unchanged.
  - An empty sequence has no output outline to retain. If the input
    is reachable, relying on how a renderer handles the invalid
    sequence could lose text. Check reachability after all rules
    have been followed, regardless of lookup order.
  - Keep all reachable outputs because the browser can apply features
    that were inactive when Freeplane measured the label.
- **Design:**

  ```plantuml
  @startuml
  start
  :Read the lookup and its subtables;
  if (Type 7 extension?) then (yes)
    :Validate the wrapper and locate its target;
  endif
  switch (Effective lookup type)
  case (1, 3, 4 or 8)
    :Collect substitution rules;
  case (2)
    :Collect one rule per output glyph
    and record inputs of empty sequences;
  case (5 or 6)
    :Use actions in the lookup list;
  case (other)
    :Return the full font;
    stop
  endswitch
  :After all lookups, retain reachable outputs;
  if (Any empty sequence input reachable?) then (yes)
    :Return the full font;
    stop
  endif
  :Keep composite components and subset as before;
  stop
  @enduml
  ```

  - Confine production changes to GSUB handling in
    `SvgTrueTypeSubset`. Use the same subtable reader regardless of
    whether the lookup points directly to its data or through an
    extension. Preserve the existing rules for types 1, 5 and 6.
  - For direct and extended type 4 ligatures, accept 1 to 64 components
    inclusive. Count the glyph in coverage as the first input and read
    only the remaining inputs from the record. A count of zero or more
    than 64 requires the original font. Keep all other type 4 checks.
  - For type 7 require at least one subtable, format 1 throughout,
    and one consistent supported target type per lookup. Reject
    nested extensions. Read the unsigned 32-bit offset relative to
    each wrapper, using wide arithmetic. Require a complete eight-byte
    wrapper and a target beyond that header with room for its format
    inside GSUB. Resolve inner offsets from the target. Validate the
    wrapper even when the target is contextual.
  - For type 2 format 1 require one sequence per coverage entry. Read
    each nonzero sequence offset relative to the multiple substitution
    subtable. Require readable counts, valid offsets and in-range
    input and output glyph IDs. Each output depends on the
    same single input. Include outputs transitively, even when a rule
    repeats its input. Unreachable rules alone retain no outlines.
  - For a readable type 2 sequence with zero outputs, record the
    covered input separately. After substitution processing converges,
    return the original bytes if any of these inputs are retained,
    directly or transitively. Otherwise continue subsetting without
    changing GSUB. Apply this to direct and extended type 2 only.
    Reject empty type 3 alternate sets even for unreachable inputs.
  - Count each output and each empty type 2 sequence against the
    existing 32,768-rule limit, including repeated inputs. Keep
    the 16-pass convergence limit. Invalid offsets, inconsistent
    counts, unsupported types or formats, unreadable data and exceeded
    limits return the original font bytes, even after valid rules.
    Preserve the existing full-font fallback and all permission checks.
  - With embedding enabled, both static SVG CSS and the Dynamic SVG
    manifest must contain the smaller eligible font once per face.
    Retain the complete GSUB and metadata bytes, original glyph IDs,
    metrics, required outlines and components. Preserve selectable
    text and placement. Keep the existing output formats and use
    the same rules for all faces without testing the name Arial.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.SvgTrueTypeSubsetTest`
      - **+** `keepsEveryGlyphOfAMultipleSubstitution` — With bundled
        Gentium and a synthetic required feature, verify the expected
        shaped sequence before and after subsetting for both direct
        and extended type 2. Include two coverage entries, one unused,
        and a sequence repeating its input. Assert smaller bytes,
        identical GSUB, unchanged output outlines and removal of
        an unreachable output.
      - **+** `keepsLigatureOutputsAtComponentCountLimits` — Verify
        direct and extended type 4 at 1 and 64 components. Keep the
        output outline only when the inputs are retained.
      - **+** `keepsTheFullFontForInvalidLigatureComponentCounts` —
        Require the original bytes at 0 and 65 components for both
        direct and extended type 4.
      - **+** `keepsGlyphsReachedThroughExtendedLookups` — Exercise
        an extended single substitution feeding a multiple substitution
        and a ligature. Include a target more than 65,535 bytes from
        its wrapper and multiple wrappers in one lookup. Order the
        dependencies to need another pass. Assert that the final
        outline, its components and all intermediate outlines survive.
      - **+** `retainsActionsOfExtendedContextLookups` — Cover type
        5 and 6 targets referring to another lookup. Keep its reachable
        output and remove an unrelated outline.
      - **+** `keepsTheFullFontForInvalidExtensions` — From a valid
        fixture, vary the format, target type (nested, unsupported or
        inconsistent), subtable count, truncated header and target
        offsets (zero, inside the header, past the end or overflowing).
        Include a bad second wrapper and a bad contextual target offset.
        Require the original bytes in every case.
      - **+** `subsetsWhenEmptySequencesAreUnreachable` — Mix empty
        and valid sequences in direct and extended lookups. Keep the
        reachable output, remove the unused outline and preserve GSUB.
      - **+** `keepsTheFullFontForReachableEmptySequences` — Use
        direct and extended rules. Require original bytes for a
        mapped input and for one reached after multiple passes.
      - **±** `keepsTheFullFontForInvalidMultipleSubstitutions` —
        Cover unknown format, mismatched coverage, zero or misplaced
        offsets, truncated data, invalid glyph IDs, empty type 3 sets
        and the rule budget including empty type 2 sequences. Require
        the original bytes.
      - **±** `keepsTheFullFontForUnsupportedOrInvalidInput` — Use a
        genuinely unsupported lookup type such as 9. Retain the
        truncated font and unsupported character cases.
      - **=** `keepsRequiredLigaturesAndTheirCompositeComponents` —
        Preserve direct ligatures, shaping and component retention.
      - **=** `keepsTheFullFontWhenSubsettingIsForbidden` — Retain
        the permission check with and without metadata.
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **±** `subsetsAnExtractedTrueTypeFaceInBothSvgExports` —
        Include an extended multiple substitution and an unreachable
        empty sequence on the existing metadata fixture. Verify both
        exported fonts are smaller and retain the substitution table
        and output glyphs. Preserve the metadata, text, placement,
        face count and replacement assertions. Share the fixture
        construction with the unit tests.
  - **Manual tests:**
    - On Windows export a copy of `test2.mm` in both SVG formats
      with embedding and Arial replacement. Compare file sizes against
      the metadata-only exports. Confirm Arial shrank, SimHei remains
      subsetted and all four faces load. Compare the selectable Arial
      text, accents, placement and wrapping in the browser with the
      previous rendering. Keep the map and installed fonts local.
    - With the built plugin, subset the installed SansSerifCollection
      for `alpha beta 012`. Verify smaller bytes and unchanged GSUB,
      shaped glyph IDs, positions and outlines.

## Subtask: Subset fonts with the character mapping used by Segoe Print
- **Status:** review
- **Scope:** Support the Mac Roman format 6 character mapping in Segoe
  Print alongside its Unicode mappings. Verify both SVG formats keep
  the required glyphs and reduce the embedded font.
- **Motivation:** The two-line root embeds about 225 KB of Base64 data
  for Segoe Print even though it uses only 18 distinct characters.
- **Scenario:** The two-line root in `test2.mm` remains selectable in
  Segoe Print. The browser loads a smaller font with the same line
  breaks and glyph positions.
- **Constraints:** Requires metadata support because this Segoe Print
  contains `meta`. Keep other unsupported mappings on the full-font path.
- **Briefing:** Both SVG formats pass the characters used by each face
  to `SvgTrueTypeSubset`. A font may map the same text through several
  character maps, each of which can reference different outlines.
- **Research:**
  - The Segoe Print file embedded in both exports has 690 glyphs.
    It has two Unicode format 4 maps and a Mac Roman format 6 map
    covering all 256 byte values. The latter is 522 bytes long.
  - The [OpenType character map specification][cmap] describes format 6
    as a contiguous range with one 16-bit glyph ID per code. FontBox
    already reads format 6. The current format check accepts only
    format 0 for Mac Roman. The byte decoding step uses `x-MacRoman`.
  - Bundled Gentium has a format 0 Mac Roman map. `FontFixture` can
    replace it for both the outline tests and the SVG collection test.
    README links to external help. No glossary or architecture decision
    governs this change.
- **Analysis:**
  - Retain the union of the mappings because a browser may use a
    different map than the one used for layout.
- **Design:**
  - Limit production changes to character map handling in
    `SvgTrueTypeSubset`. For platform 1, encoding 0, accept format 6
    alongside format 0. Require a complete ten-byte format 6 header,
    declared length matching the array, a range within codes 0 to 255
    and readable, in-range glyph IDs. Keep all other format checks
    and the requirement for a Unicode map.
  - Use the existing Mac Roman decoding and FontBox glyph lookup. A
    code outside the range adds no outline beyond the missing glyph.
    Keep the character map bytes, glyph indices and metrics unchanged.
    Retain the original bytes if validation fails or no space is saved.
  - When embedding, write the smaller eligible font to static SVG CSS
    and the Dynamic SVG manifest. Keep the text selectable without
    changing font selection, positions or wrapping.
  - **Living documents:** None affected
- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.SvgTrueTypeSubsetTest`
      - **+** `keepsMacRomanAndUnicodeOutlinesForFormatSix` — Replace
        Gentium's Mac Roman mapping with a trimmed range. Include a
        high byte and a glyph different from its Unicode mapping.
        Verify both endpoints, removal of an unused outline, unchanged
        character map bytes and preservation of Unicode-only text.
      - **+** `keepsTheFullFontForInvalidMacRomanMappings` — Reject
        an incorrect length, a range past byte 255, invalid glyph IDs
        and an unsupported Mac Roman format without losing the font.
      - **=** `removesUnusedOutlinesWithoutChangingGlyphIdsOrMetrics`
        — Preserve the original format 0 behavior.
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **±** `subsetsAnExtractedTrueTypeFaceInBothSvgExports` — Use
        all 256 Mac Roman codes with format 6. Verify both exported
        fonts are smaller and retain their mappings, metadata, glyphs,
        substitutions, selectable text and placement.
  - **Manual tests:**
    - Export a copy of `test2.mm` with embedding and Arial replacement.
      Compare both files with the Arial baseline. Check Segoe Print
      shrank, all four faces load and the two root lines remain
      selectable with identical placement and rendering.

## Subtask: Subset fonts with GSUB lookup types 3 and 8
- **Status:** review
- **Scope:** Support [GSUB][gsub] type 3 (alternate substitution) and
  type 8 (reverse chaining contextual single substitution) in both SVG
  formats, directly and through type 7 extensions. Retain all possible
  alternates and reverse chaining outputs for reachable input glyphs.
  Verify with bundled font fixtures that both exports preserve the
  required outlines and selectable text while removing unused outlines.
- **Motivation:** Either lookup currently forces full embedding. Of 179
  standalone TrueType files inspected in the Windows Fonts directory,
  57 used at least one of these types. The TrueType faces in `test2.mm`
  exercise neither.
- **Scenario:** A reader opens an exported label in a browser which
  selects a different alternate or performs a context-dependent
  substitution. The selected glyph still has its original outline.
- **Constraints:** Build on the extension lookup support for Arial.
  Keep the existing limits on substitution processing and fall back to
  the original font for malformed or unsupported lookup data.
- **Briefing:** The shared subsetter retains the characters' glyphs,
  then follows substitutions before keeping composite components.
  It preserves glyph indices and leaves the shaping tables intact.
- **Research:**
  - The [OpenType GSUB specification][gsub] defines format 1 for both
    types. Alternate sets have the same count and glyph array layout
    as multiple substitution sequences. Reverse chaining uses a
    replacement array indexed by input coverage after two lists of
    offsets to context coverage tables.
  - The local Arial Black has type 3, Mongolian Baiti has type 8 and
    SansSerifCollection has both. All three kept their original sizes
    for the Latin sample `alpha beta 012`. The bundled Gentium fixture
    supports reproducible substitutions without installed fonts.
  - README links to external help. No glossary or architecture
    decision governs these lookup types.

  ```plantuml
  @startuml
  start
  :Read lookup and resolve any extension;
  if (Type 3 or 8?) then (yes)
    :Return original font;
  else (no)
    :Apply existing lookup checks;
  endif
  stop
  @enduml
  ```

- **Analysis:** The exported characters do not identify which alternate
  a renderer will select or the order in which it will apply rules.
  Keeping all possible outputs for each reachable input avoids losing
  outlines. Context characters alone do not trigger a substitution.
- **Design:**
  - Extend `SvgTrueTypeSubset` after direct and extension lookup
    resolution. Let types 2 and 3 share the reader for nonempty
    output lists. Check coverage counts, offsets and glyph indices.
  - For type 8 validate the backtrack and lookahead coverage lists
    relative to the subtable, then pair each primary input with the
    substitute at its coverage index. Require matching counts. Keep
    outputs conservatively even if the context glyphs are absent.
  - Use the existing limits of 32,768 rules and 16 passes. Preserve
    substitution bytes, glyph indices, metrics and composite handling.
    Retain the original bytes for invalid data or no size reduction.
    Both SVG exports continue to use the same subsetter.
  - **Living documents:** None affected

  ```plantuml
  @startuml
  start
  :Read type 3 or 8 input coverage;
  if (Alternate substitution?) then (yes)
    :Read all alternatives for each input;
  else (no)
    :Check both context lists;
    :Pair each input with its replacement;
  endif
  if (Valid and within limits?) then (yes)
    :Follow rules from retained glyphs;
  else (no)
    :Return original font;
  endif
  stop
  @enduml
  ```

- **Test specification:**
  - **Automated tests:**
    - **±** `org.freeplane.plugin.svg.SvgTrueTypeSubsetTest`
      - **+** `keepsAllAlternatesForReachableInputs` — Keep every
        alternate for a used input and discard an unused input's
        output. Check direct and extended rules and unchanged GSUB.
      - **+** `keepsReverseSubstitutesRegardlessOfContext` — Verify
        direct and extended rules with matching and absent context.
        Compare shaped glyphs, retained and unused outlines.
      - **+** `followsAlternatesIntoReverseSubstitutions` — Follow
        a later rule into a two-input rule with empty context lists.
        Verify the correct coverage index and exclude unrelated outputs.
      - **±** `keepsTheFullFontForInvalidMultipleSubstitutions` —
        Cover types 2 and 3 with malformed output lists, invalid
        coverage, bad offsets and excessive outputs.
      - **+** `keepsTheFullFontForInvalidReverseSubstitutions` —
        Reject invalid formats, context offsets and glyphs, truncated
        data, mismatched counts and invalid replacements.
      - **±** `keepsTheFullFontForInvalidExtensions` and
        `keepsTheFullFontForUnsupportedOrInvalidInput` — Use unknown
        type 9 for unsupported lookups.
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **±** `subsetsAnExtractedTrueTypeFaceInBothSvgExports` —
        Follow extended multiple, alternate and reverse substitutions
        in the collection fixture. Check both exports for smaller
        fonts, preserved tables, reachable outlines and selectable text.
  - **Manual tests:**
    - Repeat the three local font checks. Compare sizes, shaped
      glyphs, positions and outlines with each original. Use the
      fixtures to exercise substitutions that Latin text cannot.
    - Recheck both exports of `test2.mm` in the browser for changes
      to font loading, text selection, placement and rendering.
- **Implementation notes:**
  - **Tradeoffs:** Input coverage is read twice to allocate exactly
    the required number of glyph indices. Reverse chaining context
    ranges need only validation, so even large ranges require no
    expanded glyph arrays. Repeated context offsets are checked once
    per subtable.

[meta]: https://learn.microsoft.com/en-us/typography/opentype/spec/meta
[gsub]: https://learn.microsoft.com/en-us/typography/opentype/spec/gsub
[cmap]: https://learn.microsoft.com/en-us/typography/opentype/spec/cmap
