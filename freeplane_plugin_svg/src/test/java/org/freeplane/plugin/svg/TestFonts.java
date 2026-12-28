package org.freeplane.plugin.svg;

import java.awt.Font;
import java.awt.FontFormatException;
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

class TestFonts {
    static Font loadFont(Path file) throws IOException, FontFormatException {
        try (InputStream input = Files.newInputStream(file)) {
            return Font.createFont(Font.TRUETYPE_FONT, input);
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

    private static int tableRecord(ByteBuffer font, String tag) {
        int count = Short.toUnsignedInt(font.getShort(4));
        for (int i = 0; i < count; i++) {
            int record = 12 + 16 * i;
            if (tag.equals(new String(font.array(), record, 4, StandardCharsets.US_ASCII)))
                return record;
        }
        throw new AssertionError("Inter Regular has no " + tag + " table");
    }

    private static int checksum(ByteBuffer font, int start, int length) {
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
