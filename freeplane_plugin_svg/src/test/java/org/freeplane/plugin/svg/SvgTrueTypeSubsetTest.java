package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.plugin.svg.GsubFixture.expandAAndB;
import static org.freeplane.plugin.svg.GsubFixture.extension;
import static org.freeplane.plugin.svg.GsubFixture.join;
import static org.freeplane.plugin.svg.GsubFixture.ligature;
import static org.freeplane.plugin.svg.GsubFixture.lookup;
import static org.freeplane.plugin.svg.GsubFixture.outputsFor;
import static org.freeplane.plugin.svg.GsubFixture.requiredFeature;
import static org.freeplane.plugin.svg.GsubFixture.reverseChain;
import static org.freeplane.plugin.svg.GsubFixture.single;
import static org.freeplane.plugin.svg.GsubFixture.words;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.io.ByteArrayInputStream;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.BitSet;

import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.Before;
import org.junit.Test;

public class SvgTrueTypeSubsetTest {
    private static final FontRenderContext CONTEXT = new FontRenderContext(new AffineTransform(), true, true);
    private byte[] gentium;

    @Before
    public void loadGentium() throws Exception {
        gentium = DynamicSvgTestMap.gentiumBytes();
    }

    @Test
    public void removesUnusedOutlinesWithoutChangingGlyphIdsOrMetrics() throws Exception {
        for (byte[] full : Arrays.asList(gentium, withLongOffsets(gentium))) {
            byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("alpha beta"));
            assertThat(subset.length).isLessThan(full.length);

            Font original = font(full);
            GlyphVector before = original.createGlyphVector(CONTEXT, "alpha beta");
            GlyphVector after = font(subset).createGlyphVector(CONTEXT, "alpha beta");
            assertThat(after.getGlyphCodes(0, after.getNumGlyphs(), null))
                    .containsExactly(before.getGlyphCodes(0, before.getNumGlyphs(), null));
            assertThat(after.getGlyphPositions(0, after.getNumGlyphs() + 1, null))
                    .containsExactly(before.getGlyphPositions(0, before.getNumGlyphs() + 1, null));
            for (int i = 0; i < before.getNumGlyphs(); i++) {
                int glyph = before.getGlyphCode(i);
                assertThat(outline(subset, glyph)).containsExactly(outline(full, glyph));
            }
            int unused = glyph(original, '9');
            assertThat(outline(full, unused)).isNotEmpty();
            assertThat(outline(subset, unused)).isEmpty();
            for (String table : Arrays.asList("cmap", "hmtx", "GDEF", "GSUB", "GPOS"))
                assertThat(tableBytes(subset, table)).containsExactly(tableBytes(full, table));
        }
    }

    @Test
    public void keepsRequiredLigaturesAndTheirCompositeComponents() throws Exception {
        Font gentiumFont = font(gentium);
        int a = glyph(gentiumFont, 'a'), l = glyph(gentiumFont, 'l');
        int ligatureGlyph = glyph(gentiumFont, '1'), component = glyph(gentiumFont, '9');
        byte[] full = withLookups(lookup(4, ligature(ligatureGlyph, a, l)));
        makeComposite(full, ligatureGlyph, component);

        byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("al"));

        assertThat(subset.length).isLessThan(full.length);
        assertThat(shapedGlyphs(full, "al")).containsExactly(ligatureGlyph);
        assertThat(shapedGlyphs(subset, "al")).containsExactly(ligatureGlyph);
        assertThat(outline(subset, ligatureGlyph)).isNotEmpty().containsExactly(outline(full, ligatureGlyph));
        assertThat(outline(subset, component)).isNotEmpty().containsExactly(outline(full, component));
        assertThat(tableBytes(subset, "GSUB")).containsExactly(tableBytes(full, "GSUB"));
        assertThat(outline(SvgTrueTypeSubset.smallerFont(full, characters("a")), ligatureGlyph)).isEmpty();
    }

    @Test
    public void keepsMacRomanAndUnicodeOutlinesForFormatSix() throws Exception {
        Font original = font(gentium);
        FontFixture fixture = new FontFixture(gentium);
        int first = 'a', last = 0x8e;
        ByteBuffer map = fixture.useMacRomanFormatSix(first, last - first + 1);
        map.putShort(10, (short) glyph(original, '8'));
        map.putShort(map.limit() - 2, (short) glyph(original, '9'));
        byte[] full = fixture.standalone();

        byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("1a\u00e9"));

        assertThat(subset.length).isLessThan(full.length);
        assertThat(tableBytes(subset, "cmap")).containsExactly(tableBytes(full, "cmap"));
        for (char c : "1a89".toCharArray()) {
            int id = glyph(original, c);
            assertThat(outline(subset, id)).isNotEmpty().containsExactly(outline(full, id));
        }
        assertThat(outline(subset, glyph(original, 'b'))).isEmpty();
    }

    @Test
    public void keepsTheFullFontForInvalidMacRomanMappings() {
        FontFixture fixture = new FontFixture(gentium);
        ByteBuffer map = fixture.useMacRomanFormatSix(254, 2);
        map.putShort(2, (short) 12);
        assertFullFontForMapping("incorrect length", fixture);
        map.putShort(2, (short) 14).putShort(6, (short) 255);
        assertFullFontForMapping("range exceeds one byte", fixture);
        map.putShort(6, (short) 254).putShort(10, (short) 0xffff);
        assertFullFontForMapping("invalid glyph ID", fixture);
        ByteBuffer cmap = fixture.table("cmap");
        cmap.putInt(16, cmap.getInt(8));
        assertFullFontForMapping("Mac Roman format 4", fixture);
    }

    private void assertFullFontForMapping(String reason, FontFixture fixture) {
        byte[] full = fixture.standalone();
        assertThat(SvgTrueTypeSubset.smallerFont(full, characters("alpha"))).as(reason).isSameAs(full);
    }

    @Test
    public void preservesMetadataWhenRemovingUnusedOutlines() throws Exception {
        byte[] full = FontFixture.gentiumWithMetadata().standalone();
        Font original = font(full);
        int used = glyph(original, 'a');
        int unused = glyph(original, '9');

        byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("alpha"));

        assertThat(subset.length).isLessThan(full.length);
        assertThat(tableBytes(subset, "meta")).containsExactly(tableBytes(full, "meta"));
        assertThat(glyph(font(subset), 'a')).isEqualTo(used);
        assertThat(outline(subset, used)).isNotEmpty().containsExactly(outline(full, used));
        assertThat(outline(full, unused)).isNotEmpty();
        assertThat(outline(subset, unused)).isEmpty();
    }

    @Test
    public void keepsTheFullFontForAnUnknownTableAlongsideMetadata() throws Exception {
        FontFixture fixture = FontFixture.gentiumWithMetadata();
        fixture.tables.put("META", new byte[4]);
        byte[] full = fixture.standalone();

        assertThat(SvgTrueTypeSubset.smallerFont(full, characters("alpha"))).isSameAs(full);
    }

    @Test
    public void keepsTheFullFontWhenSubsettingIsForbidden() throws Exception {
        for (FontFixture fixture : Arrays.asList(FontFixture.gentium(), FontFixture.gentiumWithMetadata())) {
            byte[] full = fixture.embeddingFlags(0x0100).standalone();

            assertThat(SvgTrueTypeSubset.smallerFont(full, characters("alpha"))).isSameAs(full);
        }
    }

    @Test
    public void keepsTheFullFontForUnsupportedOrInvalidInput() {
        byte[] unsupported = gentium.clone();
        int gsub = tableStart(unsupported, "GSUB");
        ByteBuffer data = ByteBuffer.wrap(unsupported);
        int lookupList = gsub + (data.getShort(gsub + 8) & 0xffff);
        int lookup = lookupList + (data.getShort(lookupList + 2) & 0xffff);
        data.putShort(lookup, (short) 9);
        byte[] truncated = Arrays.copyOf(gentium, 10);

        assertThat(SvgTrueTypeSubset.smallerFont(unsupported, characters("alpha"))).isSameAs(unsupported);
        assertThat(SvgTrueTypeSubset.smallerFont(truncated, characters("alpha"))).isSameAs(truncated);
        assertThat(SvgTrueTypeSubset.smallerFont(gentium, characters("alpha \u0644\u0627"))).isSameAs(gentium);
    }

    @Test
    public void keepsTheFullFontWhenNoOutlinesCanBeRemoved() {
        BitSet characters = characters("alpha");
        byte[] onlyNeededOutlines = SvgTrueTypeSubset.smallerFont(gentium, characters);
        assertThat(onlyNeededOutlines.length).isLessThan(gentium.length);

        assertThat(SvgTrueTypeSubset.smallerFont(onlyNeededOutlines, characters)).isSameAs(onlyNeededOutlines);
    }

    @Test
    public void keepsEveryGlyphOfAMultipleSubstitution() throws Exception {
        Font original = font(gentium);
        int a = glyph(original, 'a'), one = glyph(original, '1'), nine = glyph(original, '9');
        byte[] multiple = expandAAndB(original);
        for (byte[] rule : Arrays.asList(lookup(2, multiple), lookup(7, extension(2, multiple)))) {
            byte[] full = withLookups(rule);
            assertThat(shapedGlyphs(full, "a")).containsExactly(a, one);

            byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("a"));

            assertThat(subset.length).isLessThan(full.length);
            assertThat(shapedGlyphs(subset, "a")).containsExactly(a, one);
            assertThat(tableBytes(subset, "GSUB")).containsExactly(tableBytes(full, "GSUB"));
            assertThat(outline(subset, a)).isNotEmpty().containsExactly(outline(full, a));
            assertThat(outline(subset, one)).isNotEmpty().containsExactly(outline(full, one));
            assertThat(outline(full, nine)).isNotEmpty();
            assertThat(outline(subset, nine)).isEmpty();
        }
    }

    @Test
    public void keepsAllAlternatesForReachableInputs() throws Exception {
        Font original = font(gentium);
        int a = glyph(original, 'a'), b = glyph(original, 'b');
        int one = glyph(original, '1'), two = glyph(original, '2'), nine = glyph(original, '9');
        byte[] alternates = words(1, 10, 2, 18, 24, 1, 2, a, b, 2, one, two, 1, nine);
        for (byte[] rule : Arrays.asList(lookup(3, alternates), lookup(7, extension(3, alternates)))) {
            byte[] full = withLookups(rule);

            byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("a"));

            assertThat(subset.length).isLessThan(full.length);
            assertThat(tableBytes(subset, "GSUB")).containsExactly(tableBytes(full, "GSUB"));
            for (int retained : new int[]{one, two})
                assertThat(outline(subset, retained)).isNotEmpty().containsExactly(outline(full, retained));
            assertThat(outline(full, nine)).isNotEmpty();
            assertThat(outline(subset, nine)).isEmpty();
        }
    }

    @Test
    public void keepsReverseSubstitutesRegardlessOfContext() throws Exception {
        Font original = font(gentium);
        int a = glyph(original, 'a'), b = glyph(original, 'b'), h = glyph(original, 'h');
        int one = glyph(original, '1');
        byte[] reverse = reverseChain(b, a, h, one);
        for (byte[] rule : Arrays.asList(lookup(8, reverse), lookup(7, extension(8, reverse)))) {
            byte[] full = withLookups(rule);
            assertThat(shapedGlyphs(full, "bah")).containsExactly(b, one, h);

            byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("bah"));

            assertThat(subset.length).isLessThan(full.length);
            assertThat(shapedGlyphs(subset, "bah")).containsExactly(b, one, h);
            assertThat(outline(subset, one)).isNotEmpty().containsExactly(outline(full, one));
            byte[] withoutContext = SvgTrueTypeSubset.smallerFont(full, characters("a"));
            assertThat(outline(withoutContext, one)).containsExactly(outline(full, one));
            assertThat(outline(withoutContext, b)).isEmpty();
            assertThat(outline(SvgTrueTypeSubset.smallerFont(full, characters("bh")), one)).isEmpty();
        }
    }

    @Test
    public void followsAlternatesIntoReverseSubstitutions() throws Exception {
        Font original = font(gentium);
        int a = glyph(original, 'a'), b = glyph(original, 'b'), h = glyph(original, 'h');
        int one = glyph(original, '1'), nine = glyph(original, '9');
        byte[] reverse = words(1, 14, 0, 0, 2, nine, one, 2, 2, a, a, 0, b, b, 1);
        byte[] full = withLookups(lookup(8, reverse), lookup(3, outputsFor(h, b)));

        byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("h"));

        assertThat(outline(subset, one)).isNotEmpty().containsExactly(outline(full, one));
        assertThat(outline(subset, nine)).isEmpty();
    }

    @Test
    public void keepsTheFullFontForInvalidReverseSubstitutions() {
        byte[] valid = reverseChain(1, 2, 3, 4);
        for (int field : new int[]{0, 2, 4, 6, 8, 10, 12, 14, 20, 26, 32, 34, 36}) {
            byte[] invalid = ByteBuffer.wrap(valid.clone()).putShort(field, (short) 0xffff).array();
            assertFullFont("invalid reverse field at " + field, lookup(8, invalid));
            assertFullFont("invalid extended reverse field at " + field, lookup(7, extension(8, invalid)));
        }
        assertFullFont("truncated lookahead", lookup(8, Arrays.copyOf(valid, valid.length - 1)));
        assertFullFont("missing backtrack", lookup(8, ByteBuffer.wrap(valid).putShort(6, (short) 0).array()));
    }

    @Test
    public void keepsLigatureOutputsAtComponentCountLimits() throws Exception {
        Font original = font(gentium);
        int a = glyph(original, 'a'), l = glyph(original, 'l'), one = glyph(original, '1');
        int[] remaining = new int[63];
        Arrays.fill(remaining, l);
        for (byte[] subtable : Arrays.asList(ligature(one, a), ligature(one, a, remaining))) {
            for (byte[] rule : Arrays.asList(lookup(4, subtable), lookup(7, extension(4, subtable)))) {
                byte[] full = withLookups(rule);

                byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("al"));

                assertThat(subset.length).isLessThan(full.length);
                assertThat(outline(subset, one)).isNotEmpty().containsExactly(outline(full, one));
                assertThat(outline(SvgTrueTypeSubset.smallerFont(full, characters("l")), one)).isEmpty();
            }
        }
    }

    @Test
    public void keepsTheFullFontForInvalidLigatureComponentCounts() {
        byte[] zero = ByteBuffer.wrap(ligature(2, 1)).putShort(14, (short) 0).array();
        byte[] tooMany = ligature(2, 1, new int[64]);
        for (byte[] subtable : Arrays.asList(zero, tooMany)) {
            assertFullFont("direct ligature", lookup(4, subtable));
            assertFullFont("extended ligature", lookup(7, extension(4, subtable)));
        }
    }

    @Test
    public void keepsGlyphsReachedThroughExtendedLookups() throws Exception {
        Font original = font(gentium);
        int a = glyph(original, 'a'), b = glyph(original, 'b'), h = glyph(original, 'h');
        int e = glyph(original, 'e'), l = glyph(original, 'l');
        int one = glyph(original, '1'), nine = glyph(original, '9');
        byte[] expand = outputsFor(e, e, l);
        byte[] distant = join(words(1, 1, 1, 0), new byte[65536 - 8], single(a, e));
        byte[] full = withLookups(lookup(7, extension(4, ligature(one, e, l))),
                lookup(7, extension(2, expand)), lookup(7, extension(1, single(b, h)), distant));
        makeComposite(full, one, nine);

        byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("a"));

        assertThat(subset.length).isLessThan(full.length);
        for (int retained : new int[]{e, l, one, nine})
            assertThat(outline(subset, retained)).isNotEmpty().containsExactly(outline(full, retained));
        assertThat(outline(full, h)).isNotEmpty();
        assertThat(outline(subset, h)).isEmpty();
    }

    @Test
    public void retainsActionsOfExtendedContextLookups() throws Exception {
        Font original = font(gentium);
        int a = glyph(original, 'a'), one = glyph(original, '1'), nine = glyph(original, '9');
        byte[] context = extension(5, words(3, 1, 1, 12, 0, 1, 1, 1, a));
        byte[] chained = extension(6, words(3, 0, 1, 16, 0, 1, 0, 1, 1, 1, a));
        for (byte[] wrapper : Arrays.asList(context, chained)) {
            byte[] full = withLookups(lookup(7, wrapper), lookup(1, single(a, one)));

            byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("a"));

            assertThat(shapedGlyphs(full, "a")).containsExactly(one);
            assertThat(shapedGlyphs(subset, "a")).containsExactly(one);
            assertThat(outline(subset, one)).isNotEmpty().containsExactly(outline(full, one));
            assertThat(outline(subset, nine)).isEmpty();
        }
    }

    @Test
    public void keepsTheFullFontForInvalidExtensions() throws Exception {
        byte[] target = single(1, 2);
        byte[] valid = extension(1, target);
        assertFullFont("no subtables", lookup(7));
        assertFullFont("unknown format", lookup(7, join(words(2, 1, 0, 8), target)));
        assertFullFont("nested", lookup(7, extension(7, valid)));
        assertFullFont("unsupported target", lookup(7, extension(9, target)));
        assertFullFont("mixed target types", lookup(7, valid, extension(2, expandAAndB(font(gentium)))));
        assertFullFont("truncated second header", lookup(7, valid, words(1, 1, 0)));
        assertFullFont("zero offset", lookup(7, words(1, 1, 0, 0)));
        assertFullFont("inside header", lookup(7, words(1, 1, 0, 2)));
        assertFullFont("outside table", lookup(7, words(1, 1, 0, 40)));
        assertFullFont("overflow", lookup(7, words(1, 1, 0xffff, 0xffff)));
        assertFullFont("missing context target", lookup(7, words(1, 6, 0, 8)));
    }

    @Test
    public void subsetsWhenEmptySequencesAreUnreachable() throws Exception {
        Font original = font(gentium);
        int a = glyph(original, 'a'), one = glyph(original, '1'), nine = glyph(original, '9');
        byte[] empty = outputsFor(nine);
        byte[] valid = outputsFor(a, a, one);
        for (byte[] rule : Arrays.asList(lookup(2, empty, valid), lookup(7, extension(2, empty), extension(2, valid)))) {
            byte[] full = withLookups(rule);

            byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("a"));

            assertThat(subset.length).isLessThan(full.length);
            assertThat(tableBytes(subset, "GSUB")).containsExactly(tableBytes(full, "GSUB"));
            assertThat(outline(subset, one)).isNotEmpty().containsExactly(outline(full, one));
            assertThat(outline(full, nine)).isNotEmpty();
            assertThat(outline(subset, nine)).isEmpty();
        }
    }

    @Test
    public void keepsTheFullFontForReachableEmptySequences() throws Exception {
        Font original = font(gentium);
        int a = glyph(original, 'a'), one = glyph(original, '1'), nine = glyph(original, '9');
        byte[] empty = outputsFor(nine);
        for (byte[] rule : Arrays.asList(lookup(2, empty), lookup(7, extension(2, empty)))) {
            byte[] direct = withLookups(rule);
            byte[] indirect = withLookups(rule, lookup(1, single(one, nine)), lookup(1, single(a, one)));

            assertThat(SvgTrueTypeSubset.smallerFont(direct, characters("9"))).isSameAs(direct);
            assertThat(SvgTrueTypeSubset.smallerFont(indirect, characters("a"))).isSameAs(indirect);
        }
    }

    @Test
    public void keepsTheFullFontForInvalidMultipleSubstitutions() throws Exception {
        byte[] empty = outputsFor(glyph(font(gentium), '9'));
        assertFullFont("empty alternate set", lookup(3, empty));
        assertFullFont("empty extended alternate set", lookup(7, extension(3, empty)));
        assertFullFont("invalid empty sequence input", lookup(2, outputsFor(0xffff)));
        assertFullFont("empty sequence exceeds budget", lookup(2, empty), lookup(2, outputsFor(1, new int[32768])));
        byte[] valid = outputsFor(1, 2);
        byte[] wrongFormat = ByteBuffer.wrap(valid.clone()).putShort(0, (short) 2).array();
        byte[] wrongCount = ByteBuffer.wrap(valid.clone()).putShort(4, (short) 0).array();
        byte[] missingSequence = ByteBuffer.wrap(valid.clone()).putShort(6, (short) 0).array();
        byte[] insideHeader = ByteBuffer.wrap(valid.clone()).putShort(6, (short) 4).array();
        for (int type : new int[]{2, 3}) {
            assertFullFont("unknown format", lookup(type, wrongFormat));
            assertFullFont("coverage mismatch", lookup(type, wrongCount));
            assertFullFont("zero offset", lookup(type, missingSequence));
            assertFullFont("inside header", lookup(type, insideHeader));
            assertFullFont("truncated sequence", lookup(type, Arrays.copyOf(valid, valid.length - 1)));
            assertFullFont("invalid input", lookup(type, outputsFor(0xffff, 2)));
            assertFullFont("invalid output", lookup(type, outputsFor(1, 0xffff)));
            byte[] large = outputsFor(1, new int[32768]);
            assertFullFont("too many outputs", lookup(1, single(1, 2)), lookup(type, large));
        }
    }

    private void assertFullFont(String reason, byte[]... lookups) {
        byte[] full = withLookups(lookups);
        assertThat(SvgTrueTypeSubset.smallerFont(full, characters("alpha"))).as(reason).isSameAs(full);
    }

    private byte[] withLookups(byte[]... lookups) {
        FontFixture fixture = new FontFixture(gentium);
        fixture.tables.put("GSUB", requiredFeature(lookups));
        return fixture.standalone();
    }

    private static void makeComposite(byte[] font, int glyph, int component) {
        int glyf = tableStart(font, "glyf");
        int start = glyf + outlineOffset(font, glyph);
        int end = glyf + outlineOffset(font, glyph + 1);
        byte[] reference = outline(font, component);
        assertThat(end - start).isGreaterThanOrEqualTo(16);
        Arrays.fill(font, start, end, (byte) 0);
        ByteBuffer composite = ByteBuffer.wrap(font, start, end - start);
        composite.putShort((short) -1).put(reference, 2, 8);
        putWords(composite, 2, component, 0); // Use the component at offset (0, 0).
    }

    private static byte[] withLongOffsets(byte[] font) {
        int record = tableRecord(font, "loca");
        ByteBuffer source = ByteBuffer.wrap(font);
        int oldOffset = source.getInt(record + 8), oldLength = source.getInt(record + 12);
        int newOffset = (font.length + 3) & ~3;
        ByteBuffer copy = ByteBuffer.wrap(Arrays.copyOf(font, newOffset + oldLength * 2));
        copy.putShort(tableStart(font, "head") + 50, (short) 1);
        copy.putInt(record + 8, newOffset).putInt(record + 12, oldLength * 2);
        ((Buffer) copy).position(newOffset);
        for (int i = 0; i < oldLength; i += 2)
            copy.putInt((source.getShort(oldOffset + i) & 0xffff) * 2);
        return copy.array();
    }

    private static int[] shapedGlyphs(byte[] font, String text) throws Exception {
        GlyphVector glyphs = font(font).layoutGlyphVector(CONTEXT, text.toCharArray(), 0, text.length(), Font.LAYOUT_LEFT_TO_RIGHT);
        return glyphs.getGlyphCodes(0, glyphs.getNumGlyphs(), null);
    }

    private static Font font(byte[] bytes) throws Exception {
        return Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes)).deriveFont(20f);
    }

    private static int glyph(Font font, char character) {
        return font.createGlyphVector(CONTEXT, new char[]{character}).getGlyphCode(0);
    }

    private static byte[] outline(byte[] font, int glyph) {
        int start = tableStart(font, "glyf");
        return Arrays.copyOfRange(font, start + outlineOffset(font, glyph), start + outlineOffset(font, glyph + 1));
    }

    private static int outlineOffset(byte[] font, int glyph) {
        ByteBuffer data = ByteBuffer.wrap(font);
        int loca = tableStart(font, "loca");
        return data.getShort(tableStart(font, "head") + 50) == 0 ? (data.getShort(loca + 2 * glyph) & 0xffff) * 2
                : data.getInt(loca + 4 * glyph);
    }

    private static byte[] tableBytes(byte[] font, String tag) {
        int record = tableRecord(font, tag);
        ByteBuffer data = ByteBuffer.wrap(font);
        int start = data.getInt(record + 8);
        return Arrays.copyOfRange(font, start, start + data.getInt(record + 12));
    }

    private static int tableStart(byte[] font, String tag) {
        return ByteBuffer.wrap(font).getInt(tableRecord(font, tag) + 8);
    }

    private static int tableRecord(byte[] font, String tag) {
        ByteBuffer data = ByteBuffer.wrap(font);
        for (int i = 0, count = data.getShort(4) & 0xffff; i < count; i++) {
            int record = 12 + i * 16;
            if (new String(font, record, 4, StandardCharsets.US_ASCII).equals(tag))
                return record;
        }
        throw new AssertionError("Missing " + tag);
    }

    private static void putWords(ByteBuffer data, int... values) {
        for (int value : values)
            data.putShort((short) value);
    }

    private static BitSet characters(String text) {
        BitSet characters = new BitSet();
        text.codePoints().forEach(characters::set);
        return characters;
    }
}
