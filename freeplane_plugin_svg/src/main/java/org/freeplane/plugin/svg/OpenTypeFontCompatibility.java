package org.freeplane.plugin.svg;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.apache.fontbox.ttf.NameRecord;
import org.apache.fontbox.ttf.TTFTable;
import org.apache.fontbox.ttf.TrueTypeFont;

class OpenTypeFontCompatibility {
    private static final int NAME_RECORD_SIZE = 12;
    private static final int ENCODING_RECORD_SIZE = 8;
    private static final int WINDOWS_BMP = 0x00030001;
    private static final int WINDOWS_FULL = 0x0003000a;
    private static final long WINDOWS_POSTSCRIPT_NAME = 0x0003000104090006L;

    private OpenTypeFontCompatibility() {
    }

    static byte[] correctStandaloneName(TrueTypeFont font, int signature) throws IOException {
        Map<String, TTFTable> source = font.getTableMap();
        if (source.containsKey("fvar") || source.containsKey("CFF2"))
            throw new IOException("Unsupported font for name correction");
        ByteBuffer names = ByteBuffer.wrap(font.getTableBytes(source.get("name")));
        ByteBuffer corrected = completeNames(names);
        if (corrected == names)
            throw new IOException("No missing Windows PostScript name");
        Map<String, ByteBuffer> tables = new HashMap<>();
        tables.put("name", corrected);
        for (Map.Entry<String, TTFTable> table : source.entrySet()) {
            String tag = table.getKey();
            if (!"DSIG".equals(tag) && !"name".equals(tag))
                tables.put(tag, ByteBuffer.wrap(font.getTableBytes(table.getValue())));
        }
        return OpenTypeFontWriter.write(signature, tables);
    }

    static void completeRecords(Map<String, ByteBuffer> tables) throws IOException {
        ByteBuffer names = tables.get("name");
        ByteBuffer mappings = tables.get("cmap");
        if (names == null || names.limit() < 6 || mappings == null || mappings.limit() < 4)
            throw new IOException("Missing or incomplete font names or character mappings");
        tables.put("name", completeNames(names));
        tables.put("cmap", completeMappings(mappings));
    }

    private static ByteBuffer completeNames(ByteBuffer names) throws IOException {
        int count = unsignedShort(names, 2);
        int start = unsignedShort(names, 4);
        int end = 6 + NAME_RECORD_SIZE * count;
        if (start < end || start > names.limit())
            throw new IOException("Invalid name table");
        String macName = null;
        boolean hasWindowsName = false;
        int insertion = end;
        for (int record = 6; record < end; record += NAME_RECORD_SIZE) {
            int length = unsignedShort(names, record + 8);
            int offset = start + unsignedShort(names, record + 10);
            if (offset > names.limit() - length)
                throw new IOException("Invalid name string");
            if (Long.compareUnsigned(names.getLong(record), WINDOWS_POSTSCRIPT_NAME) > 0)
                insertion = Math.min(insertion, record);
            if (unsignedShort(names, record + 6) != NameRecord.NAME_POSTSCRIPT_NAME)
                continue;
            int platform = unsignedShort(names, record);
            int language = unsignedShort(names, record + 4);
            if (platform == NameRecord.PLATFORM_WINDOWS && language == NameRecord.LANGUAGE_WINDOWS_EN_US)
                hasWindowsName = true;
            if (platform == NameRecord.PLATFORM_MACINTOSH && unsignedShort(names, record + 2) == 0 && language == 0) {
                String value = new String(names.array(), offset, length, StandardCharsets.US_ASCII);
                if (macName != null && !macName.equals(value))
                    throw new IOException("Ambiguous PostScript name");
                macName = value;
            }
        }
        if (hasWindowsName || macName == null || unsignedShort(names, 0) != 0)
            return names;
        if (macName.isEmpty() || macName.length() > 63
                || !macName.chars().allMatch(c -> c >= 33 && c <= 126 && "[](){}<>/%".indexOf(c) < 0))
            throw new IOException("Invalid PostScript name");
        int stringOffset = names.limit() - start;
        if (start + NAME_RECORD_SIZE > 65535 || stringOffset > 65535)
            throw new IOException("Name table offsets exceed 16 bits");
        byte[] text = macName.getBytes(StandardCharsets.UTF_16BE);
        ByteBuffer result = ByteBuffer.allocate(names.limit() + NAME_RECORD_SIZE + text.length);
        result.putShort((short) 0).putShort((short) (count + 1)).putShort((short) (start + NAME_RECORD_SIZE));
        result.put(names.array(), 6, insertion - 6);
        result.putLong(WINDOWS_POSTSCRIPT_NAME).putShort((short) text.length).putShort((short) stringOffset);
        result.put(names.array(), insertion, names.limit() - insertion).put(text);
        return ByteBuffer.wrap(result.array());
    }

    private static ByteBuffer completeMappings(ByteBuffer mappings) throws IOException {
        int count = unsignedShort(mappings, 2);
        int end = 4 + ENCODING_RECORD_SIZE * count;
        if (unsignedShort(mappings, 0) != 0 || end > mappings.limit())
            throw new IOException("Invalid character map");
        int target = 0;
        int encoding = 0;
        boolean hasWindowsMapping = false;
        for (int record = 4; record < end; record += ENCODING_RECORD_SIZE) {
            int key = mappings.getInt(record);
            int offset = mappings.getInt(record + 4);
            if (offset < end || offset > mappings.limit() - 2)
                throw new IOException("Invalid character map offset");
            int format = unsignedShort(mappings, offset);
            if (format == 4 || format == 12)
                checkMappingRange(mappings, offset, format);
            if (key == WINDOWS_BMP || key == WINDOWS_FULL)
                hasWindowsMapping = true;
            if (format == 12 && key == 4) {
                encoding = WINDOWS_FULL;
                target = offset;
            } else if (format == 4 && (key == 1 || key == 3) && encoding == 0) {
                encoding = WINDOWS_BMP;
                target = offset;
            }
        }
        if (hasWindowsMapping || target == 0)
            return mappings;
        if (count == 65535 || mappings.limit() > Integer.MAX_VALUE - ENCODING_RECORD_SIZE)
            throw new IOException("Character map is too large");
        ByteBuffer result = ByteBuffer.allocate(mappings.limit() + ENCODING_RECORD_SIZE);
        result.putShort((short) 0).putShort((short) (count + 1));
        boolean inserted = false;
        for (int record = 4; record < end; record += ENCODING_RECORD_SIZE) {
            int key = mappings.getInt(record);
            if (!inserted && Integer.compareUnsigned(key, encoding) > 0) {
                result.putInt(encoding).putInt(target + ENCODING_RECORD_SIZE);
                inserted = true;
            }
            result.putInt(key).putInt(mappings.getInt(record + 4) + ENCODING_RECORD_SIZE);
        }
        if (!inserted)
            result.putInt(encoding).putInt(target + ENCODING_RECORD_SIZE);
        result.put(mappings.array(), end, mappings.limit() - end);
        return ByteBuffer.wrap(result.array());
    }

    private static void checkMappingRange(ByteBuffer mappings, int offset, int format) throws IOException {
        int remaining = mappings.limit() - offset;
        int minimumLength = format == 4 ? 24 : 16;
        if (remaining < minimumLength)
            throw new IOException("Truncated Unicode mapping");
        int length = format == 4 ? unsignedShort(mappings, offset + 2) : mappings.getInt(offset + 4);
        if (length < minimumLength || length > remaining)
            throw new IOException("Invalid Unicode mapping length");
    }

    private static int unsignedShort(ByteBuffer data, int offset) {
        return Short.toUnsignedInt(data.getShort(offset));
    }
}
