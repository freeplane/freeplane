package org.freeplane.plugin.svg;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

import org.freeplane.view.swing.map.DynamicSvgTestMap;

class FontFixture {
    final Map<String, byte[]> tables = new TreeMap<>();
    int signature;

    static FontFixture gentium() throws IOException {
        return new FontFixture(DynamicSvgTestMap.gentiumBytes());
    }

    static FontFixture gentiumWithMetadata() throws IOException {
        FontFixture face = gentium();
        byte[] designLanguages = "Latn".getBytes(StandardCharsets.US_ASCII);
        byte[] supportedLanguages = "Latn, Grek".getBytes(StandardCharsets.US_ASCII);
        int dataStart = 16 + 2 * 12;
        ByteBuffer meta = ByteBuffer.allocate(dataStart + designLanguages.length + supportedLanguages.length);
        meta.putInt(1).putInt(0).putInt(0).putInt(2);
        meta.put("dlng".getBytes(StandardCharsets.US_ASCII)).putInt(dataStart).putInt(designLanguages.length);
        meta.put("slng".getBytes(StandardCharsets.US_ASCII)).putInt(dataStart + designLanguages.length)
                .putInt(supportedLanguages.length);
        meta.put(designLanguages).put(supportedLanguages);
        face.tables.put("meta", meta.array());
        return face;
    }

    static FontFixture inter() throws IOException {
        return new FontFixture(DynamicSvgTestMap.bundledFontBytes("Inter-Regular.otf"));
    }

    static FontFixture italic() throws IOException {
        return new FontFixture(DynamicSvgTestMap.bundledFontBytes("Inter-Italic.otf"));
    }

    static FontFixture other() throws IOException {
        return new FontFixture(TestFonts.renamedInterRegular(DynamicSvgTestMap.bundledFontBytes("Inter-Regular.otf")));
    }

    FontFixture(byte[] source) {
        ByteBuffer font = ByteBuffer.wrap(source);
        signature = font.getInt();
        int count = Short.toUnsignedInt(font.getShort());
        for (int i = 0; i < count; i++) {
            int record = 12 + 16 * i;
            String name = new String(source, record, 4, StandardCharsets.US_ASCII);
            int start = font.getInt(record + 8);
            int length = font.getInt(record + 12);
            tables.put(name, Arrays.copyOfRange(source, start, start + length));
        }
        table("head").putInt(8, 0);
    }

    ByteBuffer table(String tag) {
        return ByteBuffer.wrap(tables.get(tag));
    }

    FontFixture embeddingFlags(int flags) {
        table("OS/2").putShort(8, (short) flags);
        return this;
    }

    Font font() throws IOException, FontFormatException {
        return Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(standalone()));
    }

    byte[] standalone() {
        return encode(0, this);
    }

    static Path collection(Path file, FontFixture... members) throws IOException {
        return Files.write(file, encode(1, members));
    }

    static byte[] encode(int version, FontFixture... members) {
        int header = version == 0 ? 0 : 12 + members.length * 4 + (version == 2 ? 12 : 0);
        int directoryEnd = header;
        int capacity = 0;
        for (FontFixture member : members) {
            directoryEnd += 12 + member.tables.size() * 16;
            for (byte[] bytes : member.tables.values())
                capacity += (bytes.length + 3) & ~3;
        }
        ByteBuffer file = ByteBuffer.allocate(directoryEnd + capacity);
        if (version != 0)
            file.putInt(0x74746366).putInt(version << 16).putInt(members.length);
        Map<ByteBuffer, Integer> offsets = new HashMap<>();
        int directory = header;
        int nextTable = directoryEnd;
        for (int index = 0; index < members.length; index++) {
            if (version != 0)
                file.putInt(12 + index * 4, directory);
            FontFixture member = members[index];
            int count = member.tables.size();
            int power = 31 - Integer.numberOfLeadingZeros(count);
            file.putInt(directory, member.signature).putShort(directory + 4, (short) count);
            file.putShort(directory + 6, (short) (16 << power)).putShort(directory + 8, (short) power);
            file.putShort(directory + 10, (short) (16 * count - (16 << power)));
            directory += 12;
            for (Map.Entry<String, byte[]> entry : member.tables.entrySet()) {
                byte[] bytes = entry.getValue();
                ByteBuffer contents = ByteBuffer.wrap(bytes);
                Integer offset = offsets.get(contents);
                if (offset == null) {
                    offset = nextTable;
                    offsets.put(contents, offset);
                    System.arraycopy(bytes, 0, file.array(), offset, bytes.length);
                    nextTable += (bytes.length + 3) & ~3;
                }
                System.arraycopy(entry.getKey().getBytes(StandardCharsets.US_ASCII), 0, file.array(), directory, 4);
                file.putInt(directory + 4, TestFonts.checksum(file, offset, bytes.length));
                file.putInt(directory + 8, offset).putInt(directory + 12, bytes.length);
                directory += 16;
            }
        }
        if (version == 0) {
            int head = file.getInt(TestFonts.tableRecord(file, "head") + 8);
            file.putInt(head + 8, 0xb1b0afba - TestFonts.checksum(file, 0, nextTable));
        }
        return Arrays.copyOf(file.array(), nextTable);
    }

    static FontFixture macNameGentium() throws IOException {
        FontFixture face = gentium();
        face.tables.put("name", gentiumNames(false));
        return face;
    }

    FontFixture weight(int weight) {
        table("OS/2").putShort(4, (short) weight);
        return this;
    }

    static FontFixture macGentium() throws IOException {
        FontFixture face = macNameGentium();
        face.removeWindowsMappings();
        return face;
    }

    static FontFixture compatibleGentium() throws IOException {
        FontFixture face = gentium();
        face.tables.put("name", gentiumNames(true));
        return face;
    }

    private static byte[] gentiumNames(boolean includeWindowsName) {
        String[] names = {"GentiumBasic", "Gentium Basic", "Regular", "Gentium Basic", "GentiumBasic"};
        int[] ids = {6, 1, 2, 4, 6};
        int count = includeWindowsName ? 5 : 4;
        int start = 6 + 12 * count;
        ByteBuffer data = ByteBuffer.allocate(256);
        data.putShort((short) 0).putShort((short) count).putShort((short) start);
        int offset = 0;
        for (int i = 0; i < count; i++) {
            byte[] name = names[i].getBytes(i == 0 ? StandardCharsets.US_ASCII : StandardCharsets.UTF_16BE);
            data.putInt(i == 0 ? 0x10000 : 0x30001).putShort((short) (i == 0 ? 0 : 0x409));
            data.putShort((short) ids[i]).putShort((short) name.length).putShort((short) offset);
            System.arraycopy(name, 0, data.array(), start + offset, name.length);
            offset += name.length;
        }
        return Arrays.copyOf(data.array(), start + offset);
    }

    ByteBuffer useMacRomanFormatSix(int first, int count) {
        ByteBuffer cmap = table("cmap");
        for (int i = 0; i < cmap.getShort(2); i++) {
            int record = 4 + 8 * i;
            if (cmap.getInt(record) != 0x00010000)
                continue;
            int start = cmap.getInt(record + 4);
            if (cmap.getShort(start) != 0 || start + 262 != cmap.limit())
                throw new IllegalArgumentException("Expected a final Mac Roman format 0 map");
            int length = 10 + count * 2;
            byte[] updated = Arrays.copyOf(cmap.array(), start + length);
            ByteBuffer map = ByteBuffer.wrap(updated, start, length).slice();
            map.putShort((short) 6).putShort((short) length).putShort((short) 0);
            map.putShort((short) first).putShort((short) count);
            for (int code = first; code < first + count; code++)
                map.putShort((short) (cmap.get(start + 6 + code) & 0xff));
            tables.put("cmap", updated);
            return map;
        }
        throw new IllegalArgumentException("Missing Mac Roman character map");
    }

    void removeWindowsMappings() {
        ByteBuffer source = table("cmap");
        int count = source.getShort(2);
        int kept = 0;
        while (kept < count && source.getShort(4 + 8 * kept) != 3)
            kept++;
        int removed = (count - kept) * 8;
        ByteBuffer result = ByteBuffer.allocate(source.limit() - removed);
        result.putShort((short) 0).putShort((short) kept);
        for (int i = 0; i < kept; i++)
            result.putInt(source.getInt(4 + 8 * i)).putInt(source.getInt(8 + 8 * i) - removed);
        int end = 4 + 8 * count;
        result.put(source.array(), end, source.limit() - end);
        tables.put("cmap", result.array());
    }
}
