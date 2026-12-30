# Task: Subset more TrueType fonts in SVG exports

- **Task Identifier:** 2026-12-29-truetype-subsetting
- **Scope:** Extend the existing TrueType subsetter used by static SVG
  and Dynamic SVG (HTML) to cover the font structures found in the
  Windows versions of SimHei, Arial and Segoe Print in `test2.mm`.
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

## Subtask: Subset fonts with the substitution lookups used by Arial
- **Status:** review
- **Scope:** Support the extension lookups in Arial's glyph substitution
  table and any other structures needed to subset this face safely in
  both SVG formats. Verify that required substitutions still render.
- **Motivation:** Arial adds about 1.39 MB when used as a replacement.
- **Scenario:** A reader opens the exported map in a browser. Arial
  labels such as “Zukunftsfähigkeit des Ramses prüfen” are selectable
  and retain their accents, spacing and line breaks. Each export embeds
  a smaller Arial font.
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
  case (1 or 4)
    :Collect single or ligature rules;
  case (2)
    :Collect one rule per output glyph;
  case (5 or 6)
    :Use actions in the lookup list;
  case (other)
    :Return the full font;
    stop
  endswitch
  :After all lookups, retain reachable outputs;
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
    subtable. Require at least one output per sequence, readable data
    and in-range input and output glyph IDs. Each output depends on the
    same single input. Include outputs transitively, even when a rule
    repeats its input. Unreachable rules alone retain no outlines.
  - Count each output against the existing 32,768-rule limit. Keep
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
      - **+** `keepsTheFullFontForInvalidMultipleSubstitutions` —
        Cover unknown format, mismatched coverage, zero sequence offset,
        empty or truncated sequence, invalid glyph IDs and a sequence
        exceeding the remaining rule budget. Require the original bytes.
      - **±** `keepsTheFullFontForUnsupportedOrInvalidInput` — Use a
        genuinely unsupported lookup type such as 3. Retain the
        truncated font and unsupported character cases.
      - **=** `keepsRequiredLigaturesAndTheirCompositeComponents` —
        Preserve direct ligatures, shaping and component retention.
      - **=** `keepsTheFullFontWhenSubsettingIsForbidden` — Retain
        the permission check with and without metadata.
    - **±** `org.freeplane.plugin.svg.SvgExportFontLayoutTest`
      - **±** `subsetsAnExtractedTrueTypeFaceInBothSvgExports` —
        Include an extended multiple substitution on the existing
        metadata fixture. Verify both exported fonts are smaller and
        retain the substitution table and output glyphs. Preserve
        the metadata, text, placement, face count and replacement
        assertions. Share the fixture construction with the unit tests.
  - **Manual tests:**
    - On Windows export a copy of `test2.mm` in both SVG formats
      with embedding and Arial replacement. Compare file sizes against
      the metadata-only exports. Confirm Arial shrank, SimHei remains
      subsetted and all four faces load. Compare the selectable Arial
      text, accents, placement and wrapping in the browser with the
      previous rendering. Keep the map and installed fonts local.

## Subtask: Subset fonts with the character mapping used by Segoe Print
- **Status:** backlog
- **Scope:** Support the Mac Roman format 6 character mapping in Segoe
  Print alongside its Unicode mappings. Verify both SVG formats keep
  the required glyphs and reduce the embedded font.
- **Motivation:** The two-line root embeds about 225 KB of Base64 data
  for Segoe Print even though it uses only 18 distinct characters.
- **Constraints:** Requires metadata support because this Segoe Print
  contains `meta`. Keep other unsupported mappings on the full-font path.

[meta]: https://learn.microsoft.com/en-us/typography/opentype/spec/meta
[gsub]: https://learn.microsoft.com/en-us/typography/opentype/spec/gsub
