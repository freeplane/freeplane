package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;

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
        int ligature = glyph(gentiumFont, '1'), component = glyph(gentiumFont, '9');
        byte[] full = gentium.clone();
        addRequiredLigature(full, a, l, ligature);
        makeComposite(full, ligature, component);

        byte[] subset = SvgTrueTypeSubset.smallerFont(full, characters("al"));

        assertThat(subset.length).isLessThan(full.length);
        assertThat(shapedGlyphs(full, "al")).containsExactly(ligature);
        assertThat(shapedGlyphs(subset, "al")).containsExactly(ligature);
        assertThat(outline(subset, ligature)).isNotEmpty().containsExactly(outline(full, ligature));
        assertThat(outline(subset, component)).isNotEmpty().containsExactly(outline(full, component));
        assertThat(tableBytes(subset, "GSUB")).containsExactly(tableBytes(full, "GSUB"));
        assertThat(outline(SvgTrueTypeSubset.smallerFont(full, characters("a")), ligature)).isEmpty();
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
        data.putShort(lookup, (short) 2);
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

    private static void addRequiredLigature(byte[] font, int first, int second, int ligature) {
        ByteBuffer gsub = ByteBuffer.wrap(font);
        ((Buffer) gsub).position(tableStart(font, "GSUB"));
        gsub.putInt(0x00010000);
        putWords(gsub, 10, 28, 42);
        putWords(gsub, 1);
        gsub.putInt(0x44464c54); // DFLT script
        putWords(gsub, 8, 4, 0, 0, 0, 0); // Default language requires feature 0.
        putWords(gsub, 1);
        gsub.putInt(0x726c6967); // rlig feature
        putWords(gsub, 8, 0, 1, 0);
        putWords(gsub, 1, 4, 4, 0, 1, 8); // One ligature lookup with one subtable.
        putWords(gsub, 1, 18, 1, 8, 1, 4, ligature, 2, second, 1, 1, first);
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
