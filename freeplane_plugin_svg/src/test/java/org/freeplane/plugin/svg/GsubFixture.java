package org.freeplane.plugin.svg;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

final class GsubFixture {
    static byte[] requiredFeature(byte[]... lookups) {
        byte[] directory = words(1, 0, 10, 28, 42);
        byte[] script = join(words(1), "DFLT".getBytes(StandardCharsets.US_ASCII), words(8, 4, 0, 0, 0, 0));
        byte[] feature = join(words(1), "rlig".getBytes(StandardCharsets.US_ASCII), words(8, 0, 1, 0));
        return join(directory, script, feature, withOffsets(new byte[0], lookups));
    }

    static byte[] lookup(int type, byte[]... subtables) {
        return withOffsets(words(type, 0), subtables);
    }

    private static byte[] withOffsets(byte[] header, byte[][] entries) {
        int position = header.length + 2 + 2 * entries.length;
        ByteBuffer offsets = ByteBuffer.allocate(position);
        offsets.put(header).putShort((short) entries.length);
        for (byte[] entry : entries) {
            if (position > 0xffff)
                throw new IllegalArgumentException("Lookup offset too large");
            offsets.putShort((short) position);
            position += entry.length;
        }
        return join(offsets.array(), join(entries));
    }

    static byte[] extension(int type, byte[] target) {
        return join(words(1, type, 0, 8), target);
    }

    static byte[] single(int input, int output) {
        return words(2, 8, 1, output, 1, 1, input);
    }

    static byte[] ligature(int output, int first, int... remaining) {
        int coverage = 16 + 2 * remaining.length;
        return join(words(1, coverage, 1, 8, 1, 4, output, 1 + remaining.length),
                words(remaining), words(1, 1, first));
    }

    static byte[] outputsFor(int input, int... outputs) {
        return join(words(1, 8, 1, 14, 1, 1, input, outputs.length), words(outputs));
    }

    static byte[] reverseChain(int before, int input, int after, int output) {
        return words(1, 16, 1, 22, 1, 28, 1, output, 1, 1, input, 1, 1, before, 2, 1, after, after, 0);
    }

    static byte[] extendedSubstitutions(Font font) {
        int[] ids = font.createGlyphVector(new FontRenderContext(null, true, true), "12349")
                .getGlyphCodes(0, 5, null);
        byte[] alternates = outputsFor(ids[0], ids[1], ids[2]);
        byte[] reverse = words(1, 12, 0, 0, 1, ids[3], 1, 1, ids[1]);
        return requiredFeature(lookup(7, extension(2, expandAAndB(font)), extension(2, outputsFor(ids[4]))),
                lookup(7, extension(3, alternates)), lookup(7, extension(8, reverse)));
    }

    static byte[] expandAAndB(Font font) {
        int[] ids = font.createGlyphVector(new FontRenderContext(null, true, true), "ab19")
                .getGlyphCodes(0, 4, null);
        return words(1, 10, 2, 18, 24, 1, 2, ids[0], ids[1], 2, ids[0], ids[2], 1, ids[3]);
    }

    static byte[] words(int... values) {
        ByteBuffer data = ByteBuffer.allocate(2 * values.length);
        for (int value : values)
            data.putShort((short) value);
        return data.array();
    }

    static byte[] join(byte[]... parts) {
        ByteBuffer data = ByteBuffer.allocate(Arrays.stream(parts).mapToInt(p -> p.length).sum());
        for (byte[] part : parts)
            data.put(part);
        return data.array();
    }
}
