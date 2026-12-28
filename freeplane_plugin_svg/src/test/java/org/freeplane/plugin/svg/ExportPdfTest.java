// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.freeplane.plugin.svg.TestFonts.loadFont;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.Icon;

import org.apache.batik.bridge.BridgeContext;
import org.apache.batik.dom.GenericDOMImplementation;
import org.apache.batik.svggen.SVGGraphics2D;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.util.SVGConstants;
import org.apache.fontbox.cff.CFFParser;
import org.apache.fop.fonts.CustomFont;
import org.apache.fop.fonts.EmbeddingMode;
import org.apache.fop.fonts.FontInfo;
import org.apache.fop.fonts.FontTriplet;
import org.apache.fop.fonts.LazyFont;
import org.apache.fop.fonts.Typeface;
import org.apache.fop.fonts.autodetect.FontFileFinder;
import org.apache.fop.svg.AbstractFOPTranscoder;
import org.apache.fop.svg.PDFTranscoder;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDFontDescriptor;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.attribute.Attribute;
import org.freeplane.features.filter.Filter;
import org.freeplane.features.icon.Tag;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.Connectors;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.plugin.svg.SvgExportFonts.Face;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.freeplane.view.swing.map.MapViewExportCapture;
import org.freeplane.view.swing.map.TagLocation;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class ExportPdfTest {
    private static final int NO_SUBSETTING = 0x0100;

    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    private final List<Exception> errors = new ArrayList<>();
    private final List<Runnable> jobs = new ArrayList<>();
    private final ExportPdf exporter = new ExportPdf(jobs::add) {
        @Override
        void report(Exception failure) {
            assertThat(EventQueue.isDispatchThread()).isTrue();
            errors.add(failure);
        }
    };

    private Path pdf() {
        return temporary.getRoot().toPath().resolve("map.pdf");
    }

    private void label(DynamicSvgTestMap map, Font font, String text, int width) throws Exception {
        map.onEdt(() -> {
            NodeModel root = map.model.getRootNode();
            root.setUserObject(text);
            map.attach();
            map.configureLabel(root, font, width);
            return null;
        });
    }

    private void capture(DynamicSvgTestMap map, SvgExportFonts catalog) throws Exception {
        map.onEdt(() -> {
            try (MockedStatic<SvgExportFonts> fonts = mockStatic(SvgExportFonts.class, call -> {
                if (!call.getMethod().getName().equals("discover"))
                    return call.callRealMethod();
                if (catalog == null)
                    throw new AssertionError("Unexpected font discovery");
                return catalog;
            })) {
                exporter.export(Collections.singletonList(map.model.getRootNode()), pdf().toFile());
            }
            return null;
        });
    }

    private void finish(DynamicSvgTestMap map) throws Exception {
        assertThat(errors).isEmpty();
        assertThat(jobs).hasSize(1);
        jobs.remove(0).run();
        map.flush();
    }

    private PDDocument result() throws IOException {
        assertThat(errors).isEmpty();
        return Loader.loadPDF(Files.readAllBytes(pdf()));
    }

    private Font font(Path file) throws Exception {
        return loadFont(file).deriveFont(18f);
    }

    private SvgExportFonts catalog(Path file) throws Exception {
        return new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font(file)));
    }

    @Test
    public void embedsOnlyTheCollectionMembersUsedByTheMap() throws Exception {
        exportMixedCollection(0, 0);

        try (PDDocument result = result()) {
            assertCollectionLabels(result, 0, 0);
        }
    }

    @Test
    public void subsetsOnlyPermittedFacesInOnePdf() throws Exception {
        exportMixedCollection(NO_SUBSETTING, NO_SUBSETTING);
        long fullSize = Files.size(pdf());
        try (PDDocument full = result()) {
            assertCollectionLabels(full, NO_SUBSETTING, NO_SUBSETTING);
            for (int gentiumFlags : new int[]{0, NO_SUBSETTING}) {
                int interFlags = gentiumFlags == 0 ? NO_SUBSETTING : 0;
                exportMixedCollection(gentiumFlags, interFlags);
                try (PDDocument mixed = result()) {
                    assertCollectionLabels(mixed, gentiumFlags, interFlags);
                    assertSameArtwork(full, mixed);
                    if (interFlags == 0)
                        assertThat(Files.size(pdf())).isLessThan(fullSize);
                }
            }
        }
    }

    private void exportMixedCollection(int gentiumFlags, int interFlags) throws Exception {
        FontFixture unused = FontFixture.italic();
        FontFixture cff = FontFixture.inter().embeddingFlags(interFlags);
        Path file = FontFixture.collection(temporary.newFolder().toPath().resolve("mixed.ttc"), unused, cff,
                FontFixture.macGentium().embeddingFlags(gentiumFlags));
        exportCollectionLabels(file, FontFixture.compatibleGentium().font(), cff.font(), unused.font());
    }

    private void assertCollectionLabels(PDDocument document, int gentiumFlags, int interFlags) throws Exception {
        Labels labels = new Labels(document);
        labels.assertProgram("alpha", FontFixture.compatibleGentium().embeddingFlags(gentiumFlags).standalone());
        labels.assertProgram("beta", FontFixture.inter().embeddingFlags(interFlags).standalone());
        assertThat(document.getPage(0).getResources().getFontNames()).hasSize(2);
    }

    @Test
    public void keepsCollectionFacesWithSharedCffNamesDistinct() throws Exception {
        FontFixture original = FontFixture.inter();
        FontFixture renamed = FontFixture.other().embeddingFlags(NO_SUBSETTING);
        FontFixture unused = FontFixture.italic();
        Path file = FontFixture.collection(temporary.newFile("shared.otc").toPath(), renamed, unused, original);

        exportCollectionLabels(file, original.font(), renamed.font(), unused.font());

        try (PDDocument result = result()) {
            Labels labels = new Labels(result);
            PDFont first = labels.assertProgram("alpha", original.standalone());
            PDFont second = labels.assertProgram("beta", renamed.standalone());
            assertThat(TestFonts.cffName(original.standalone())).isEqualTo(TestFonts.cffName(renamed.standalone()));
            assertThat(first.getCOSObject()).isNotSameAs(second.getCOSObject());
        }
    }

    private void exportCollectionLabels(Path file, Font first, Font second, Font unused) throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                SvgExportFontLayoutTest.collectionLabels(map, first, second);
                return null;
            });
            capture(map, new SvgExportFonts(Collections.singleton(file.toUri()), Arrays.asList(first, second, unused)));
            finish(map);
        }
    }

    @Test
    public void embedsTheUserInstalledFaceThatPaintsTheLabel() throws Exception {
        Path data = temporary.newFolder().toPath();
        Path directory = Files.createDirectories(data.resolve("Microsoft/Windows/Fonts"));
        Path file = Files.write(directory.resolve("user.ttf"), DynamicSvgTestMap.gentiumBytes());
        List<URI> files = new ArrayList<>();
        DirectoryFontFileLocator.addDirectories(files, "Windows 11", null, null, key -> data.toString());
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            label(map, font(file), "alpha2998", 200);
            capture(map, new SvgExportFonts(files, Collections.singleton(font(file))));
            assertThat(pdf()).doesNotExist();
            finish(map);
            try (PDDocument result = result()) {
                new Labels(result).assertUses("alpha2998", file);
            }
        }
    }

    @Test
    public void embedsTheSameFaceAcrossLookupModes() throws Exception {
        Path file = fixture("gentium-subset.ttf");
        Font font = font(file);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            label(map, font, "alpha", 120);
            for (String mode : new String[]{"DIRECTORY", "JAVA", "AUTO"}) {
                for (Optional<Path> direct : Arrays.asList(Optional.of(file), Optional.<Path>empty())) {
                    SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(font),
                            () -> Collections.singleton(file.toUri()), f -> direct, () -> mode);
                    capture(map, fonts);
                    finish(map);
                    try (PDDocument result = result()) {
                        Labels labels = new Labels(result);
                        if ("JAVA".equals(mode) && !direct.isPresent()) {
                            assertThat(labels.positions).isEmpty();
                            assertHasArtwork(result);
                        } else
                            labels.assertUses("alpha", file);
                    }
                }
            }
        }
    }

    private void assertHasArtwork(PDDocument document) throws IOException {
        BufferedImage image = new PDFRenderer(document).renderImage(0);
        assertThat(Arrays.stream(image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()))
                .filter(rgb -> rgb != Color.WHITE.getRGB()).count()).isGreaterThan(10);
    }

    @Test
    public void loadsOnlyTheFacesNeededByTheMap() throws Exception {
        Path used = fixture("gentium-subset.ttf");
        Path expected = Files.copy(used, temporary.getRoot().toPath().resolve("expected.ttf"));
        Path unrelated = fixture("Inter-Regular.otf");
        AtomicInteger scans = new AtomicInteger();
        SvgExportFonts fonts = new SvgExportFonts(Arrays.asList(font(used), font(unrelated)), () -> {
            scans.incrementAndGet();
            return Arrays.asList(used.toUri(), unrelated.toUri());
        }, f -> Optional.empty(), () -> "DIRECTORY");
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            label(map, font(used), "beta", 120);
            map.onEdt(() -> {
                try (MockedStatic<Files> files = mockStatic(Files.class, CALLS_REAL_METHODS)) {
                    capture(map, fonts);
                    files.verify(() -> Files.readAllBytes(used));
                    files.verify(() -> Files.readAllBytes(unrelated), never());
                }
                return null;
            });
            Files.write(used, new byte[0]);
            try (MockedConstruction<FontFileFinder> searches =
                    mockConstruction(FontFileFinder.class)) {
                finish(map);
                assertThat(searches.constructed()).isEmpty();
            }
            assertThat(scans.get()).isEqualTo(1);
            try (PDDocument result = result()) {
                new Labels(result).assertUses("beta", expected);
                assertThat(result.getPage(0).getResources().getFontNames()).hasSize(1);
            }
        }
    }

    @Test
    public void embedsTheOriginalFaceAndKeepsTextSelectable() throws Exception {
        Path regular = fixture("Inter-Regular.otf");
        Path italic = fixture("Inter-Italic.otf");
        Path gentium = fixture("gentium-subset.ttf");
        requireFullEmbedding(gentium);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap();
                MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery(
                        regular.toUri(), italic.toUri(), gentium.toUri())) {
            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
            exportStyledLabels(regular, italic, gentium);
            try (PDDocument result = result()) {
                assertThat(result.getPage(0).getMediaBox().getWidth()).isCloseTo(240 / UITools.FONT_SCALE_FACTOR, within(1f));
                Labels labels = new Labels(result);
                labels.assertUses("Regular", regular);
                labels.assertUses("Italic", italic);
                labels.assertUses("alpha", gentium);
                BufferedImage image = new PDFRenderer(result).renderImage(0, UITools.FONT_SCALE_FACTOR);
                for (int baseline : new int[]{28, 62, 96})
                    assertThat(ink(image, baseline)).isGreaterThan(50);

                requireFullEmbedding(regular);
                requireFullEmbedding(italic);
                exportStyledLabels(regular, italic, gentium);
                try (PDDocument full = result()) {
                    Labels reference = new Labels(full);
                    reference.assertUses("Regular", regular);
                    reference.assertUses("Italic", italic);
                    assertSameArtwork(full, result);
                }
            }
        }
    }

    private void requireFullEmbedding(Path file) throws IOException {
        Files.write(file, new FontFixture(Files.readAllBytes(file)).embeddingFlags(NO_SUBSETTING).standalone());
    }

    private void exportStyledLabels(Path regular, Path italic, Path gentium) throws Exception {
        SvgExportText text = SvgExportText.forPdf(false, "");
        ExportPdf uut = new ExportPdf();
        SVGGraphics2D g = uut.createSVGGraphics2D(new Dimension(240, 120), text);
        draw(g, text, regular, Font.PLAIN, "Regular", 28);
        draw(g, text, italic, Font.ITALIC, "Italic", 62);
        draw(g, text, gentium, Font.PLAIN, "alpha", 96);
        publish(uut, pdf(), g, text);
    }

    @Test
    public void laysOutTheReplacementBeforeWritingSelectableText() throws Exception {
        Path replacement = fixture("gentium-subset.ttf");
        assertReplacementLayout(replacement);
        requireFullEmbedding(replacement);
        assertReplacementLayout(replacement);
    }

    private void assertReplacementLayout(Path replacement) throws Exception {
        Font font = font(replacement);
        String html = "<html>alpha beta <span style='font-family: Monospaced'>alpha beta alpha</span></html>";
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(font.getFamily());
            label(map, new Font(Font.SANS_SERIF, Font.PLAIN, 18), html, 100);
            capture(map, catalog(replacement));
            finish(map);
            try (PDDocument result = result()) {
                Labels labels = new Labels(result);
                labels.assertUses("alpha", replacement);
                labels.assertUses("beta", replacement);
                assertThat(labels.extracted.replaceAll("\\s", "")).isEqualTo("alphabetaalphabetaalpha");
                assertThat(labels.positions.stream().map(TextPosition::getY).distinct().count()).isGreaterThan(1);
                labels.assertFits(result);
                assertHasArtwork(result);
                label(map, font, html.replace("Monospaced", font.getFamily()), 100);
                capture(map, catalog(replacement));
                finish(map);
                try (PDDocument reference = result()) {
                    assertThat(labels.extracted).isEqualTo(new Labels(reference).extracted);
                    assertThat(result.getPage(0).getMediaBox().toString()).isEqualTo(reference.getPage(0).getMediaBox().toString());
                }
            }
        }
    }

    @Test
    public void outlinesIneligibleFontsWhenNoReplacementIsSelected() throws Exception {
        Path file = fixture("gentium-subset.ttf");
        try (DynamicSvgTestMap map = new DynamicSvgTestMap();
                MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery(file.toUri())) {
            SvgExportText text = SvgExportText.forPdf(false, "");
            SVGGraphics2D g = exporter.createSVGGraphics2D(new Dimension(240, 120), text);
            g.setColor(Color.BLACK);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 18));
            g.drawString("logical", 10, 28);
            g.setFont(font(file).deriveFont(Font.BOLD));
            g.drawString("beta", 10, 62);
            draw(g, text, file, Font.PLAIN, "alpha", 96);
            publish(exporter, pdf(), g, text);
            try (PDDocument result = result()) {
                Labels labels = new Labels(result);
                assertThat(labels.extracted.split("\\R")).containsExactly("beta", "alpha");
                labels.assertOnlyProgram(Files.readAllBytes(file));
                BufferedImage image = new PDFRenderer(result).renderImage(0, UITools.FONT_SCALE_FACTOR);
                assertThat(ink(image, 28)).isGreaterThan(50);
                assertThat(ink(image, 62)).isGreaterThan(50);
            }
        }
    }

    @Test
    public void preservesThePhysicalFaceForPlainAndBoldRequests() throws Exception {
        Path replacement = fixture("Inter-Regular.otf");
        for (int flags : new int[]{0, NO_SUBSETTING}) {
            FontFixture original = FontFixture.macNameGentium().weight(700).embeddingFlags(flags);
            FontFixture expected = FontFixture.compatibleGentium().weight(700).embeddingFlags(flags);
            Path file = writeFace(original);
            Font plain = expected.font().deriveFont(18f);
            SvgExportFonts catalog = new SvgExportFonts(Arrays.asList(file.toUri(), replacement.toUri()),
                    Arrays.asList(plain, font(replacement)));
            SvgExportText text;
            try (MockedStatic<SvgExportFonts> fonts = mockStatic(SvgExportFonts.class,
                    call -> "discover".equals(call.getMethod().getName()) ? catalog : call.callRealMethod())) {
                text = SvgExportText.forPdf(false, font(replacement).getFamily());
            }
            ExportPdf uut = new ExportPdf();
            SVGGraphics2D g = uut.createSVGGraphics2D(new Dimension(240, 100), text);
            g.setColor(Color.BLACK);
            g.setFont(text.resolve(plain));
            g.drawString("alpha", 10, 28);
            g.setFont(text.resolve(plain.deriveFont(Font.BOLD)));
            g.drawString("alpha", 10, 62);

            publish(uut, pdf(), g, text);

            try (PDDocument result = result()) {
                Labels labels = new Labels(result);
                assertThat(labels.extracted.split("\\R")).containsExactly("alpha", "alpha");
                labels.assertOnlyProgram(expected.standalone());
                assertThat(text.fontFaces()).hasSize(1);
                assertThat(text.fontFaces().values().iterator().next().bytes).isEqualTo(expected.standalone());
                BufferedImage image = new PDFRenderer(result).renderImage(0, UITools.FONT_SCALE_FACTOR);
                assertThat(ink(image, 28)).isEqualTo(ink(image, 62));
            }
        }
    }

    @Test
    public void keepsSyntheticStylesSelectableWithOneEmbeddedFace() throws Exception {
        for (FontFixture fixture : Arrays.asList(FontFixture.gentium(), FontFixture.inter())) {
            try (PDDocument full = syntheticLabels(fixture.embeddingFlags(NO_SUBSETTING));
                    PDDocument subset = syntheticLabels(fixture.embeddingFlags(0))) {
                assertSameArtwork(full, subset);
                BufferedImage image = new PDFRenderer(subset).renderImage(0, UITools.FONT_SCALE_FACTOR * 4);
                assertThat(darkPixels(image, 90)).isGreaterThan(darkPixels(image, 40));
                assertThat(darkPixels(image, 190)).isGreaterThan(darkPixels(image, 140));
                assertThat(leftEdge(image, 140)).isGreaterThan(leftEdge(image, 40));
                assertThat(leftEdge(image, 190)).isGreaterThan(leftEdge(image, 90));
            }
        }
    }

    private PDDocument syntheticLabels(FontFixture fixture) throws Exception {
        Path file = writeFace(fixture);
        try (MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery(file.toUri())) {
            ExportPdf uut = new ExportPdf();
            SvgExportText text = SvgExportText.forPdf(false, "");
            SVGGraphics2D g = uut.createSVGGraphics2D(new Dimension(240, 220), text);
            g.setColor(Color.BLACK);
            for (int style : new int[]{Font.PLAIN, Font.BOLD, Font.ITALIC, Font.BOLD | Font.ITALIC}) {
                g.setFont(text.resolve(font(file).deriveFont(style, 32f)));
                g.drawString("l alpha", 10, 40 + 50 * style);
            }
            publish(uut, pdf(), g, text);
        }
        PDDocument document = result();
        Labels labels = new Labels(document);
        assertThat(labels.extracted.split("\\R")).containsExactly("l alpha", "l alpha", "l alpha", "l alpha");
        labels.assertOnlyProgram(fixture.standalone());
        assertThat(document.getPage(0).getResources().getFontNames()).hasSize(1);
        labels.assertFits(document);
        return document;
    }

    private int darkPixels(BufferedImage image, int baseline) {
        int count = 0;
        for (int y = (baseline - 35) * 4; y < (baseline + 10) * 4; y++)
            for (int x = 0; x < image.getWidth(); x++)
                if ((image.getRGB(x, y) & 255) < 128)
                    count++;
        return count;
    }

    private int leftEdge(BufferedImage image, int baseline) {
        for (int x = 0; x < image.getWidth(); x++)
            if ((image.getRGB(x, (baseline - 14) * 4) & 255) < 128)
                return x;
        throw new AssertionError("Missing vertical stem at baseline " + baseline);
    }

    @Test
    public void outlinesARunThatTheSelectedFaceCannotDisplay() throws Exception {
        Path file = fixture("gentium-subset.ttf");
        try (DynamicSvgTestMap map = new DynamicSvgTestMap();
                MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery(file.toUri())) {
            SvgExportText text = SvgExportText.forPdf(false, font(file).getFamily());
            SVGGraphics2D g = exporter.createSVGGraphics2D(new Dimension(240, 120), text);
            Font original = text.resolve(font(file));
            Font replacement = text.resolve(new Font(Font.SERIF, Font.PLAIN, 18));
            assertThat(original.canDisplay('Q')).isFalse();
            g.setColor(Color.BLACK);
            g.setFont(original);
            g.drawString("aQa", 10, 28);
            AttributedString mixed = new AttributedString("bQbalpha");
            mixed.addAttribute(TextAttribute.FONT, replacement, 0, 3);
            mixed.addAttribute(TextAttribute.FONT, original.deriveFont(16f), 3, 8);
            g.drawString(mixed.getIterator(), 10, 62);
            publish(exporter, pdf(), g, text);
            try (PDDocument result = result()) {
                Labels labels = new Labels(result);
                assertThat(labels.extracted.trim()).isEqualTo("alpha");
                labels.assertUses("alpha", file);
                assertThat(labels.positions.get(0).getX()).isGreaterThan(10 / UITools.FONT_SCALE_FACTOR);
                assertThat(ink(new PDFRenderer(result).renderImage(0, UITools.FONT_SCALE_FACTOR), 28)).isGreaterThan(20);
            }
        }
    }

    @Test
    public void outlinesAllTextWhenShapesAreEnabled() throws Exception {
        Path file = fixture("gentium-subset.ttf");
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            when(map.resources.getBooleanProperty(ExportPdf.PDF_CONVERT_TEXT_TO_SHAPES)).thenReturn(true);
            label(map, font(file), "<html>alpha<br>beta</html>", 120);
            for (String saved : new String[]{font(file).getFamily(), "Unavailable"}) {
                when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(saved);
                capture(map, null);
                finish(map);
                try (PDDocument result = result()) {
                    assertThat(new Labels(result).positions).isEmpty();
                    assertThat(result.getPage(0).getResources().getFontNames()).isEmpty();
                    assertHasArtwork(result);
                }
            }
        }
    }

    @Test
    public void rejectsUnavailableReplacementWhenShapesAreDisabled() throws Exception {
        Files.write(pdf(), new byte[]{1, 2, 3});
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn("Missing Family");
            capture(map, new SvgExportFonts(Collections.emptyList(), Collections.emptyList()));
            assertThat(jobs).isEmpty();
            assertThat(errors).hasSize(1);
            assertThat(errors.get(0)).hasMessageContaining("Missing Family").hasMessageContaining("Change or clear")
                    .hasMessageContaining("Replacement font for SVG and PDF");
            assertThat(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).isEqualTo("Missing Family");
            assertThat(Files.readAllBytes(pdf())).containsExactly(1, 2, 3);
        }
    }

    @Test
    public void keepsTheSettingsChosenAtExportStart() throws Exception {
        Path file = fixture("gentium-subset.ttf");
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            label(map, new Font(Font.SERIF, Font.PLAIN, 18), "beta", 120);
            when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(font(file).getFamily());
            capture(map, catalog(file));
            when(map.resources.getBooleanProperty(ExportPdf.PDF_CONVERT_TEXT_TO_SHAPES)).thenReturn(true);
            when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn("Unavailable");
            finish(map);
            try (PDDocument result = result()) {
                new Labels(result).assertUses("beta", file);
            }
            capture(map, null);
            finish(map);
            try (PDDocument result = result()) {
                assertThat(new Labels(result).positions).isEmpty();
            }
        }
    }

    @Test
    public void stopsPdfCaptureWhenAnEmptyOutlinePaintsPixels() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            SVGGraphics2D g = exporter.createSVGGraphics2D(new Dimension(120, 80), SvgExportText.forPdf(true, ""));
            try {
                Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 24);
                GlyphVector painted = font.createGlyphVector(g.getFontRenderContext(), "A");
                GlyphVector pathless = mock(GlyphVector.class, delegatesTo(painted));
                doReturn(new java.awt.geom.Path2D.Float()).when(pathless).getGlyphOutline(anyInt(), anyFloat(), anyFloat());
                assertThatThrownBy(() -> g.drawGlyphVector(pathless, 10, 55)).hasMessageContaining("PDF")
                        .hasMessageContaining(font.getFontName())
                        .hasMessageContaining(Integer.toString(painted.getGlyphCode(0)));
            } finally {
                g.dispose();
            }
        }
    }

    @Test
    public void reportsVisibleGlyphsWithoutAnOutline() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            SVGGraphics2D g = exporter.createSVGGraphics2D(new Dimension(120, 80), SvgExportText.forPdf(true, ""));
            try {
                g.drawString(" ", 10, 55);
                ExportVectorGraphicTest.PathlessGlyph glyph = ExportVectorGraphicTest.findPathlessGlyph();
                org.junit.Assume.assumeTrue("No Java font paints the test emoji without an outline", glyph != null);
                assertThatThrownBy(() -> glyph.paint(g, 10, 55)).hasMessageContaining("PDF")
                        .hasMessageContaining(glyph.font.getFontName())
                        .hasMessageContaining(Integer.toString(glyph.glyphs(g).getGlyphCode(0)));
            } finally {
                g.dispose();
            }
        }
    }

    @Test
    public void preservesSelectableTextAndGlyphsInSubsets() throws Exception {
        String small = "Café → ≤ ≥ é";
        String large = "é ≥ Café ≤ →";
        Document artwork = artwork();
        Element svg = artwork.getDocumentElement();
        addLabel(svg, "sample", small, 45).setAttribute("font-size", "16");
        addLabel(svg, "sample", large, 110).setAttribute("font-size", "28");

        assertSubsetMatchesFull(artwork, FontFixture.inter(), small, large);
    }

    @Test
    public void preservesPositionedAndStyledTextWhenSubsetting() throws Exception {
        String[] labels = {"alpha", "beta", "help", "18"};
        for (FontFixture fixture : Arrays.asList(FontFixture.gentium(), FontFixture.inter())) {
            Document artwork = artwork();
            Font font = fixture.font().deriveFont(22f);
            FontRenderContext context = new FontRenderContext(null, true, true);
            for (int style : new int[]{Font.PLAIN, Font.BOLD, Font.ITALIC, Font.BOLD | Font.ITALIC}) {
                int baseline = 30 + 35 * style;
                String label = labels[style];
                Element text = addLabel(artwork.getDocumentElement(), "sample", label, baseline);
                text.setAttribute("font-size", "22");
                GlyphVector glyphs = font.createGlyphVector(context, label);
                StringBuilder positions = new StringBuilder("10");
                for (int i = 1; i < label.length(); i++)
                    positions.append(' ').append(10 + glyphs.getGlyphPosition(i).getX());
                text.setAttribute("x", positions.toString());
                if ((style & Font.BOLD) != 0) {
                    text.setAttribute("stroke", "black");
                    text.setAttribute("stroke-width", "0.8");
                }
                if ((style & Font.ITALIC) != 0)
                    text.setAttribute("transform", "matrix(1 0 -0.2125 1 " + (baseline * 0.2125) + " 0)");
            }

            assertSubsetMatchesFull(artwork, fixture, labels);
        }
    }

    private void assertSubsetMatchesFull(Document artwork, FontFixture fixture, String... inputs) throws Exception {
        Face fullFace = face(fixture.embeddingFlags(NO_SUBSETTING));
        Face subsetFace = face(fixture.embeddingFlags(0));
        ExportPdf uut = new ExportPdf();
        uut.publish(pdf(), (Document) artwork.cloneNode(true), Collections.singletonMap("sample", fullFace), false);
        try (PDDocument full = result()) {
            new Labels(full).assertOnlyProgram(fullFace.bytes);
            uut.publish(pdf(), artwork, Collections.singletonMap("sample", subsetFace), false);
            try (PDDocument subset = result()) {
                Labels labels = new Labels(subset);
                assertThat(subset.getPage(0).getResources().getFontNames()).hasSize(1);
                labels.assertOnlyProgram(subsetFace.bytes);
                assertThat(labels.extracted.split("\\R")).containsExactly(inputs);
                labels.assertFits(subset);
                assertSameArtwork(full, subset);
            }
        }
    }

    private void assertSameArtwork(PDDocument full, PDDocument subset) throws IOException {
        float scale = UITools.FONT_SCALE_FACTOR * 3;
        BufferedImage expected = new PDFRenderer(full).renderImage(0, scale);
        BufferedImage actual = new PDFRenderer(subset).renderImage(0, scale);
        assertThat(actual.getWidth()).isEqualTo(expected.getWidth());
        assertThat(actual.getHeight()).isEqualTo(expected.getHeight());
        assertInkNear(expected, actual);
        assertInkNear(actual, expected);
    }

    @Test
    public void bindsEachAliasToItsOwnFontAndEmbeddingMode() throws Exception {
        Map<String, Face> faces = facesWithSharedCffName(0, NO_SUBSETTING);
        Path directory = temporary.newFolder().toPath();
        PdfExportFonts uut = new PdfExportFonts(faces, directory);
        BindingObserver observer = new BindingObserver();
        observer.addTranscodingHint(AbstractFOPTranscoder.KEY_AUTO_FONTS, Boolean.FALSE);
        observer.addTranscodingHint(AbstractFOPTranscoder.KEY_STROKE_TEXT, Boolean.FALSE);
        observer.configure(uut.configuration());

        observer.transcode(new TranscoderInput(alternatingLabels("original", "renamed")),
                new TranscoderOutput(new ByteArrayOutputStream()));

        String original = observer.assertBinding("original", directory.resolve("original.otf"),
                FontFixture.inter().embeddingFlags(0).standalone(), EmbeddingMode.SUBSET);
        String renamed = observer.assertBinding("renamed", directory.resolve("renamed.otf"),
                FontFixture.other().embeddingFlags(NO_SUBSETTING).standalone(), EmbeddingMode.FULL);
        assertThat(original).isNotEqualTo(renamed);
    }

    private static class BindingObserver extends PDFTranscoder {
        private FontInfo bindings;

        @Override
        public BridgeContext createBridgeContext(String version) {
            bindings = graphics.getFontInfo();
            return super.createBridgeContext(version);
        }

        String assertBinding(String alias, Path source, byte[] expected, EmbeddingMode mode) throws IOException {
            String key = bindings.getInternalFontKey(new FontTriplet(alias, "normal", 400));
            Typeface font = bindings.getFonts().get(key);
            if (font instanceof LazyFont)
                font = ((LazyFont) font).getRealFont();
            assertThat(font).isInstanceOf(CustomFont.class);
            CustomFont physical = (CustomFont) font;
            assertThat(physical.getEmbedFileURI()).isEqualTo(source.toUri());
            assertThat(physical.getEmbeddingMode()).isEqualTo(mode);
            assertThat(Files.readAllBytes(source)).isEqualTo(expected);
            return key;
        }
    }

    @Test
    public void keepsBothFacesSelectableWhenTheirCffNamesMatch() throws Exception {
        assertBothOrders(facesWithSharedCffName(0, 0));
        assertBothOrders(facesWithSharedCffName(NO_SUBSETTING, 0));
        assertBothOrders(facesWithSharedCffName(0, NO_SUBSETTING));
    }

    private void assertBothOrders(Map<String, Face> faces) throws Exception {
        Map<String, Face> reversed = new LinkedHashMap<>();
        reversed.put("renamed", faces.get("renamed"));
        reversed.put("original", faces.get("original"));

        for (Map<String, Face> registration : Arrays.asList(faces, reversed)) {
            assertAlternatingFaces(registration, "original", "renamed");
            assertAlternatingFaces(registration, "renamed", "original");
        }
    }

    private Path writeFace(FontFixture fixture) throws IOException {
        String suffix = fixture.tables.containsKey("CFF ") ? ".otf" : ".ttf";
        return Files.write(temporary.newFolder().toPath().resolve("face" + suffix), fixture.standalone());
    }

    private Face face(FontFixture fixture) throws Exception {
        Path file = writeFace(fixture);
        return catalog(file).findOriginal(font(file));
    }

    private Map<String, Face> facesWithSharedCffName(int firstFlags, int secondFlags) throws Exception {
        Path original = writeFace(FontFixture.inter().embeddingFlags(firstFlags));
        Path renamed = writeFace(FontFixture.other().embeddingFlags(secondFlags));
        Font first = loadFont(original);
        Font second = loadFont(renamed);
        SvgExportFonts catalog = new SvgExportFonts(Arrays.asList(original.toUri(), renamed.toUri()),
                Arrays.asList(first, second));
        Map<String, Face> faces = new LinkedHashMap<>();
        faces.put("original", catalog.findOriginal(first));
        faces.put("renamed", catalog.findOriginal(second));

        assertThat(first.getPSName()).isNotEqualTo(second.getPSName());
        assertThat(faces.values()).doesNotContainNull();
        byte[] originalBytes = faces.get("original").bytes;
        byte[] renamedBytes = faces.get("renamed").bytes;
        assertThat(originalBytes).isNotEqualTo(renamedBytes);
        assertThat(TestFonts.cffName(originalBytes)).isEqualTo(TestFonts.cffName(renamedBytes));
        return faces;
    }

    private void assertAlternatingFaces(Map<String, Face> faces, String first, String second) throws Exception {
        ExportPdf uut = new ExportPdf();
        uut.publish(pdf(), alternatingLabels(first, second), faces, false);

        try (PDDocument result = result()) {
            Labels labels = new Labels(result);
            PDFont firstFont = labels.assertProgram("A1", faces.get(first).bytes);
            PDFont secondFont = labels.assertProgram("B2", faces.get(second).bytes);
            assertThat(firstFont.getCOSObject()).isNotSameAs(secondFont.getCOSObject());
            assertThat(labels.assertProgram("C3", faces.get(first).bytes)).isSameAs(firstFont);
            assertThat(labels.assertProgram("D4", faces.get(second).bytes)).isSameAs(secondFont);
        }
    }

    private Document artwork() {
        Document document = GenericDOMImplementation.getDOMImplementation()
                .createDocument(SVGConstants.SVG_NAMESPACE_URI, "svg", null);
        Element svg = document.getDocumentElement();
        svg.setAttribute("width", "240");
        svg.setAttribute("height", "160");
        return document;
    }

    private Document alternatingLabels(String first, String second) {
        Document document = artwork();
        Element svg = document.getDocumentElement();
        addLabel(svg, first, "A1", 30);
        addLabel(svg, second, "B2", 65);
        addLabel(svg, first, "C3", 100);
        addLabel(svg, second, "D4", 135);
        return document;
    }

    private Element addLabel(Element svg, String alias, String label, int baseline) {
        Element text = svg.getOwnerDocument().createElementNS(SVGConstants.SVG_NAMESPACE_URI, "text");
        text.setAttribute("font-family", alias);
        text.setAttribute("x", "10");
        text.setAttribute("y", Integer.toString(baseline));
        text.setTextContent(label);
        svg.appendChild(text);
        return text;
    }

    @Test
    public void preservesDestinationWhenStagingAFontFails() throws Exception {
        Path file = fixture("gentium-subset.ttf");
        Files.write(pdf(), new byte[]{1, 2, 3});
        IOException failure = new IOException("Cannot stage font");
        AtomicReference<Path> fontDirectory = new AtomicReference<>();
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            label(map, font(file), "alpha", 120);
            capture(map, catalog(file));
            try (MockedStatic<Files> files = mockStatic(Files.class, call -> {
                if (call.getMethod().getName().equals("write") && call.getArgument(0).toString().endsWith(".ttf")) {
                    Path target = call.getArgument(0);
                    fontDirectory.set(target.getParent());
                    throw failure;
                }
                return call.callRealMethod();
            })) {
                finish(map);
            }
            assertThat(errors).hasSize(1);
            assertThat(errors.get(0)).hasMessageContaining(font(file).getPSName()).hasCause(failure);
            assertThat(Files.readAllBytes(pdf())).containsExactly(1, 2, 3);
            assertThat(temporary.getRoot().list((dir, name) -> name.startsWith(".freeplane-"))).isEmpty();
            assertThat(fontDirectory.get()).doesNotExist();
        }
    }

    @Test
    public void keepsTheViewAndDestinationWhenPdfExportFails() throws Exception {
        Path file = fixture("gentium-subset.ttf");
        Files.write(pdf(), new byte[]{1, 2, 3});
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            label(map, font(file), "alpha", 120);
            map.onEdt(() -> {
                map.view.setZoom(1.5f);
                map.icon(root, new Icon() {
                    public int getIconHeight() { return 12; }
                    public int getIconWidth() { return 12; }
                    public void paintIcon(Component c, Graphics g, int x, int y) {
                        throw new IllegalStateException("capture failed");
                    }
                });
                map.configureLabel(root, font(file), 120);
                return null;
            });
            Rectangle bounds = map.node(root).getMainView().getBounds();
            int changes = map.model.getNumberOfChangesSinceLastSave();
            capture(map, catalog(file));
            assertThat(errors).hasSize(1);
            assertThat(errors.remove(0)).hasMessage("capture failed");
            assertThat(map.node(root).getMainView().getBounds()).isEqualTo(bounds);
            assertThat(jobs).isEmpty();
            assertThat(Files.readAllBytes(pdf())).containsExactly(1, 2, 3);
            map.onEdt(() -> { map.icon(root, null); return null; });

            capture(map, catalog(file));
            try (MockedStatic<Files> files = mockStatic(Files.class, call -> {
                if (call.getMethod().getName().equals("newOutputStream") && call.getArgument(0).toString().endsWith(".pdf"))
                    throw new IOException("transcode failed");
                return call.callRealMethod();
            })) {
                finish(map);
            }
            assertThat(errors.remove(0)).hasMessage("transcode failed");
            assertThat(Files.readAllBytes(pdf())).containsExactly(1, 2, 3);

            capture(map, catalog(file));
            try (MockedStatic<Files> files = mockStatic(Files.class, call -> {
                if (call.getMethod().getName().equals("move"))
                    throw new IOException("publication failed");
                return call.callRealMethod();
            })) {
                finish(map);
            }
            assertThat(errors.remove(0)).hasMessage("publication failed");
            assertThat(Files.readAllBytes(pdf())).containsExactly(1, 2, 3);
            assertThat(temporary.getRoot().list((dir, name) -> name.startsWith(".freeplane-"))).isEmpty();
            assertThat(map.view.getZoom()).isEqualTo(1.5f);
            assertThat(map.model.getNumberOfChangesSinceLastSave()).isEqualTo(changes);
            assertThat(root.getText()).isEqualTo("alpha");
        }
    }

    @Test
    public void preservesOutlinedMapArtwork() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 18);
            NodeModel outer = map.model.getRootNode();
            NodeModel root = map.add(outer, "<html><font color='#ff0000'>שלום</font></html>", false);
            NodeModel branch = map.add(root, "branch", true);
            map.add(branch, "folded text", false);
            NodeModel leaf = map.add(root, "leaf", false);
            NodeModel excluded = map.add(root, "excluded", false);
            Filter filter = new Filter(node -> node != excluded, false, false, false, false, Filter.FilteredElement.NODE, null);
            map.onEdt(() -> {
                map.attach();
                map.narrowRoot(root);
                map.filter(filter);
                map.node(root).getMainView().setFont(font);
                map.placeNode(root, 0, 0, 780, 260);
                map.placeNode(branch, 20, 80, 280, 60);
                map.placeNode(leaf, 410, 80, 280, 130);
                map.tags(leaf, TagLocation.UNDER_NODES, font, new Tag("tag", Color.BLUE));
                map.prepareAttributes(leaf, font, true, new Attribute("key", "value"));
                when(map.model.getExtension(MapStyleModel.class)
                        .getStyleNodeSafe(MapStyleModel.TAG_STYLE)).thenReturn(leaf);
                map.hyperlink(leaf, "https://example.org/");
                ConnectorModel connector = map.connect(branch, leaf);
                Connectors.of(map.view).add(connector);
                when(map.links.hasNodeLinks(map.model, map.view)).thenCallRealMethod();
                when(map.links.getLinksFrom(any(), any())).thenCallRealMethod();
                when(map.links.getLinksTo(any(), any())).thenCallRealMethod();
                when(map.links.getMiddleLabel(connector)).thenReturn("connector");
                when(map.links.getLabelFontSize(connector)).thenReturn(18);
                when(map.links.getLabelFontFamily(connector)).thenReturn(Font.SANS_SERIF);
                return null;
            });
            BufferedImage expected = map.onEdt(() -> new MapViewExportCapture(map.view).capturePrinting(null, bounds -> {
                BufferedImage image = new BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = image.createGraphics();
                try {
                    g.setColor(Color.WHITE);
                    g.fillRect(0, 0, bounds.width, bounds.height);
                    g.translate(-bounds.x, -bounds.y);
                    map.view.print(g);
                } finally {
                    g.dispose();
                }
                return image;
            }));
            when(map.resources.getBooleanProperty(ExportPdf.PDF_CONVERT_TEXT_TO_SHAPES)).thenReturn(true);
            capture(map, null);
            finish(map);
            assertThat(map.view.getRoot().getNode()).isSameAs(root);
            assertThat(map.node(branch).isFolded()).isTrue();
            assertThat(map.view.getFilter()).isSameAs(filter);
            try (PDDocument result = result()) {
                assertThat(result.getNumberOfPages()).isOne();
                assertThat(result.getPage(0).getAnnotations()).isEmpty();
                assertThat(new Labels(result).positions).isEmpty();
                BufferedImage actual = new PDFRenderer(result).renderImage(0, UITools.FONT_SCALE_FACTOR);
                assertThat(actual.getWidth()).isCloseTo(expected.getWidth(), within(2));
                assertThat(actual.getHeight()).isCloseTo(expected.getHeight(), within(2));
                assertInkNear(expected, actual);
                assertInkNear(actual, expected);
            }
        }
    }

    private void assertInkNear(BufferedImage source, BufferedImage target) {
        int dark = 0;
        int matched = 0;
        for (int y = 0; y < source.getHeight(); y++)
            for (int x = 0; x < source.getWidth(); x++) {
                Color color = new Color(source.getRGB(x, y));
                if (Math.min(color.getRed(), Math.min(color.getGreen(), color.getBlue())) > 110)
                    continue;
                dark++;
                if (hasNearbyColor(target, x, y, color))
                    matched++;
            }
        assertThat(dark).isGreaterThan(50);
        assertThat(matched).isGreaterThan((int) (0.90 * dark));
    }

    private boolean hasNearbyColor(BufferedImage image, int x, int y, Color color) {
        for (int row = Math.max(0, y - 2); row <= Math.min(y + 2, image.getHeight() - 1); row++)
            for (int col = Math.max(0, x - 2); col <= Math.min(x + 2, image.getWidth() - 1); col++) {
                Color other = new Color(image.getRGB(col, row));
                if (Math.abs(other.getRed() - color.getRed()) < 100
                        && Math.abs(other.getGreen() - color.getGreen()) < 100
                        && Math.abs(other.getBlue() - color.getBlue()) < 100)
                    return true;
            }
        return false;
    }

    private Path fixture(String name) throws Exception {
        return Files.write(temporary.newFile(name).toPath(), DynamicSvgTestMap.bundledFontBytes(name));
    }

    private void draw(SVGGraphics2D g, SvgExportText text, Path file, int style, String label, int y) throws Exception {
        Font font = loadFont(file).deriveFont(style, 18f);
        g.setFont(text.resolve(font));
        g.setColor(Color.BLACK);
        g.drawString(label, 10, y);
    }

    private void publish(ExportPdf export, Path pdf, SVGGraphics2D g, SvgExportText text) throws Exception {
        Document document = g.getDOMFactory();
        g.getRoot(document.getDocumentElement());
        text.addGlyphPaths(document.getDocumentElement());
        g.dispose();
        export.publish(pdf, document, text.fontFaces(), !text.embedsFonts());
    }

    private int ink(BufferedImage image, int baseline) {
        int count = 0;
        for (int y = baseline - 18; y < baseline + 5; y++)
            for (int x = 8; x < 130; x++)
                if (image.getRGB(x, y) != Color.WHITE.getRGB())
                    count++;
        return count;
    }

    private static class Labels extends PDFTextStripper {
        final List<TextPosition> positions = new ArrayList<>();
        final String extracted;

        Labels(PDDocument document) throws IOException {
            extracted = getText(document);
        }

        @Override
        protected void processTextPosition(TextPosition position) {
            positions.add(position);
            super.processTextPosition(position);
        }

        void assertFits(PDDocument document) {
            float width = document.getPage(0).getMediaBox().getWidth();
            float height = document.getPage(0).getMediaBox().getHeight();
            for (TextPosition position : positions) {
                assertThat(position.getX()).isGreaterThanOrEqualTo(0f);
                assertThat(position.getX() + position.getWidth()).isLessThanOrEqualTo(width + 1);
                assertThat(position.getY()).isBetween(position.getHeight(), height);
            }
        }

        void assertUses(String label, Path file) throws IOException {
            assertProgram(label, Files.readAllBytes(file));
        }

        PDFont assertProgram(String label, byte[] expected) throws IOException {
            PDFont font = fontFor(label);
            assertEmbeddedProgram(font, expected);
            return font;
        }

        void assertOnlyProgram(byte[] expected) throws IOException {
            assertThat(positions).isNotEmpty();
            PDFont font = positions.get(0).getFont();
            assertThat(positions).allMatch(position -> position.getFont() == font);
            assertEmbeddedProgram(font, expected);
        }

        private PDFont fontFor(String label) {
            assertThat(extracted).contains(label);
            StringBuilder characters = new StringBuilder();
            positions.forEach(p -> characters.append(p.getUnicode()));
            int start = characters.indexOf(label);
            assertThat(start).isNotNegative();
            PDFont font = positions.get(start).getFont();
            for (int i = start; i < start + label.length(); i++)
                assertThat(positions.get(i).getFont()).isSameAs(font);
            return font;
        }

        private static void assertEmbeddedProgram(PDFont font, byte[] expected) throws IOException {
            assertThat(font.isEmbedded()).isTrue();
            PDFontDescriptor descriptor = font.getFontDescriptor();
            byte[] program = (descriptor.getFontFile2() == null ? descriptor.getFontFile3() : descriptor.getFontFile2())
                    .toByteArray();
            FontFixture source = new FontFixture(expected);
            if ((source.table("OS/2").getShort(8) & NO_SUBSETTING) != 0)
                assertThat(program).isEqualTo(expected);
            else {
                assertThat(program.length).isPositive().isLessThan(expected.length);
                assertThat(glyphCount(program, source.tables.containsKey("CFF ")))
                        .isPositive().isLessThan(Short.toUnsignedInt(source.table("maxp").getShort(4)));
            }
        }

        private static int glyphCount(byte[] program, boolean cff) throws IOException {
            if (!cff)
                return Short.toUnsignedInt(new FontFixture(program).table("maxp").getShort(4));
            try (RandomAccessReadBuffer input = new RandomAccessReadBuffer(program)) {
                return new CFFParser().parse(input).get(0).getNumCharStrings();
            }
        }
    }
}
