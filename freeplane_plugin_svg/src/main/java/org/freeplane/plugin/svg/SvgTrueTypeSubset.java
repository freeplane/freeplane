// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import java.io.IOException;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.apache.fontbox.ttf.CmapSubtable;
import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TTFTable;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.io.RandomAccessReadBuffer;

final class SvgTrueTypeSubset {
    private static final int TRUE_TYPE_VERSION = 0x00010000;
    private static final int FORBIDDEN_EMBEDDING_OR_SUBSETTING = 0x0302;
    private static final String MIRRORED = "()[]{}<>\u00ab\u00bb\u2039\u203a";
    private static final Set<String> SUPPORTED_TABLES = new HashSet<>(Arrays.asList("DSIG", "FFTM", "GDEF", "GPOS",
            "GSUB", "JSTF", "LTSH", "OS/2", "PCLT", "VDMX", "cmap", "cvt ", "fpgm", "gasp", "glyf", "hdmx",
            "head", "hhea", "hmtx", "kern", "loca", "maxp", "meta", "name", "post", "prep", "vhea", "vmtx"));

    private SvgTrueTypeSubset() {
    }

    static byte[] smallerFont(byte[] original, BitSet characters) {
        if (characters.isEmpty() || !characters.stream().allMatch(SvgTrueTypeSubset::supportsCharacter))
            return original;
        try {
            if (ByteBuffer.wrap(original).getInt(0) != TRUE_TYPE_VERSION)
                return original;
            try (RandomAccessReadBuffer input = new RandomAccessReadBuffer(original);
                    TrueTypeFont font = new TTFParser().parse(input)) {
                Map<String, ByteBuffer> tables = tables(font, original);
                require((u16(table(tables, "OS/2"), 8) & FORBIDDEN_EMBEDDING_OR_SUBSETTING) == 0);
                int glyphCount = u16(table(tables, "maxp"), 4);
                require(glyphCount > 0);
                BitSet keep = mappedGlyphs(font, table(tables, "cmap"), characters, glyphCount);
                keepJustificationExtenders(tables.get("JSTF"), keep, glyphCount);
                keepSubstitutions(tables.get("GSUB"), keep, glyphCount);
                if (!removeUnusedOutlines(tables, keep, glyphCount))
                    return original;
                byte[] subset = OpenTypeFontWriter.write(TRUE_TYPE_VERSION, tables);
                return subset.length < original.length ? subset : original;
            }
        } catch (IOException | RuntimeException unsupported) {
            // Subsetting is optional. A parser or rewrite failure must not prevent full embedding.
            return original;
        }
    }

    private static boolean supportsCharacter(int c) {
        if (c == '\t' || c == '\n' || c == '\r')
            return true;
        int type = Character.getType(c);
        return (c >= ' ' && c <= 0x024f || c >= 0x0370 && c <= 0x03ff || c >= 0x2000 && c <= 0x206f)
                && type != Character.CONTROL && type != Character.FORMAT && type != Character.UNASSIGNED
                && type != Character.NON_SPACING_MARK && type != Character.COMBINING_SPACING_MARK
                && type != Character.ENCLOSING_MARK && (!Character.isMirrored(c) || MIRRORED.indexOf(c) >= 0);
    }

    private static Map<String, ByteBuffer> tables(TrueTypeFont font, byte[] original) {
        Map<String, ByteBuffer> tables = new TreeMap<>();
        require(font.getTables().size() == u16(ByteBuffer.wrap(original), 4));
        for (TTFTable table : font.getTables()) {
            require(SUPPORTED_TABLES.contains(table.getTag()));
            ByteBuffer data = ByteBuffer.wrap(original, Math.toIntExact(table.getOffset()),
                    Math.toIntExact(table.getLength())).slice().asReadOnlyBuffer();
            tables.put(table.getTag(), data);
        }
        return tables;
    }

    private static BitSet mappedGlyphs(TrueTypeFont font, ByteBuffer cmap, BitSet characters, int glyphCount)
            throws IOException {
        BitSet unicode = (BitSet) characters.clone();
        characters.stream().forEach(c -> Normalizer.normalize(new String(Character.toChars(c)), Normalizer.Form.NFD)
                .codePoints().forEach(unicode::set));
        (MIRRORED + " \u00a0\u25cc").codePoints().forEach(unicode::set);
        require(u16(cmap, 0) == 0);
        int count = u16(cmap, 2);
        for (int index = 0; index < count; index++) {
            int record = 4 + 8 * index;
            int platform = u16(cmap, record);
            int encoding = u16(cmap, record + 2);
            int start = cmap.getInt(record + 4);
            int format = u16(cmap, start);
            if (platform == 1 && encoding == 0) {
                if (format == 6)
                    checkMacRomanRange(cmap, start, glyphCount);
                else
                    require(format == 0);
            } else {
                require(platform == 0 || platform == 3 && (encoding == 1 || encoding == 10));
                require(format == 4 || format == 6 || format == 12);
            }
        }
        BitSet keep = new BitSet(glyphCount);
        keep.set(0);
        CmapSubtable[] maps = font.getCmap().getCmaps();
        require(count == maps.length);
        boolean unicodeMap = false;
        for (CmapSubtable map : maps) {
            if (map.getPlatformId() == 1) {
                byte[] codes = new byte[256];
                for (int code = 0; code < codes.length; code++)
                    codes[code] = (byte) code;
                String decoded = new String(codes, Charset.forName("x-MacRoman"));
                require(decoded.length() == codes.length);
                for (int code = 0; code < codes.length; code++)
                    if (unicode.get(decoded.charAt(code)))
                        keepGlyph(keep, map.getGlyphId(code), glyphCount);
            } else {
                unicodeMap = true;
                unicode.stream().forEach(c -> keepGlyph(keep, map.getGlyphId(c), glyphCount));
            }
        }
        require(unicodeMap);
        return keep;
    }

    private static void checkMacRomanRange(ByteBuffer cmap, int start, int glyphCount) {
        int length = u16(cmap, start + 2);
        int first = u16(cmap, start + 6);
        int count = u16(cmap, start + 8);
        require(length == 10 + 2 * count && start <= cmap.limit() - length);
        require(first < 256 && first + count <= 256);
        for (int i = 0; i < count; i++)
            require(u16(cmap, start + 10 + 2 * i) < glyphCount);
    }

    private static void keepJustificationExtenders(ByteBuffer jstf, BitSet keep, int glyphCount) {
        if (jstf == null)
            return;
        require(jstf.getInt(0) == TRUE_TYPE_VERSION);
        int count = u16(jstf, 4);
        for (int n = 0; n < count; n++) {
            int script = offset(jstf, 0, 10 + 6 * n);
            require(u16(jstf, script + 2) == 0 && u16(jstf, script + 4) == 0);
            if (u16(jstf, script) != 0) {
                int extender = offset(jstf, script, script);
                int glyphs = u16(jstf, extender);
                for (int i = 0; i < glyphs; i++)
                    keepGlyph(keep, u16(jstf, extender + 2 + 2 * i), glyphCount);
            }
        }
    }

    private static void keepSubstitutions(ByteBuffer gsub, BitSet keep, int glyphCount) {
        if (gsub == null)
            return;
        require(gsub.getInt(0) == TRUE_TYPE_VERSION);
        Substitutions substitutions = new Substitutions(glyphCount);
        int lookups = offset(gsub, 0, 8);
        int count = u16(gsub, lookups);
        for (int i = 0; i < count; i++) {
            int lookup = offset(gsub, lookups, lookups + 2 + 2 * i);
            readLookup(gsub, lookup, substitutions);
        }
        for (int pass = 0; pass < 16; pass++) {
            boolean changed = false;
            for (int[] substitution : substitutions.rules) {
                if (!keep.get(substitution[0]) && containsInputs(keep, substitution)) {
                    keep.set(substitution[0]);
                    changed = true;
                }
            }
            if (!changed) {
                require(!keep.intersects(substitutions.emptySequenceInputs));
                return;
            }
        }
        throw new IllegalArgumentException();
    }

    private static void readLookup(ByteBuffer gsub, int lookup, Substitutions substitutions) {
        int lookupType = u16(gsub, lookup);
        int count = u16(gsub, lookup + 4);
        require(count > 0);
        int type = lookupType;
        for (int i = 0; i < count; i++) {
            int subtable = offset(gsub, lookup, lookup + 6 + 2 * i);
            if (lookupType == 7) {
                require(u16(gsub, subtable) == 1);
                int targetType = u16(gsub, subtable + 2);
                require(i == 0 || targetType == type);
                type = targetType;
                long delta = Integer.toUnsignedLong(gsub.getInt(subtable + 4));
                require(delta >= 8 && subtable + delta <= gsub.limit() - 2);
                subtable += (int) delta;
            }
            readSubtable(gsub, subtable, type, substitutions);
        }
    }

    private static void readSubtable(ByteBuffer gsub, int subtable, int type, Substitutions substitutions) {
        int format = u16(gsub, subtable);
        // Context lookups only call other lookups; include those actions regardless of context.
        if (type == 5 || type == 6) {
            require(format >= 1 && format <= 3);
            return;
        }
        require(type == 1 || type == 2 || type == 3 || type == 4 || type == 8);
        require(format == 1 || type == 1 && format == 2);
        int[] covered = coverage(gsub, offset(gsub, subtable, subtable + 2), substitutions.glyphCount);
        if (type == 1 && format == 1) {
            int delta = u16(gsub, subtable + 4);
            for (int input : covered)
                substitutions.add((input + delta) & 0xffff, input);
            return;
        }
        int countOffset = type == 8
                ? reverseSubstituteCountOffset(gsub, subtable, substitutions.glyphCount) : subtable + 4;
        require(u16(gsub, countOffset) == covered.length);
        int entries = countOffset + 2;
        for (int i = 0; i < covered.length; i++) {
            int field = entries + 2 * i;
            if (type == 1 || type == 8) {
                substitutions.add(u16(gsub, field), covered[i]);
                continue;
            }
            int target = offset(gsub, subtable, field);
            require(target >= entries + 2 * covered.length);
            if (type == 4)
                readLigatures(gsub, target, covered[i], substitutions);
            else
                readOutputs(gsub, target, covered[i], type, substitutions);
        }
    }

    private static int reverseSubstituteCountOffset(ByteBuffer gsub, int subtable, int glyphCount) {
        int backtrack = subtable + 4;
        int lookahead = backtrack + 2 + 2 * u16(gsub, backtrack);
        int substitutes = lookahead + 2 + 2 * u16(gsub, lookahead);
        int end = substitutes + 2 + 2 * u16(gsub, substitutes);
        require(end <= gsub.limit() && offset(gsub, subtable, subtable + 2) >= end);
        BitSet checked = new BitSet();
        for (int field = backtrack + 2; field < substitutes; field += 2) {
            if (field == lookahead)
                continue;
            int context = offset(gsub, subtable, field);
            require(context >= end);
            if (!checked.get(context - subtable)) {
                checkedCoverageSize(gsub, context, glyphCount);
                checked.set(context - subtable);
            }
        }
        return substitutes;
    }

    private static void readOutputs(ByteBuffer gsub, int set, int input, int type, Substitutions substitutions) {
        int count = u16(gsub, set);
        if (count == 0) {
            require(type == 2);
            substitutions.addEmptySequence(input);
            return;
        }
        for (int i = 0; i < count; i++) {
            int output = u16(gsub, set + 2 + 2 * i);
            substitutions.add(output, input);
        }
    }

    private static int[] coverage(ByteBuffer gsub, int coverage, int glyphCount) {
        int[] glyphs = new int[checkedCoverageSize(gsub, coverage, glyphCount)];
        if (u16(gsub, coverage) == 1) {
            for (int i = 0; i < glyphs.length; i++)
                glyphs[i] = u16(gsub, coverage + 4 + 2 * i);
        } else {
            int ranges = u16(gsub, coverage + 2);
            int size = 0;
            for (int i = 0; i < ranges; i++) {
                int range = coverage + 4 + 6 * i;
                int end = u16(gsub, range + 2);
                for (int glyph = u16(gsub, range); glyph <= end; glyph++)
                    glyphs[size++] = glyph;
            }
        }
        return glyphs;
    }

    private static int checkedCoverageSize(ByteBuffer gsub, int coverage, int glyphCount) {
        int format = u16(gsub, coverage);
        require(format == 1 || format == 2);
        int count = u16(gsub, coverage + 2);
        require(count <= glyphCount);
        int size = 0;
        int previous = -1;
        for (int i = 0; i < count; i++) {
            int entry = coverage + 4 + (format == 1 ? 2 : 6) * i;
            int start = u16(gsub, entry);
            int end = format == 1 ? start : u16(gsub, entry + 2);
            require(previous < start && start <= end && end < glyphCount);
            if (format == 2)
                require(size == u16(gsub, entry + 4));
            size += end - start + 1;
            previous = end;
        }
        return size;
    }

    private static void readLigatures(ByteBuffer gsub, int set, int first, Substitutions substitutions) {
        int count = u16(gsub, set);
        for (int i = 0; i < count; i++) {
            int ligature = offset(gsub, set, set + 2 + 2 * i);
            int components = u16(gsub, ligature + 2);
            require(components >= 1 && components <= 64);
            int[] substitution = new int[1 + components];
            substitution[0] = u16(gsub, ligature);
            substitution[1] = first;
            for (int j = 2; j <= components; j++)
                substitution[j] = u16(gsub, ligature + 2 * j);
            substitutions.add(substitution);
        }
    }

    private static final class Substitutions {
        private final int glyphCount;
        private final List<int[]> rules = new ArrayList<>();
        private final BitSet emptySequenceInputs = new BitSet();
        private int ruleCount;

        Substitutions(int glyphCount) {
            this.glyphCount = glyphCount;
        }

        void add(int... substitution) {
            countRule();
            for (int glyph : substitution)
                require(glyph < glyphCount);
            rules.add(substitution);
        }

        void addEmptySequence(int input) {
            countRule();
            keepGlyph(emptySequenceInputs, input, glyphCount);
        }

        private void countRule() {
            require(ruleCount < 32768);
            ruleCount++;
        }
    }

    private static boolean containsInputs(BitSet keep, int[] substitution) {
        for (int i = 1; i < substitution.length; i++)
            if (!keep.get(substitution[i]))
                return false;
        return true;
    }

    private static boolean removeUnusedOutlines(Map<String, ByteBuffer> tables, BitSet keep, int glyphCount) {
        ByteBuffer glyf = table(tables, "glyf"), loca = table(tables, "loca");
        int format = u16(table(tables, "head"), 50);
        require(format == 0 || format == 1);
        int entrySize = format == 0 ? 2 : 4;
        require(loca.remaining() == (glyphCount + 1) * entrySize);
        int[] positions = new int[glyphCount + 1];
        for (int i = 0; i < positions.length; i++) {
            positions[i] = format == 0 ? u16(loca, 2 * i) * 2 : loca.getInt(4 * i);
            require(positions[i] >= (i == 0 ? 0 : positions[i - 1]) && positions[i] <= glyf.limit());
        }
        keepCompositeComponents(glyf, positions, keep, glyphCount);

        int retainedBytes = 0;
        for (int glyph = keep.nextSetBit(0); glyph >= 0; glyph = keep.nextSetBit(glyph + 1))
            retainedBytes += positions[glyph + 1] - positions[glyph];
        if (retainedBytes == positions[glyphCount] - positions[0])
            return false;
        ByteBuffer outlines = ByteBuffer.allocate(retainedBytes);
        ByteBuffer offsets = ByteBuffer.allocate(loca.remaining());
        for (int glyph = 0; glyph <= glyphCount; glyph++) {
            if (format == 0)
                offsets.putShort((short) (outlines.position() / 2));
            else
                offsets.putInt(outlines.position());
            if (glyph < glyphCount && keep.get(glyph)) {
                ByteBuffer outline = glyf.duplicate();
                Buffer range = outline;
                range.position(positions[glyph]);
                range.limit(positions[glyph + 1]);
                outlines.put(outline);
            }
        }
        tables.put("glyf", ByteBuffer.wrap(outlines.array()));
        tables.put("loca", ByteBuffer.wrap(offsets.array()));
        tables.remove("DSIG");
        return true;
    }

    private static void keepCompositeComponents(ByteBuffer glyf, int[] positions, BitSet keep, int glyphCount) {
        BitSet pending = (BitSet) keep.clone();
        for (int glyph = pending.nextSetBit(0); glyph >= 0; glyph = pending.nextSetBit(0)) {
            pending.clear(glyph);
            int start = positions[glyph], end = positions[glyph + 1];
            if (start == end)
                continue;
            require(end - start >= 10);
            if (glyf.getShort(start) >= 0)
                continue;
            int pos = start + 10;
            int flags;
            do {
                require(end - pos >= 4);
                flags = u16(glyf, pos);
                int component = u16(glyf, pos + 2);
                require(component < glyphCount);
                if (!keep.get(component)) {
                    keep.set(component);
                    pending.set(component);
                }
                pos += 4 + ((flags & 1) != 0 ? 4 : 2);
                if ((flags & 8) != 0)
                    pos += 2;
                else if ((flags & 64) != 0)
                    pos += 4;
                else if ((flags & 128) != 0)
                    pos += 8;
                require(pos <= end);
            } while ((flags & 32) != 0);
        }
    }

    private static ByteBuffer table(Map<String, ByteBuffer> tables, String name) {
        ByteBuffer table = tables.get(name);
        require(table != null);
        return table;
    }

    private static int u16(ByteBuffer data, int position) {
        return data.getShort(position) & 0xffff;
    }

    private static int offset(ByteBuffer data, int base, int field) {
        int delta = u16(data, field);
        require(delta != 0);
        return base + delta;
    }

    private static void keepGlyph(BitSet keep, int glyph, int glyphCount) {
        require(glyph >= 0 && glyph < glyphCount);
        keep.set(glyph);
    }

    private static void require(boolean condition) {
        if (!condition)
            throw new IllegalArgumentException();
    }
}
