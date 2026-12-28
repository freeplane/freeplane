package org.freeplane.plugin.svg;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;

class OpenTypeFontWriter {
    private static final int CHECKSUM_MAGIC = 0xb1b0afba;

    private OpenTypeFontWriter() {
    }

    static byte[] write(int signature, Map<String, ByteBuffer> tables) {
        ByteBuffer head = tables.get("head");
        if (head == null || head.remaining() < 12 || tables.size() > 4095)
            throw new IllegalArgumentException("Invalid font directory");
        int count = tables.size();
        int size = 12 + 16 * count;
        for (ByteBuffer table : tables.values())
            size = Math.addExact(size, alignedSize(table.remaining()));
        ByteBuffer font = ByteBuffer.allocate(size);
        int searchRange = Integer.highestOneBit(count) * 16;
        font.putInt(signature).putShort((short) count).putShort((short) searchRange)
                .putShort((short) Integer.numberOfTrailingZeros(searchRange / 16))
                .putShort((short) (count * 16 - searchRange));
        int position = 12 + 16 * count;
        int adjustment = 0;
        for (Map.Entry<String, ByteBuffer> entry : new TreeMap<>(tables).entrySet()) {
            ByteBuffer table = entry.getValue().slice();
            int length = table.remaining();
            ByteBuffer body = ByteBuffer.wrap(font.array(), position, alignedSize(length)).slice();
            body.put(table);
            if ("head".equals(entry.getKey())) {
                body.putInt(8, 0);
                adjustment = position + 8;
            }
            font.put(entry.getKey().getBytes(StandardCharsets.US_ASCII)).putInt(checksum(body))
                    .putInt(position).putInt(length);
            position += alignedSize(length);
        }
        font.putInt(adjustment, CHECKSUM_MAGIC - checksum(font));
        return font.array();
    }

    private static int checksum(ByteBuffer data) {
        int sum = 0;
        for (int position = 0; position < data.limit(); position += 4)
            sum += data.getInt(position);
        return sum;
    }

    private static int alignedSize(int size) {
        return Math.addExact(size, 3) & ~3;
    }
}
