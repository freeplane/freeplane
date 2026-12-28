package org.freeplane.plugin.svg;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.fontbox.ttf.FontHeaders;
import org.apache.fontbox.ttf.TrueTypeCollection;
import org.apache.pdfbox.io.RandomAccessRead;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;

class FontCollection {
    private static final int COLLECTION = 0x74746366;
    private static final int TRUE_TYPE = 0x00010000;
    private static final int OPEN_TYPE = 0x4f54544f;
    private static final int MAX_MEMBERS = 1024;
    private static final int RECORD_SIZE = 16;

    static class Member {
        final int index;
        final FontHeaders headers;
        final boolean hasCffOutlines;
        final boolean isSupported;

        private Member(int index, FontHeaders headers, int signature) {
            this.index = index;
            this.headers = headers;
            hasCffOutlines = signature == OPEN_TYPE;
            isSupported = signature != 0;
        }
    }

    private FontCollection() {
    }

    static List<Member> inspect(Path path) throws IOException {
        int[] signatures;
        try (RandomAccessRead input = new RandomAccessReadBufferedFile(path)) {
            long[] offsets = memberOffsets(input);
            signatures = new int[offsets.length];
            for (int i = 0; i < offsets.length; i++)
                signatures[i] = new Directory(input, offsets[i]).supportedSignature();
        }
        List<Member> members = new ArrayList<>(signatures.length);
        TrueTypeCollection.processAllFontHeaders(path.toFile(), headers -> {
            int index = members.size();
            if (index >= signatures.length)
                throw new IllegalArgumentException("Unexpected collection member");
            members.add(new Member(index, headers, signatures[index]));
        });
        if (members.size() != signatures.length)
            throw new IOException("Incomplete collection headers");
        return members;
    }

    static byte[] extract(Path path, int memberIndex) throws IOException {
        try (RandomAccessRead input = new RandomAccessReadBufferedFile(path)) {
            long[] offsets = memberOffsets(input);
            if (memberIndex < 0 || memberIndex >= offsets.length)
                throw new IOException("Invalid collection member index");
            Directory directory = new Directory(input, offsets[memberIndex]);
            int signature = directory.supportedSignature();
            if (signature == 0)
                throw new IOException("Unsupported collection member");
            Map<String, ByteBuffer> tables = directory.readTables(input);
            CollectionFontCompatibility.completeRecords(tables);
            return OpenTypeFontWriter.write(signature, tables);
        }
    }

    private static long[] memberOffsets(RandomAccessRead input) throws IOException {
        ByteBuffer header = read(input, 0, 12);
        int version = header.getInt(4);
        int count = header.getInt(8);
        if (header.getInt(0) != COLLECTION || (version != 0x10000 && version != 0x20000)
                || count < 1 || count > MAX_MEMBERS)
            throw new IOException("Invalid font collection header");
        ByteBuffer directory = read(input, 12, 4 * count + (version == 0x20000 ? 12 : 0));
        long[] offsets = new long[count];
        for (int i = 0; i < count; i++) {
            offsets[i] = Integer.toUnsignedLong(directory.getInt());
            if (offsets[i] < 12 + directory.limit() || offsets[i] > input.length() - 12)
                throw new IOException("Invalid collection member offset");
        }
        return offsets;
    }

    private static ByteBuffer read(RandomAccessRead input, long offset, int length) throws IOException {
        if (length < 0 || offset < 0 || offset > input.length() - length)
            throw new IOException("Invalid font data range");
        input.seek(offset);
        byte[] bytes = new byte[length];
        input.readFully(bytes);
        return ByteBuffer.wrap(bytes);
    }

    private static class Directory {
        private final int signature;
        private final ByteBuffer records;
        private final Set<String> tags = new HashSet<>();

        Directory(RandomAccessRead input, long offset) throws IOException {
            ByteBuffer header = read(input, offset, 12);
            signature = header.getInt();
            int count = Short.toUnsignedInt(header.getShort());
            if (count < 1 || count > 4095)
                throw new IOException("Invalid table count");
            records = read(input, offset + 12, count * RECORD_SIZE);
            long outputSize = 12L + records.limit();
            long totalLength = 0;
            for (int record = 0; record < records.limit(); record += RECORD_SIZE) {
                String tag = tag(record);
                int length = length(record);
                if (!tags.add(tag) || length < 0 || offset(record) > input.length() - length)
                    throw new IOException("Invalid table: " + tag);
                totalLength += length;
                outputSize += (length + 3L) & ~3L;
                if (totalLength > input.length() || outputSize > Integer.MAX_VALUE)
                    throw new IOException("Invalid collection member size");
            }
        }

        int supportedSignature() {
            if (tags.contains("fvar") || tags.contains("CFF2"))
                return 0;
            if (signature == TRUE_TYPE && tags.contains("glyf") && tags.contains("loca") && !tags.contains("CFF "))
                return TRUE_TYPE;
            if (signature == OPEN_TYPE && tags.contains("CFF ") && !tags.contains("glyf") && !tags.contains("loca"))
                return OPEN_TYPE;
            return 0;
        }

        Map<String, ByteBuffer> readTables(RandomAccessRead input) throws IOException {
            Map<String, ByteBuffer> tables = new HashMap<>();
            for (int record = 0; record < records.limit(); record += RECORD_SIZE) {
                String tag = tag(record);
                if (!"DSIG".equals(tag))
                    tables.put(tag, read(input, offset(record), length(record)));
            }
            return tables;
        }

        private String tag(int record) throws IOException {
            for (int i = record; i < record + 4; i++)
                if (records.get(i) < 32 || records.get(i) > 126)
                    throw new IOException("Invalid font table tag");
            return new String(records.array(), record, 4, StandardCharsets.US_ASCII);
        }

        private long offset(int record) {
            return Integer.toUnsignedLong(records.getInt(record + 8));
        }

        private int length(int record) {
            return records.getInt(record + 12);
        }
    }
}
