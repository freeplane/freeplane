package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.fontbox.ttf.NameRecord;
import org.apache.fontbox.ttf.OTFParser;
import org.apache.fontbox.ttf.OpenTypeFont;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.freeplane.view.swing.map.DynamicSvgTestMap;

class TestFonts {
    static Font gentium(float size) throws IOException, FontFormatException {
        return Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(DynamicSvgTestMap.gentiumBytes()))
                .deriveFont(size);
    }

    static GlyphVector withoutOutline(GlyphVector painted) {
        GlyphVector glyph = mock(GlyphVector.class, delegatesTo(painted));
        doReturn(new Path2D.Float()).when(glyph).getGlyphOutline(anyInt(), anyFloat(), anyFloat());
        doReturn(new Path2D.Float()).when(glyph).getGlyphOutline(anyInt());
        return glyph;
    }

    static Font loadFont(Path file) throws IOException, FontFormatException {
        try (InputStream input = Files.newInputStream(file)) {
            return Font.createFont(Font.TRUETYPE_FONT, input);
        }
    }

    static void assertSameGlyphs(byte[] expected, byte[] actual) throws Exception {
        assertSameGlyphs(expected, actual, "alpha");
    }

    static void assertSameGlyphs(byte[] expected, byte[] actual, String text) throws Exception {
        Font reference = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(expected)).deriveFont(18f);
        Font extracted = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(actual)).deriveFont(18f);
        assertThat(extracted.getPSName()).isEqualTo(reference.getPSName());
        FontRenderContext context = new FontRenderContext(new AffineTransform(), true, true);
        GlyphVector before = reference.createGlyphVector(context, text);
        GlyphVector after = extracted.createGlyphVector(context, text);
        for (int i = 0; i < before.getNumGlyphs(); i++) {
            assertThat(after.getGlyphCode(i)).isEqualTo(before.getGlyphCode(i));
            assertThat(after.getGlyphMetrics(i).getAdvance()).isEqualTo(before.getGlyphMetrics(i).getAdvance());
            Area expectedOutline = new Area(before.getGlyphOutline(i));
            Area actualOutline = new Area(after.getGlyphOutline(i));
            assertThat(actualOutline.equals(expectedOutline)).as("outline of glyph %s in %s", i, text).isTrue();
        }
    }

    static byte[] renamedInterRegular(byte[] original) {
        ByteBuffer font = ByteBuffer.wrap(original.clone());
        int nameRecord = tableRecord(font, "name");
        int names = font.getInt(nameRecord + 8);
        int strings = names + Short.toUnsignedInt(font.getShort(names + 4));
        int count = Short.toUnsignedInt(font.getShort(names + 2));
        for (int i = 0; i < count; i++) {
            int record = names + 6 + 12 * i;
            int id = font.getShort(record + 6);
            if (id == NameRecord.NAME_FONT_FAMILY_NAME || id == NameRecord.NAME_FULL_FONT_NAME
                    || id == NameRecord.NAME_POSTSCRIPT_NAME) {
                int offset = strings + Short.toUnsignedInt(font.getShort(record + 10));
                int length = Short.toUnsignedInt(font.getShort(record + 8));
                String value = new String(font.array(), offset, length, StandardCharsets.UTF_16BE);
                byte[] replacement = value.replace("Inter", "Other").getBytes(StandardCharsets.UTF_16BE);
                System.arraycopy(replacement, 0, font.array(), offset, length);
            }
        }
        font.putInt(nameRecord + 4, checksum(font, names, font.getInt(nameRecord + 12)));
        int adjustment = font.getInt(tableRecord(font, "head") + 8) + 8;
        font.putInt(adjustment, 0);
        font.putInt(adjustment, 0xB1B0AFBA - checksum(font, 0, font.limit()));
        return font.array();
    }

    static int tableRecord(ByteBuffer font, String tag) {
        int count = Short.toUnsignedInt(font.getShort(4));
        for (int i = 0; i < count; i++) {
            int record = 12 + 16 * i;
            if (tag.equals(new String(font.array(), record, 4, StandardCharsets.US_ASCII)))
                return record;
        }
        throw new AssertionError("Inter Regular has no " + tag + " table");
    }

    static int checksum(ByteBuffer font, int start, int length) {
        int sum = 0;
        for (int offset = start; offset < start + length; offset += 4)
            sum += font.getInt(offset);
        return sum;
    }

    static String cffName(byte[] bytes) throws IOException {
        try (RandomAccessReadBuffer input = new RandomAccessReadBuffer(bytes);
                OpenTypeFont font = new OTFParser().parse(input)) {
            return font.getCFF().getFont().getName();
        }
    }
}
