package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

import java.awt.Font;
import java.awt.geom.AffineTransform;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;

import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

public class SvgExportFontsTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private byte[] gentium;
    private Font font;

    @Before
    public void loadGentium() throws Exception {
        gentium = DynamicSvgTestMap.gentiumBytes();
        font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(gentium)).deriveFont(12f);
    }

    @Test
    public void doesNotOpenCollectionFilesDuringDiscovery() throws Exception {
        URI collection = fontFile("collection.TTC", "ttcfunsupported".getBytes(StandardCharsets.US_ASCII));
        try (MockedConstruction<RandomAccessReadBufferedFile> opened = mockConstruction(RandomAccessReadBufferedFile.class);
                MockedStatic<Files> files = mockStatic(Files.class, CALLS_REAL_METHODS)) {
            SvgExportFonts catalog = new SvgExportFonts(Collections.singleton(collection), Collections.singleton(font));

            assertThat(catalog.replacementFamilies()).isEmpty();
            assertThat(opened.constructed()).isEmpty();
            files.verify(() -> Files.readAllBytes(any(Path.class)), never());
        }
    }

    @Test
    public void keepsOnlyFacesAvailableToJava() throws Exception {
        byte[] controls = DynamicSvgTestMap.bundledFontBytes("listcontrols.ttf");
        Font controlsFont = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(controls));
        URI gentiumFile = fontFile("gentium.ttf", gentium);
        URI controlsFile = fontFile("listcontrols.ttf", controls);

        SvgExportFonts catalog = new SvgExportFonts(Arrays.asList(gentiumFile, controlsFile), Collections.singleton(font));

        assertThat(catalog.replacementFamilies()).containsExactly(font.getFamily());
        assertThat(catalog.findOriginal(font)).isNotNull();
        assertThat(catalog.findOriginal(controlsFont)).isNull();
        assertThat(catalog.findReplacement(controlsFont.getFamily(), Font.PLAIN)).isNull();
    }

    @Test
    public void readsFullBytesOnlyForTheRequestedFace() throws Exception {
        byte[] controls = DynamicSvgTestMap.bundledFontBytes("listcontrols.ttf");
        Font controlsFont = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(controls));
        URI gentiumFile = fontFile("gentium.ttf", gentium);
        URI controlsFile = fontFile("listcontrols.ttf", controls);
        try (MockedStatic<Files> files = mockStatic(Files.class, CALLS_REAL_METHODS)) {
            SvgExportFonts catalog = new SvgExportFonts(Arrays.asList(gentiumFile, controlsFile),
                    Arrays.asList(font, controlsFont));
            assertThat(catalog.replacementFamilies()).containsExactlyInAnyOrder(font.getFamily(), controlsFont.getFamily());
            files.verify(() -> Files.readAllBytes(any(Path.class)), never());

            SvgExportFonts.Face face = catalog.findOriginal(font);
            SvgExportFonts.Face repeated = catalog.findOriginal(font.deriveFont(18f));

            assertThat(face).isNotNull();
            assertThat(face.bytes).isEqualTo(gentium);
            assertThat(repeated).isSameAs(face);
            files.verify(() -> Files.readAllBytes(Paths.get(gentiumFile)));
            files.verify(() -> Files.readAllBytes(Paths.get(controlsFile)), never());
        }
    }

    @Test
    public void rejectsAFileThatChangesAfterDiscovery() throws Exception {
        URI file = fontFile("gentium.ttf", gentium);
        SvgExportFonts catalog = new SvgExportFonts(Collections.singleton(file), Collections.singleton(font));
        assertThat(catalog.replacementFamilies()).containsExactly(font.getFamily());
        Files.write(Paths.get(file), withEmbeddingFlags(2));

        assertThat(catalog.findOriginal(font)).isNull();
        Files.write(Paths.get(file), gentium);
        assertThat(catalog.findReplacement(font.getFamily(), Font.PLAIN)).isNull();
        assertThat(new SvgExportFonts(Collections.singleton(file), Collections.singleton(font)).findOriginal(font)).isNotNull();
    }

    @Test
    public void embedsMatchingFaceBytesOnlyOnce() throws Exception {
        byte[] wholeFont = withEmbeddingFlags(256);
        SvgExportText export = new SvgExportText(catalog("whole.ttf", wholeFont), "");
        Font largeRequest = font.deriveFont(18f).deriveFont(AffineTransform.getScaleInstance(1.2, 1));

        Font small = export.resolve(font);
        Font large = export.resolve(largeRequest);

        assertThat(large.getTransform()).isEqualTo(largeRequest.getTransform());
        assertThat(large.getSize2D()).isEqualTo(18f);
        assertThat(export.embeddedFamily(small)).isEqualTo("export-font-0");
        assertThat(export.embeddedFamily(large)).isEqualTo("export-font-0");
        assertThat(export.fontFaces().get("export-font-0").bytes).isEqualTo(wholeFont);
        assertThat(export.fontFaces()).hasSize(1);
    }

    @Test
    public void rejectsUnembeddableFaces() throws Exception {
        URI allowed = fontFile("gentium.ttf", gentium);
        URI another = fontFile("whole.ttf", withEmbeddingFlags(256));
        SvgExportFonts valid = new SvgExportFonts(Arrays.asList(allowed, allowed), Collections.singleton(font));
        assertThat(valid.findOriginal(font)).isNotNull();
        assertThat(valid.findOriginal(new Font(Font.SANS_SERIF, Font.PLAIN, 12))).isNull();
        assertThat(valid.findOriginal(font.deriveFont(Font.BOLD))).isNull();
        assertThat(new SvgExportFonts(Arrays.asList(allowed, another), Collections.singleton(font)).findOriginal(font)).isNull();
        assertThat(catalog("restricted.ttf", withEmbeddingFlags(2)).findOriginal(font)).isNull();
        assertThat(catalog("bitmap.ttf", withEmbeddingFlags(512)).findOriginal(font)).isNull();
        assertThat(catalog("unsupported.ttf", "ttcfunsupported".getBytes(StandardCharsets.US_ASCII)).findOriginal(font)).isNull();
        URI missing = temporary.getRoot().toPath().resolve("missing.ttf").toUri();
        assertThat(new SvgExportFonts(Collections.singleton(missing), Collections.singleton(font)).findOriginal(font)).isNull();
    }

    @Test
    public void usesMatchingReplacementFaceOrRegular() throws Exception {
        SvgExportFonts faces = catalog("gentium.ttf", gentium);
        SvgExportText export = new SvgExportText(faces, font.getFamily());
        Font boldItalic = new Font(Font.SANS_SERIF, Font.BOLD | Font.ITALIC, 25);

        Font resolved = export.resolve(boldItalic);

        assertThat(faces.replacementFamilies()).containsExactly(font.getFamily());
        assertThat(resolved.getPSName()).isEqualTo(font.getPSName());
        assertThat(resolved.isPlain()).isTrue();
        assertThat(resolved.getSize()).isEqualTo(25);
    }

    @Test
    public void doesNotRejectAnEmbeddableFaceWithMissingGlyphs() throws Exception {
        SvgExportText export = new SvgExportText(catalog("gentium.ttf", gentium), font.getFamily());
        String missing = "\uD83E\uDD84";

        Font original = export.resolve(font);
        Font replacement = export.resolve(new Font(Font.SANS_SERIF, Font.PLAIN, 12));

        assertThat(original.canDisplayUpTo(missing)).isZero();
        assertThat(replacement.canDisplayUpTo(missing)).isZero();
        assertThat(export.embeddedFamily(original)).isEqualTo(export.embeddedFamily(replacement)).isNotNull();
    }

    private SvgExportFonts catalog(String name, byte[] bytes) throws Exception {
        return new SvgExportFonts(Collections.singleton(fontFile(name, bytes)), Collections.singleton(font));
    }

    private URI fontFile(String name, byte[] bytes) throws Exception {
        return Files.write(temporary.newFile(name).toPath(), bytes).toUri();
    }

    private byte[] withEmbeddingFlags(int flags) {
        byte[] bytes = Arrays.copyOf(gentium, gentium.length);
        ByteBuffer data = ByteBuffer.wrap(bytes);
        int count = data.getShort(4) & 0xffff;
        for (int index = 0; index < count; index++) {
            int record = 12 + index * 16;
            if (data.getInt(record) == 0x4f532f32) {
                int offset = data.getInt(record + 8);
                data.putShort(offset + 8, (short) flags);
                return bytes;
            }
        }
        throw new AssertionError("Gentium has no OS/2 table");
    }
}
