// SPDX-License-Identifier: GPL-2.0-or-later
package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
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
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.Icon;

import org.apache.batik.svggen.SVGGraphics2D;
import org.apache.fop.fonts.autodetect.FontFileFinder;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDStream;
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
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.freeplane.view.swing.map.MapViewExportCapture;
import org.freeplane.view.swing.map.TagLocation;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;

public class ExportPdfTest {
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
        return Font.createFont(Font.TRUETYPE_FONT, file.toFile()).deriveFont(18f);
    }

    private SvgExportFonts catalog(Path file) throws Exception {
        return new SvgExportFonts(Collections.singleton(file.toUri()), Collections.singleton(font(file)));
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
        Files.write(gentium, SvgExportFontsTest.withEmbeddingFlags(Files.readAllBytes(gentium), 256));
        Path pdf = temporary.getRoot().toPath().resolve("styled.pdf");
        try (DynamicSvgTestMap map = new DynamicSvgTestMap();
                MockedStatic<SvgExportFonts> fonts = SvgExportFontLayoutTest.fontDiscovery(
                        regular.toUri(), italic.toUri(), gentium.toUri())) {
            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
            SvgExportText text = SvgExportText.forPdf(false, "");
            ExportPdf export = new ExportPdf();
            SVGGraphics2D g = export.createSVGGraphics2D(new Dimension(240, 120), text);
            draw(g, text, regular, Font.PLAIN, "Regular", 28);
            draw(g, text, italic, Font.ITALIC, "Italic", 62);
            draw(g, text, gentium, Font.PLAIN, "alpha", 96);
            publish(export, pdf, g, text);

            try (PDDocument result = Loader.loadPDF(pdf.toFile())) {
                assertThat(result.getPage(0).getMediaBox().getWidth()).isCloseTo(240 / UITools.FONT_SCALE_FACTOR, within(1f));
                Labels labels = new Labels(result);
                labels.assertUses("Regular", regular);
                labels.assertUses("Italic", italic);
                labels.assertUses("alpha", gentium);
                BufferedImage image = new PDFRenderer(result).renderImage(0, UITools.FONT_SCALE_FACTOR);
                for (int baseline : new int[]{28, 62, 96})
                    assertThat(ink(image, baseline)).isGreaterThan(50);
            }
        }
    }

    @Test
    public void laysOutTheReplacementBeforeWritingSelectableText() throws Exception {
        Path replacement = fixture("gentium-subset.ttf");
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
                assertThat(labels.extracted.trim()).isEqualTo("alpha");
                labels.assertUses("alpha", file);
                BufferedImage image = new PDFRenderer(result).renderImage(0, UITools.FONT_SCALE_FACTOR);
                assertThat(ink(image, 28)).isGreaterThan(50);
                assertThat(ink(image, 62)).isGreaterThan(50);
            }
        }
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
    public void rejectsAnUnusableFopFontBinding() throws Exception {
        Path file = fixture("gentium-subset.ttf");
        Files.write(pdf(), new byte[]{1, 2, 3});
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            label(map, font(file), "alpha", 120);
            capture(map, catalog(file));
            byte[] wrongFace = DynamicSvgTestMap.bundledFontBytes("Inter-Regular.otf");
            try (MockedStatic<Files> files = mockStatic(Files.class, call -> {
                if (call.getMethod().getName().equals("write") && call.getArgument(0).toString().endsWith(".ttf")) {
                    Path target = call.getArgument(0);
                    Files.copy(new ByteArrayInputStream(wrongFace), target);
                    return target;
                }
                return call.callRealMethod();
            })) {
                finish(map);
            }
            assertEmbeddingFailure(file);
        }
    }

    private void assertEmbeddingFailure(Path file) throws Exception {
        assertThat(errors).hasSize(1);
        assertThat(errors.get(0)).hasMessageContaining(font(file).getPSName());
        assertThat(Files.readAllBytes(pdf())).containsExactly(1, 2, 3);
        assertThat(temporary.getRoot().list((dir, name) -> name.startsWith(".freeplane-"))).isEmpty();
    }

    @Test
    public void rejectsAnUnembeddedFaceAfterFopAcceptsItsBinding() throws Exception {
        Path file = fixture("gentium-subset.ttf");
        Files.write(pdf(), new byte[]{1, 2, 3});
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            label(map, font(file), "alpha", 120);
            for (byte[] bytes : new byte[][]{null, new byte[0], DynamicSvgTestMap.bundledFontBytes("listcontrols.ttf")}) {
                errors.clear();
                capture(map, catalog(file));
                try (MockedStatic<Loader> loader = mockStatic(Loader.class, call -> {
                    PDDocument doc = (PDDocument) call.callRealMethod();
                    if (call.getArgument(0) instanceof File) {
                        PDResources resources = doc.getPage(0).getResources();
                        COSName name = resources.getFontNames().iterator().next();
                        PDFontDescriptor descriptor = resources.getFont(name).getFontDescriptor();
                        descriptor.setFontFile2(bytes == null ? null : new PDStream(doc, new ByteArrayInputStream(bytes)));
                    }
                    return doc;
                })) {
                    finish(map);
                }
                assertEmbeddingFailure(file);
            }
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
        Font font = Font.createFont(Font.TRUETYPE_FONT, file.toFile()).deriveFont(style, 18f);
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

        void assertUses(String label, Path file) throws Exception {
            assertThat(extracted).contains(label);
            StringBuilder characters = new StringBuilder();
            positions.forEach(p -> characters.append(p.getUnicode()));
            int start = characters.indexOf(label);
            assertThat(start).isNotNegative();
            PDFont font = positions.get(start).getFont();
            for (int i = start; i < start + label.length(); i++)
                assertThat(positions.get(i).getFont()).isSameAs(font);
            assertThat(font.getName()).isEqualTo(Font.createFont(Font.TRUETYPE_FONT, file.toFile()).getPSName());
            PDFontDescriptor descriptor = font.getFontDescriptor();
            assertThat((descriptor.getFontFile2() == null ? descriptor.getFontFile3() : descriptor.getFontFile2())
                    .toByteArray()).isEqualTo(Files.readAllBytes(file));
        }
    }
}
