package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.freeplane.plugin.svg.TestFonts.assertSameGlyphs;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.apache.fontbox.ttf.TTFParser;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FontCollectionTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void preservesMemberIndicesAcrossUnsupportedFaces() throws Exception {
        FontFixture variable = FontFixture.gentium();
        variable.tables.put("fvar", new byte[16]);
        FontFixture cff2 = FontFixture.italic();
        cff2.tables.put("CFF2", cff2.tables.remove("CFF "));
        FontFixture conflicting = FontFixture.inter();
        conflicting.tables.put("glyf", new byte[4]);
        Path file = FontFixture.collection(temporary.newFile().toPath(),
                variable, FontFixture.gentium(), cff2, conflicting, FontFixture.inter());

        List<FontCollection.Member> members = FontCollection.inspect(file);

        assertThat(members).extracting(member -> member.index).containsExactly(0, 1, 2, 3, 4);
        assertThat(members).extracting(member -> member.isSupported).containsExactly(false, true, false, false, true);
        assertThat(members.get(1).hasCffOutlines).isFalse();
        assertThat(members.get(4).hasCffOutlines).isTrue();
        for (int index : new int[]{0, 2, 3})
            assertThatThrownBy(() -> FontCollection.extract(file, index)).isInstanceOf(IOException.class);
        assertThat(FontCollection.extract(file, 4)).isEqualTo(FontFixture.inter().standalone());
    }

    @Test
    public void extractsOnlyTheSelectedMembersTables() throws Exception {
        for (FontFixture selected : Arrays.asList(FontFixture.gentium(), FontFixture.inter())) {
            selected.embeddingFlags(256);
            byte[] expected = selected.standalone();
            FontFixture sibling = new FontFixture(expected);
            sibling.tables.put("TEST", new byte[]{1, 2, 3});
            selected.tables.put("DSIG", new byte[8]);
            for (int version : new int[]{1, 2}) {
                byte[] original = FontFixture.encode(version, sibling, selected);
                Path file = Files.write(temporary.newFile().toPath(), original);

                byte[] extracted = FontCollection.extract(file, 1);

                assertThat(extracted).isEqualTo(expected);
                assertThat(TestFonts.checksum(ByteBuffer.wrap(extracted), 0, extracted.length)).isEqualTo(0xb1b0afba);
                assertThat(Files.readAllBytes(file)).isEqualTo(original);
                assertSameGlyphs(expected, extracted);
            }
        }
    }

    @Test
    public void rejectsMalformedCollectionsWithoutPartialResults() throws Exception {
        FontFixture first = FontFixture.gentium();
        FontFixture second = FontFixture.inter();
        byte[] source = FontFixture.encode(1, first, second);
        int directory = ByteBuffer.wrap(source).getInt(16);
        int firstRecord = directory + 12;
        int firstTag = ByteBuffer.wrap(source).getInt(firstRecord);
        Path file = temporary.newFile("bad.ttc").toPath();
        Path valid = Files.write(temporary.newFile("valid.otf").toPath(), second.standalone());
        for (byte[] invalid : Arrays.asList(changed(source, 0, 0), changed(source, 4, 0x30000),
                changed(source, 8, 0), changed(source, 8, 1025), Arrays.copyOf(source, 18),
                changed(source, 16, -1), Arrays.copyOf(source, directory + 16),
                changed(source, firstRecord + 16, firstTag), changed(source, firstRecord + 8, -1),
                changed(source, firstRecord + 12, Integer.MAX_VALUE))) {
            Files.write(file, invalid);
            assertThatThrownBy(() -> FontCollection.inspect(file)).isInstanceOf(IOException.class);
            assertThatThrownBy(() -> FontCollection.extract(file, 1)).isInstanceOf(IOException.class);
            SvgExportFonts uut = new SvgExportFonts(Arrays.asList(file.toUri(), valid.toUri()),
                    Arrays.asList(first.font(), second.font()));
            assertThat(uut.replacementFamilies()).containsExactly(second.font().getFamily());
        }
    }

    private byte[] changed(byte[] source, int offset, int value) {
        return ByteBuffer.wrap(source.clone()).putInt(offset, value).array();
    }

    @Test
    public void preservesTheMacPostScriptNameInJava() throws Exception {
        FontFixture mac = FontFixture.macGentium();
        Path file = FontFixture.collection(temporary.newFile("mac.ttc").toPath(), mac);
        byte[] bytes = FontCollection.extract(file, 0);
        assertThat(bytes).isEqualTo(FontFixture.compatibleGentium().standalone());
        assertSameGlyphs(FontFixture.gentium().standalone(), bytes);
        try (RandomAccessReadBuffer input = new RandomAccessReadBuffer(bytes);
                TrueTypeFont parsed = new TTFParser().parse(input)) {
            assertThat(parsed.getNaming().getPostScriptName()).isEqualTo("GentiumBasic");
        }

        mac.table("name").putShort(12, (short) 5);
        FontFixture.collection(file, mac);
        SvgExportFonts uut = new SvgExportFonts(Collections.singleton(file.toUri()),
                Collections.singleton(FontFixture.gentium().font()));
        assertThat(uut.replacementFamilies()).isEmpty();

        FontFixture conflict = FontFixture.compatibleGentium();
        ByteBuffer names = conflict.table("name");
        names.put(names.getShort(4), (byte) 'X');
        FontFixture.collection(file, conflict);
        assertThat(FontCollection.extract(file, 0)).isEqualTo(conflict.standalone());
    }

    @Test
    public void sharesUnicodeMappingsWithFop() throws Exception {
        for (FontFixture member : Arrays.asList(FontFixture.gentium(), FontFixture.inter())) {
            byte[] original = member.standalone();
            Path file = FontFixture.collection(temporary.newFile().toPath(), member);
            assertThat(FontCollection.extract(file, 0)).isEqualTo(original);

            member.removeWindowsMappings();
            FontFixture.collection(file, member);
            byte[] extracted = FontCollection.extract(file, 0);

            ByteBuffer mappings = new FontFixture(extracted).table("cmap");
            int last = 4 + 8 * (mappings.getShort(2) - 1);
            boolean fullUnicode = member.tables.containsKey("CFF ");
            assertThat(mappings.getInt(last)).isEqualTo(fullUnicode ? 0x3000a : 0x30001);
            int shared = mappings.getInt(last + 4);
            assertThat(shared).isEqualTo(mappings.getInt(fullUnicode ? 16 : 8));
            assertThat(mappings.getShort(shared)).isEqualTo((short) (fullUnicode ? 12 : 4));
            assertSameGlyphs(original, extracted);
        }
    }

    @Test
    public void rejectsInvalidCompatibilityRecords() throws Exception {
        FontFixture truncated = FontFixture.macGentium();
        truncated.table("name").putShort(14, (short) 65535);
        FontFixture invalidOffset = FontFixture.macGentium();
        invalidOffset.table("cmap").putInt(8, -1);
        FontFixture truncatedBmp = FontFixture.macGentium();
        ByteBuffer bmp = truncatedBmp.table("cmap");
        bmp.putShort(bmp.getInt(8) + 2, (short) 65535);
        FontFixture truncatedFull = FontFixture.inter();
        truncatedFull.removeWindowsMappings();
        ByteBuffer full = truncatedFull.table("cmap");
        full.putInt(full.getInt(16) + 4, Integer.MAX_VALUE);
        FontFixture oversized = FontFixture.macGentium();
        oversized.tables.put("name", Arrays.copyOf(oversized.tables.get("name"), 66000));
        for (FontFixture invalid : Arrays.asList(truncated, invalidOffset, truncatedBmp, truncatedFull, oversized)) {
            Path file = FontFixture.collection(temporary.newFile().toPath(), invalid);
            assertThatThrownBy(() -> FontCollection.extract(file, 0)).isInstanceOf(IOException.class);
        }
    }
}
