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
- **Status:** backlog
- **Scope:** Support the extension lookups in Arial's glyph substitution
  table and any other structures needed to subset this face safely in
  both SVG formats. Verify that required substitutions still render.
- **Motivation:** Arial adds about 1.39 MB when used as a replacement.
- **Constraints:** Requires metadata support because this Arial contains
  `meta`. Leave unsupported substitution rules on the full-font path.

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
