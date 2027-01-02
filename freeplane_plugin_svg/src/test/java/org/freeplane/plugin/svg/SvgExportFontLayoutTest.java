package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.freeplane.plugin.svg.TestFonts.loadFont;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.awt.geom.AffineTransform;
import java.awt.geom.PathIterator;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.RenderedImage;
import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import javax.swing.Icon;
import javax.swing.JTable;
import javax.swing.plaf.basic.BasicHTML;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.apache.batik.parser.AWTPathProducer;
import org.apache.batik.svggen.ImageHandlerBase64Encoder;
import org.apache.batik.svggen.SVGGeneratorContext;
import org.apache.batik.svggen.SVGGraphics2DIOException;
import org.apache.batik.svggen.SVGGraphics2DRuntimeException;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.components.html.ScaledHTML;
import org.freeplane.core.undo.IUndoHandler;
import org.freeplane.features.attribute.Attribute;
import org.freeplane.features.attribute.NodeAttributeTableModel;
import org.freeplane.features.export.mindmapmode.IExportEngine;
import org.freeplane.features.icon.Tag;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.Connectors;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.freeplane.view.swing.map.MainView;
import org.freeplane.view.swing.map.MapViewExportCapture;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.TagLocation;
import org.freeplane.view.swing.map.link.ConnectorView;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import com.google.gson.JsonObject;

public class SvgExportFontLayoutTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void keepsStyledCharactersInBothSvgExports() throws Exception {
        for (int flags : new int[]{0, 0x0100}) {
            FontFixture fixture = FontFixture.gentium().embeddingFlags(flags);
            Path folder = temporary.newFolder().toPath();
            Path file = Files.write(folder.resolve("sample.ttf"), fixture.standalone());

            exportSyntheticSamples(folder, file);

            for (String extension : Arrays.asList("svg", "html")) {
                Path output = folder.resolve("styles." + extension);
                Element svg = artwork(output, extension);
                for (int style = 0; style < 4; style++) {
                    Element line = textElement(svg, "l alpha" + style);
                    assertThat(inheritedFontFamily(line)).isEqualTo("export-font-0");
                    assertThat(line.getAttribute("stroke-width").isEmpty()).isEqualTo((style & Font.BOLD) == 0);
                    assertThat(line.getAttribute("transform").contains("matrix")).isEqualTo((style & Font.ITALIC) != 0);
                }
                assertThat(textElement(svg, "45").getElementsByTagName("tspan").getLength()).isEqualTo(2);
                byte[] embedded;
                if ("svg".equals(extension)) {
                    String css = elements(svg, "style").get(0).getTextContent();
                    assertThat(css.split("@font-face", -1)).hasSize(2);
                    embedded = svgProgram(css, textElement(svg, "l alpha0"), "truetype");
                } else {
                    JsonObject manifest = DynamicSvgDocumentTest.manifest(read(output));
                    assertThat(manifest.getAsJsonArray("fontFaces")).hasSize(1);
                    JsonObject face = manifest.getAsJsonArray("fontFaces").get(0).getAsJsonObject();
                    assertThat(face.get("family").getAsString()).isEqualTo("export-font-0");
                    embedded = Base64.getDecoder().decode(face.get("data").getAsString());
                }
                byte[] original = fixture.standalone();
                TestFonts.assertSameGlyphs(original, embedded, "l alpha012345");
                if (flags == 0) {
                    assertThat(embedded.length).isLessThan(original.length);
                    assertDigitsOmitted(embedded, "9");
                } else
                    assertThat(embedded).isEqualTo(original);
            }
        }
    }

    static void exportSyntheticSamples(Path folder, Path file) throws Exception {
        Font font = loadFont(file).deriveFont(32f);
        List<String> errors = new ArrayList<>();
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                NodeModel root = map.model.getRootNode();
                root.setUserObject("");
                map.attach();
                map.placeNode(root, 0, 0, 320, 280);
                map.node(root).getContent().setSize(320, 280);
                map.node(root).getMainView().setSize(320, 280);
                map.icon(root, new Icon() {
                    @Override public int getIconWidth() { return 240; }
                    @Override public int getIconHeight() { return 250; }
                    @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
                        Graphics2D child = (Graphics2D) graphics.create();
                        try {
                            child.setColor(Color.BLACK);
                            for (int style : new int[]{Font.PLAIN, Font.BOLD, Font.ITALIC, Font.BOLD | Font.ITALIC}) {
                                child.setFont(font.deriveFont(style));
                                child.drawString("l alpha" + style, x + 10, y + 36 + style * 48);
                            }
                            AttributedString spans = new AttributedString("45");
                            spans.addAttribute(TextAttribute.FONT, font);
                            spans.addAttribute(TextAttribute.FOREGROUND, Color.RED, 1, 2);
                            child.drawString(spans.getIterator(), x + 10, y + 228);
                        } finally {
                            child.dispose();
                        }
                    }
                });
                when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                try (MockedStatic<SvgExportFonts> fonts = fontDiscovery(file.toUri());
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    new ExportSvg().export(Collections.singletonList(root), folder.resolve("styles.svg").toFile());
                    new ExportDynamicSvg().export(Collections.singletonList(root), folder.resolve("styles.html").toFile());
                }
                return null;
            });
            assertThat(errors).isEmpty();
        }
    }

    @Test
    public void wrapsSyntheticReplacementTextBeforeCapture() throws Exception {
        FontFixture fixture = FontFixture.gentium();
        Font replacement = fixture.font();
        URI file = fontFile("regular.ttf", fixture.standalone());
        Font original = new Font(Font.SANS_SERIF, Font.PLAIN, 32);
        String html = "<html><b>alpha beta alpha beta</b> 18</html>";
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                NodeModel root = map.model.getRootNode();
                root.setUserObject(html);
                map.attach();
                map.configureLabel(root, original, 1000);
                MainView label = map.node(root).getMainView();
                MapViewExportCapture capture = new MapViewExportCapture(map.view);
                int plainWidth = capture.capture(f -> replacement.deriveFont(f.getSize2D()), context -> label.getWidth());
                map.configureLabel(root, original, plainWidth);
                int originalHeight = label.getHeight();
                String originalText = root.getText();
                int plainHeight = capture.capture(f -> replacement.deriveFont(f.getSize2D()), context -> label.getHeight());
                int styledHeight = capture.capture(f -> replacement.deriveFont(f.getStyle(), f.getSize2D()),
                        context -> label.getHeight());
                assertThat(styledHeight).isGreaterThan(plainHeight);
                when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(replacement.getFamily());
                List<String> errors = new ArrayList<>();
                try (MockedStatic<SvgExportFonts> fonts = fontDiscovery(file);
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    for (IExportEngine uut : exporters()) {
                        String extension = extension(uut);
                        Path output = destination("synthetic", extension);
                        uut.export(Collections.singletonList(root), output.toFile());
                        assertThat(errors).isEmpty();
                        List<Element> lines = textElements(artwork(output, extension));
                        Map<String, String> byBaseline = lines.stream().collect(Collectors.groupingBy(
                                line -> line.getAttribute("y"), LinkedHashMap::new,
                                Collectors.mapping(Element::getTextContent, Collectors.joining())));
                        assertThat(byBaseline).hasSize(2);
                        assertThat(byBaseline.values().stream().map(line -> line.replace('\u00a0', ' ').trim())
                                .collect(Collectors.joining(" "))).isEqualTo("alpha beta alpha beta 18");
                        assertThat(lines.get(0).getAttribute("stroke-width")).isNotEmpty();
                        assertThat(label.getFont()).isSameAs(original);
                        assertThat(label.getHeight()).isEqualTo(originalHeight);
                        assertThat(root.getText()).isEqualTo(originalText);
                    }
                }
                return null;
            });
        }
    }

    @Test
    public void embedsUserFontsInBothSvgFormats() throws Exception {
        byte[] bytes = SvgExportFontsTest.withEmbeddingFlags(DynamicSvgTestMap.gentiumBytes(), 256);
        Path data = temporary.newFolder().toPath();
        Files.write(Files.createDirectories(data.resolve("fonts")).resolve("user.ttf"), bytes);
        List<URI> files = new ArrayList<>();
        DirectoryFontFileLocator.addDirectories(files, "Linux", null, null, key -> data.toString());
        Font font = registerTestFont(bytes).deriveFont(18f);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                NodeModel root = map.model.getRootNode();
                root.setUserObject("<html>alpha<br>beta</html>");
                when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(font.getFamily());
                map.attach();
                map.configureLabel(root, font, 80);
                assertThat(new SvgExportFonts(files, Collections.singleton(font)).findOriginal(font)).isNotNull();
                List<String> errors = new ArrayList<>();
                try (MockedStatic<SvgExportFonts> factory = fontDiscovery(files.toArray(new URI[0]));
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    for (IExportEngine exporter : exporters()) {
                        String extension = extension(exporter);
                        Path original = destination("original", extension);
                        Path embedded = destination("embedded", extension);
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
                        exporter.export(Collections.singletonList(root), original.toFile());
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                        exporter.export(Collections.singletonList(root), embedded.toFile());

                        assertThat(errors).isEmpty();
                        Element result = artwork(embedded, extension);
                        assertThatTextUsesTheSameLinesAndPositions(result, artwork(original, extension));
                        assertThat(textElements(result)).hasSizeGreaterThan(1)
                                .allSatisfy(run -> assertThat(inheritedFontFamily(run)).isEqualTo("export-font-0"));
                        String encoded = Base64.getEncoder().encodeToString(bytes);
                        if ("svg".equals(extension))
                            assertThat(read(embedded)).contains("font-family: export-font-0", "base64," + encoded);
                        else {
                            JsonObject face = DynamicSvgDocumentTest.manifest(read(embedded))
                                    .getAsJsonArray("fontFaces").get(0).getAsJsonObject();
                            assertThat(face.get("family").getAsString()).isEqualTo("export-font-0");
                            assertThat(face.get("data").getAsString()).isEqualTo(encoded);
                        }
                    }
                }
                return null;
            });
        }
    }

    @Test
    public void embedsSelectedCollectionFacesInBothSvgFormats() throws Exception {
        FontFixture gentium = FontFixture.gentium().embeddingFlags(256);

        List<byte[]> embedded = exportCollectionLabels(gentium);

        assertThat(embedded).hasSize(2).allSatisfy(face -> assertThat(face).isEqualTo(gentium.standalone()));
    }

    @Test
    public void subsetsAnExtractedTrueTypeFaceInBothSvgExports() throws Exception {
        FontFixture gentium = FontFixture.gentiumWithMetadata();
        gentium.useMacRomanFormatSix(0, 256);
        gentium.tables.put("GSUB", GsubFixture.extendedSubstitutions(gentium.font()));
        byte[] full = gentium.standalone();

        List<byte[]> subsets = exportCollectionLabels(gentium);

        assertThat(subsets).hasSize(2);
        for (byte[] subset : subsets) {
            assertThat(subset.length).isLessThan(full.length);
            FontFixture embedded = new FontFixture(subset);
            assertThat(embedded.tables.get("meta")).containsExactly(gentium.tables.get("meta"));
            assertThat(embedded.tables.get("cmap")).containsExactly(gentium.tables.get("cmap"));
            assertThat(embedded.tables.get("GSUB")).containsExactly(gentium.tables.get("GSUB"));
            TestFonts.assertSameGlyphs(full, subset, "alpha1234");
        }
    }

    static void collectionLabels(DynamicSvgTestMap map, Font first, Font second) {
        NodeModel root = map.model.getRootNode();
        root.setUserObject("");
        NodeModel alpha = map.add(root, "alpha", false);
        NodeModel beta = map.add(root, "beta", false);
        map.attach();
        map.configureLabel(alpha, first.deriveFont(18f), 180);
        map.configureLabel(beta, second.deriveFont(18f), 180);
        map.placeNode(root, 0, 0, 480, 250);
        map.placeNode(alpha, 30, 70, 220, 60);
        map.placeNode(beta, 30, 150, 220, 60);
    }

    private List<byte[]> exportCollectionLabels(FontFixture gentium) throws Exception {
        FontFixture inter = FontFixture.inter();
        FontFixture unused = FontFixture.italic();
        Path file = FontFixture.collection(temporary.newFile("mixed.otc").toPath(), unused, gentium, inter);
        Font original = gentium.font();
        Font replacement = inter.font();
        List<Font> available = Arrays.asList(original, replacement, unused.font());
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                collectionLabels(map, original, replacement);
                NodeModel root = map.model.getRootNode();
                NodeModel beta = root.getChildAt(1);
                List<String> errors = new ArrayList<>();
                try (MockedStatic<SvgExportFonts> fonts = fontDiscovery(Collections.singletonList(file.toUri()), available);
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(replacement.getFamily());
                    for (IExportEngine uut : exporters()) {
                        String extension = extension(uut);
                        map.configureLabel(beta, replacement.deriveFont(18f), 180);
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
                        uut.export(Collections.singletonList(root), destination("original", extension).toFile());
                        map.configureLabel(beta, new Font(Font.SANS_SERIF, Font.PLAIN, 18), 180);
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                        uut.export(Collections.singletonList(root), destination("embedded", extension).toFile());
                        assertThat(errors).isEmpty();
                    }
                }
                return null;
            });
            return Arrays.asList(staticTrueTypeProgram(inter), dynamicTrueTypeProgram(map.model.getRootNode(), inter));
        }
    }

    private byte[] staticTrueTypeProgram(FontFixture inter) throws Exception {
        Element svg = artwork(destination("embedded", "svg"), "svg");
        assertThatTextUsesTheSameLinesAndPositions(svg, artwork(destination("original", "svg"), "svg"));
        String css = elements(svg, "style").get(0).getTextContent();
        assertThat(css.split("@font-face", -1)).hasSize(3);
        assertThat(svgProgram(css, textElement(svg, "beta"), "opentype")).isEqualTo(inter.standalone());
        return svgProgram(css, textElement(svg, "alpha"), "truetype");
    }

    private byte[] svgProgram(String css, Element run, String format) {
        String alias = inheritedFontFamily(run);
        assertThat(alias).startsWith("export-font-");
        int rule = css.indexOf("font-family: " + alias + ";");
        assertThat(rule).isNotNegative();
        String face = css.substring(rule, css.indexOf('}', rule));
        assertThat(face).contains("format('" + format + "')", ";base64,");
        int start = face.indexOf(";base64,") + ";base64,".length();
        return Base64.getDecoder().decode(face.substring(start, face.indexOf(')', start)));
    }

    private byte[] dynamicTrueTypeProgram(NodeModel root, FontFixture inter) throws Exception {
        JsonObject original = DynamicSvgDocumentTest.manifest(read(destination("original", "html")));
        JsonObject embedded = DynamicSvgDocumentTest.manifest(read(destination("embedded", "html")));
        assertThat(embedded.getAsJsonArray("fontFaces")).hasSize(2);
        assertThat(dynamicProgram(original, embedded, root.getChildAt(1), "opentype")).isEqualTo(inter.standalone());
        return dynamicProgram(original, embedded, root.getChildAt(0), "truetype");
    }

    private byte[] dynamicProgram(JsonObject original, JsonObject embedded, NodeModel label, String format) throws Exception {
        Element artwork = svgElement(exportedNode(embedded, label).get("artwork").getAsString());
        assertThatTextUsesTheSameLinesAndPositions(artwork, svgElement(exportedNode(original, label).get("artwork").getAsString()));
        String alias = inheritedFontFamily(textElement(artwork, label.getText()));
        assertThat(alias).startsWith("export-font-");
        JsonObject face = embedded.getAsJsonArray("fontFaces").asList().stream().map(element -> element.getAsJsonObject())
                .filter(record -> record.get("family").getAsString().equals(alias)).findFirst().get();
        assertThat(face.get("format").getAsString()).isEqualTo(format);
        return Base64.getDecoder().decode(face.get("data").getAsString());
    }

    @Test
    public void wrapsMixedFontHtmlUsingTheReplacementBeforeCapture() throws Exception {
        byte[] replacementBytes = DynamicSvgTestMap.gentiumBytes();
        byte[] inlineBytes = DynamicSvgTestMap.bundledFontBytes("listcontrols.ttf");
        Font replacement = registerTestFont(replacementBytes);
        Font inline = registerTestFont(inlineBytes);
        URI replacementUri = fontFile("gentium.ttf", replacementBytes);
        URI inlineUri = fontFile("listcontrols.ttf", inlineBytes);
        Font original = new Font(Font.SANS_SERIF, Font.PLAIN, 18);
        String html = "<html>alpha beta alpha <span style='font-family: Monospaced'>beta alpha beta</span>"
                + " <span style='font-family: " + inline.getFamily() + "'>1</span></html>";
        String referenceHtml = html.replace("Monospaced", replacement.getFamily());
        String details = "<html>beta <span style='font-family: " + inline.getFamily() + "'>2</span></html>";
        String note = "<html>alpha <span style='font-family: " + inline.getFamily() + "'>3</span></html>";
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            List<String> errors = new ArrayList<>();
            map.onEdt(() -> {
                try (MockedStatic<SvgExportFonts> factory = fontDiscovery(replacementUri, inlineUri);
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    NodeModel root = map.model.getRootNode();
                    for (IExportEngine exporter : exporters()) {
                        String extension = extension(exporter);
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                        when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(replacement.getFamily());
                        root.setUserObject(html);
                        map.attach();
                        map.configureLabel(root, original, 112);
                        map.detailsAndNotes(root, original.deriveFont(16f), details, original.deriveFont(14f), note);
                        MainView label = map.node(root).getMainView();
                        int originalHeight = label.getHeight();
                        String originalLabel = label.getText();
                        String originalNodeText = root.getText();
                        Path output = destination("replacement", extension);
                        exporter.export(Collections.singletonList(root), output.toFile());
                        assertThat(errors).isEmpty();
                        assertThat(label.getFont()).isSameAs(original);
                        assertThat(label.getText()).isEqualTo(originalLabel);
                        assertThat(root.getText()).isEqualTo(originalNodeText);
                        assertThat(label.getHeight()).isEqualTo(originalHeight);

                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
                        root.setUserObject(referenceHtml);
                        map.attach();
                        map.configureLabel(root, replacement.deriveFont(18f), 112);
                        map.detailsAndNotes(root, replacement.deriveFont(16f), details, replacement.deriveFont(14f), note);
                        Path reference = destination("reference", extension);
                        exporter.export(Collections.singletonList(root), reference.toFile());
                        assertThat(errors).isEmpty();

                        Element actual = artwork(output, extension);
                        Element expected = artwork(reference, extension);
                        assertThatTextUsesTheSameLinesAndPositions(actual, expected);
                        if ("svg".equals(extension)) {
                            String css = elements(actual, "style").get(0).getTextContent();
                            Element labelRun = textElements(actual).stream()
                                    .filter(run -> run.getTextContent().contains("alpha")).findFirst().get();
                            byte[] subset = svgProgram(css, labelRun, "truetype");
                            assertThat(subset.length).isLessThan(replacementBytes.length);
                            TestFonts.assertSameGlyphs(replacementBytes, subset, "alpha beta");
                            TestFonts.assertSameGlyphs(inlineBytes, svgProgram(css, textElement(actual, "1"), "truetype"), "123");
                            assertDigitsOmitted(subset, "123");
                        }
                        assertThat(textElements(actual)).filteredOn(element -> "export-font-1".equals(element.getAttribute("font-family")))
                                .extracting(Element::getTextContent).containsExactlyInAnyOrder("1", "2", "3");
                        assertThat(textElements(actual)).filteredOn(element -> "export-font-0".equals(element.getAttribute("font-family")))
                                .extracting(Element::getTextContent).anySatisfy(run -> assertThat(run).contains("alpha"));
                        assertThat(actual.getAttribute("height")).isEqualTo(expected.getAttribute("height"));
                    }
                }
                return null;
            });
        }
    }

    private void assertDigitsOmitted(byte[] subset, String unusedDigits) throws Exception {
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(subset)).deriveFont(18f);
        GlyphVector digits = font.createGlyphVector(new FontRenderContext(null, true, true), unusedDigits);
        assertThat(digits.getOutline().getBounds2D().isEmpty()).isTrue();
    }

    @Test
    public void laysOutAttributeTablesWithTheExportFonts() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font replacement = registerTestFont(bytes);
        URI replacementFile = fontFile("gentium.ttf", bytes);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap(); DynamicSvgTestMap reference = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                NodeModel root = map.model.getRootNode();
                NodeModel referenceRoot = reference.model.getRootNode();
                JTable table = map.attributes(root, new Font(Font.SERIF, Font.PLAIN, 18), true,
                        new Attribute("alpha alpha alpha", "<html><font face='Monospaced'>beta beta beta</font></html>"));
                JTable referenceTable = reference.attributes(referenceRoot, replacement.deriveFont(18f), true,
                        new Attribute("alpha alpha alpha", "<html><font face='" + replacement.getFamily() + "'>beta beta beta</font></html>"));
                SvgExportText exportText = new SvgExportText(
                        new SvgExportFonts(Collections.singletonList(replacementFile), Collections.singletonList(replacement)),
                        replacement.getFamily());
                List<Integer> expected = new MapViewExportCapture(reference.view).capture(font -> font,
                        context -> columnWidths(referenceTable, TableColumn::getPreferredWidth));
                MapViewExportCapture capture = new MapViewExportCapture(map.view);
                List<Integer> interactive = capture.capture(exportText::resolve,
                        context -> columnWidths(table, TableColumn::getPreferredWidth));
                List<Integer> printed = capture.capturePrinting(exportText::resolve,
                        bounds -> columnWidths(table, TableColumn::getPreferredWidth));
                assertThat(interactive).isEqualTo(printed);
                for (int column = 0; column < table.getColumnCount(); column++)
                    assertThat(interactive.get(column).doubleValue()).isCloseTo(expected.get(column).doubleValue(), within(1.0));
                assertThat(interactive).isNotEqualTo(columnWidths(table, TableColumn::getPreferredWidth));

                when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(replacement.getFamily());
                List<String> errors = new ArrayList<>();
                try (MockedStatic<SvgExportFonts> fonts = fontDiscovery(replacementFile);
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    for (IExportEngine exporter : exporters()) {
                        String extension = extension(exporter);
                        Path output = destination("attributes", extension);
                        Controller.setCurrentController(map.controller);
                        try {
                            exporter.export(Collections.singletonList(root), output.toFile());
                        } finally {
                            Controller.setCurrentController(reference.controller);
                        }
                        assertThat(errors).isEmpty();
                        List<Element> text = textElements(artwork(output, extension));
                        assertThat(text).filteredOn(element -> "export-font-0".equals(element.getAttribute("font-family")))
                                .extracting(Element::getTextContent).containsExactly("alpha alpha alpha", "beta beta beta");
                    }
                }
                return null;
            });
        }
    }

    @Test
    public void usesTheReplacementInAttributeTablesCreatedDuringUnfolding() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font replacement = registerTestFont(bytes);
        URI replacementFile = fontFile("gentium.ttf", bytes);
        String html = "<html><font face='Monospaced'>beta beta beta</font></html>";
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                NodeModel root = map.model.getRootNode();
                NodeModel branch = map.add(root, "folded branch", true);
                NodeModel child = map.add(branch, "child", false);
                map.prepareAttributes(child, new Font(Font.SERIF, Font.PLAIN, 18), true, new Attribute("alpha", html));
                map.attach();
                map.placeNode(root, 0, 0, 480, 240);
                map.placeNode(branch, 10, 70, 280, 60);
                assertThat(map.view.getNodeView(child)).isNull();
                when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(replacement.getFamily());

                Path output = destination("folded-attributes", "html");
                List<String> errors = new ArrayList<>();
                try (MockedStatic<SvgExportFonts> fonts = fontDiscovery(replacementFile);
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    new ExportDynamicSvg().export(Collections.singletonList(root), output.toFile());
                }

                assertThat(errors).isEmpty();
                JsonObject manifest = DynamicSvgDocumentTest.manifest(read(output));
                assertThat(exportedNode(manifest, branch).get("collapsed").getAsBoolean()).isTrue();
                Element childArtwork = svgElement(exportedNode(manifest, child).get("artwork").getAsString());
                assertThat(textElements(childArtwork)).filteredOn(element -> "export-font-0".equals(element.getAttribute("font-family")))
                        .extracting(Element::getTextContent).contains("alpha", "beta beta beta");
                assertThat(map.node(branch).isFolded()).isTrue();
                assertThat(map.view.getNodeView(child)).isNull();
                assertThat(NodeAttributeTableModel.getModel(child).getAttribute(0).getValue()).isEqualTo(html);
                return null;
            });
        }
    }

    @Test
    public void restoresOriginalAttributeHtmlAfterExport() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font replacement = registerTestFont(bytes);
        URI replacementFile = fontFile("gentium.ttf", bytes);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap(); DynamicSvgTestMap otherView = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                NodeModel root = map.model.getRootNode();
                Font original = new Font(Font.SERIF, Font.PLAIN, 18);
                String html = "<html><font face='Monospaced'>beta beta beta</font></html>";
                JTable table = map.attributes(root, original, false, new Attribute("alpha", html));
                JTable otherTable = otherView.attributes(otherView.model.getRootNode(), original, false, new Attribute("alpha", html));
                TableCellRenderer shared = table.getCellRenderer(0, 1);
                Font originalTableFont = table.getFont();
                List<Integer> fixedWidths = columnWidths(table, TableColumn::getPreferredWidth);
                NodeAttributeTableModel attributes = NodeAttributeTableModel.getModel(root);
                Object savedWidth = attributes.getColumnWidth(1);
                SvgExportText exportText = new SvgExportText(
                        new SvgExportFonts(Collections.singletonList(replacementFile), Collections.singletonList(replacement)),
                        replacement.getFamily());
                MapViewExportCapture capture = new MapViewExportCapture(map.view);
                Supplier<Void> assertDuringCapture = () -> {
                    assertThat(table.getFont().getPSName()).isEqualTo(replacement.getPSName());
                    assertThat(table.getCellRenderer(0, 1)).isNotSameAs(shared);
                    assertThat(columnWidths(table, TableColumn::getPreferredWidth)).isEqualTo(fixedWidths);
                    assertThat(otherTable.getFont()).isEqualTo(originalTableFont);
                    assertThat(otherTable.getCellRenderer(0, 1)).isSameAs(shared);
                    return null;
                };

                capture.capture(exportText::resolve, context -> assertDuringCapture.get());
                assertThat(table.getCellRenderer(0, 1)).isSameAs(shared);
                assertThat(table.getFont()).isEqualTo(originalTableFont);
                assertThatThrownBy(() -> capture.capturePrinting(exportText::resolve, bounds -> {
                    assertDuringCapture.get();
                    throw new IllegalStateException("painting failed");
                })).isInstanceOf(IllegalStateException.class).hasMessage("painting failed");

                assertThat(table.getCellRenderer(0, 1)).isSameAs(shared);
                assertThat(table.getFont()).isEqualTo(originalTableFont);
                assertThat(columnWidths(table, TableColumn::getPreferredWidth)).isEqualTo(fixedWidths);
                assertThat(attributes.getAttribute(0).getValue()).isEqualTo(html);
                assertThat(attributes.getColumnWidth(1)).isSameAs(savedWidth);
                return null;
            });
        }
    }

    @Test
    public void measuresTagsWithTheExportFont() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font replacement = registerTestFont(bytes);
        URI replacementFile = fontFile("gentium.ttf", bytes);
        Font original = new Font(Font.MONOSPACED, Font.PLAIN, 18);
        Tag tag = new Tag("alpha beta alpha", Color.BLUE);
        for (TagLocation location : Arrays.asList(TagLocation.BESIDE_NODES, TagLocation.UNDER_NODES)) {
            try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
                map.onEdt(() -> {
                    NodeModel root = map.model.getRootNode();
                    List<String> errors = new ArrayList<>();
                    try (MockedStatic<SvgExportFonts> fonts = fontDiscovery(replacementFile);
                            MockedStatic<UITools> dialogs = errorMessages(errors)) {
                        for (IExportEngine exporter : exporters()) {
                            String extension = extension(exporter);
                            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                            when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(replacement.getFamily());
                            map.tags(root, location, original, tag);
                            Path output = destination("tag-" + location, extension);
                            exporter.export(Collections.singletonList(root), output.toFile());

                            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
                            map.tags(root, location, replacement.deriveFont(18f), tag);
                            Path reference = destination("reference-tag-" + location, extension);
                            exporter.export(Collections.singletonList(root), reference.toFile());

                            assertThat(errors).isEmpty();
                            Element actual = artwork(output, extension);
                            Element expected = artwork(reference, extension);
                            Element actualTag = textElement(actual, tag.getContent());
                            Element referenceTag = textElement(expected, tag.getContent());
                            assertThat(actualTag.getAttribute("font-family")).startsWith("export-font-");
                            assertThat(actualTag.getAttribute("x")).isEqualTo(referenceTag.getAttribute("x"));
                            assertThat(actualTag.getAttribute("y")).isEqualTo(referenceTag.getAttribute("y"));
                            assertThat(actual.getAttribute("width")).isEqualTo(expected.getAttribute("width"));
                            assertThat(actual.getAttribute("height")).isEqualTo(expected.getAttribute("height"));
                        }
                    }
                    return null;
                });
            }
        }
    }

    @Test
    public void measuresStaticSvgConnectorLabelsWithTheExportFont() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font replacement = registerTestFont(bytes);
        URI replacementFile = fontFile("gentium.ttf", bytes);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                NodeModel root = map.model.getRootNode();
                root.setUserObject("");
                NodeModel first = map.add(root, "alpha", false);
                NodeModel second = map.add(root, "lap", false);
                map.attach();
                map.configureLabel(first, replacement, 180);
                map.configureLabel(second, replacement, 180);
                map.placeNode(root, 0, 0, 780, 240);
                map.placeNode(first, 20, 80, 280, 60);
                map.placeNode(second, 410, 80, 280, 60);
                ConnectorModel connector = map.connect(first, second);
                Connectors.of(map.view).add(connector);
                when(map.links.hasNodeLinks(map.model, map.view)).thenCallRealMethod();
                when(map.links.getLinksFrom(any(), any())).thenCallRealMethod();
                when(map.links.getLinksTo(any(), any())).thenCallRealMethod();
                when(map.links.getMiddleLabel(connector)).thenReturn("beta beta");
                when(map.links.getLabelFontSize(connector)).thenReturn(18);
                when(map.links.getLabelFontFamily(connector)).thenReturn(Font.MONOSPACED);

                ConnectorView initial = new ConnectorView(connector, map.node(first), map.node(second), map.view.getBackground(), true);
                Graphics2D paint = new BufferedImage(800, 250, BufferedImage.TYPE_INT_ARGB).createGraphics();
                try {
                    initial.paint(paint);
                    map.view.print(paint);
                    map.view.endPrinting();
                } finally {
                    paint.dispose();
                }
                PathIterator path = initial.getExportGeometry().path.getPathIterator(null);
                double[] start = new double[6], curve = new double[6];
                assertThat(path.currentSegment(start)).isEqualTo(PathIterator.SEG_MOVETO);
                path.next();
                assertThat(path.currentSegment(curve)).isEqualTo(PathIterator.SEG_CUBICTO);
                Point midpoint = new Point((int) Math.round((start[0] + 3 * curve[0] + 3 * curve[2] + curve[4]) / 8),
                        (int) Math.round((start[1] + 3 * curve[1] + 3 * curve[3] + curve[5]) / 8));
                Object connectorViewBeforeExport = map.view.detectView(midpoint);
                assertThat(connectorViewBeforeExport).isInstanceOf(ConnectorView.class);

                when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(replacement.getFamily());
                Path staticSvg = destination("labeled-connector", "svg");
                Path dynamicSvg = destination("labeled-connector", "html");
                List<String> errors = new ArrayList<>();
                try (MockedStatic<SvgExportFonts> fonts = fontDiscovery(replacementFile);
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    new ExportSvg().export(Collections.singletonList(root), staticSvg.toFile());
                    assertThat(map.view.detectView(midpoint)).isSameAs(connectorViewBeforeExport);
                    new ExportDynamicSvg().export(Collections.singletonList(root), dynamicSvg.toFile());
                }
                assertThat(errors).isEmpty();
                assertThat(read(dynamicSvg)).doesNotContain("beta beta");
                assertThat(DynamicSvgDocumentTest.manifest(read(dynamicSvg)).getAsJsonArray("links")).hasSize(1);

                when(map.links.getLabelFontFamily(connector)).thenReturn(replacement.getFamily());
                when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
                Path reference = destination("reference-connector", "svg");
                try (MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    new ExportSvg().export(Collections.singletonList(root), reference.toFile());
                }
                assertThat(errors).isEmpty();
                Element svg = artwork(staticSvg, "svg");
                String css = elements(svg, "style").get(0).getTextContent();
                assertThat(css.split("@font-face", -1)).hasSize(2);
                Element actualLabel = textElement(svg, "beta beta");
                assertTextUsesFontFamily(textElements(svg), "alpha", inheritedFontFamily(actualLabel));
                assertTextUsesFontFamily(textElements(svg), "lap", inheritedFontFamily(actualLabel));
                byte[] subset = svgProgram(css, actualLabel, "truetype");
                assertThat(subset.length).isLessThan(bytes.length);
                TestFonts.assertSameGlyphs(bytes, subset, "alpha lap beta");
                Element referenceLabel = textElement(artwork(reference, "svg"), "beta beta");
                assertThat(actualLabel.getAttribute("font-family")).startsWith("export-font-");
                assertThat(Double.parseDouble(actualLabel.getAttribute("x")))
                        .isCloseTo(Double.parseDouble(referenceLabel.getAttribute("x")), within(1.0));
                assertThat(actualLabel.getAttribute("y")).isEqualTo(referenceLabel.getAttribute("y"));
                return null;
            });
        }
    }

    @Test
    public void preservesPositionedGlyphsFromRightToLeftHtml() throws Exception {
        byte[] bytes = DynamicSvgTestMap.bundledFontBytes("listcontrols.ttf");
        Font font = registerTestFont(bytes).deriveFont(22f);
        URI fontFile = fontFile("listcontrols.ttf", bytes);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                NodeModel root = map.model.getRootNode();
                root.setUserObject("<html><span style='font-family: " + font.getFamily() + "'>\u202e1234\u202c</span></html>");
                map.attach();
                map.configureLabel(root, font, 112);
                SvgExportFonts catalog = new SvgExportFonts(Collections.singletonList(fontFile), Collections.singletonList(font));
                assertThat(catalog.findOriginal(font)).isNotNull();
                List<String> errors = new ArrayList<>();
                try (MockedStatic<SvgExportFonts> fonts = fontDiscovery(fontFile);
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    for (IExportEngine exporter : exporters()) {
                        String extension = extension(exporter);
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                        Path output = destination("positioned-glyphs", extension);
                        exporter.export(Collections.singletonList(root), output.toFile());

                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
                        Path reference = destination("reference-positioned-glyphs", extension);
                        exporter.export(Collections.singletonList(root), reference.toFile());

                        assertThat(errors).isEmpty();
                        Element actual = artwork(output, extension);
                        Element expected = artwork(reference, extension);
                        assertThat(textElements(actual)).isEmpty();
                        List<Element> uses = elements(actual, "use");
                        assertThat(uses).hasSizeGreaterThanOrEqualTo(4);
                        Map<String, String> glyphs = glyphDefinitions(output, extension, actual);
                        Path2D outline = new Path2D.Double();
                        for (Element use : uses) {
                            Shape glyph = parsePath(glyphs.get(use.getAttribute("xlink:href")));
                            AffineTransform placement = AffineTransform.getTranslateInstance(
                                    Double.parseDouble(use.getAttribute("x")), Double.parseDouble(use.getAttribute("y")));
                            outline.append(placement.createTransformedShape(glyph), false);
                        }
                        int[] actualPixels = outlinePixels(outline);
                        assertThat(Arrays.stream(actualPixels).anyMatch(pixel -> pixel != 0)).isTrue();
                        assertThat(textElements(expected)).isEmpty();
                        // The node frame and the canvas clip extend to x=0; the label text is inset.
                        MainView label = map.node(root).getMainView();
                        Rectangle labelInterior = new Rectangle(1, 0, label.getWidth() - 2, label.getHeight());
                        Path2D legacyOutline = new Path2D.Double();
                        for (Element path : elements(expected, "path")) {
                            Shape legacyPath = parsePath(path.getAttribute("d"));
                            if (labelInterior.contains(legacyPath.getBounds2D()))
                                legacyOutline.append(legacyPath, false);
                        }
                        assertThat(Arrays.equals(outlinePixels(legacyOutline), actualPixels))
                                .as("positioned outlines in %s", extension).isTrue();
                    }
                }
                return null;
            });
        }
    }

    private Map<String, String> glyphDefinitions(Path output, String extension, Element artwork) throws Exception {
        Map<String, String> definitions = new LinkedHashMap<>();
        if (extension.equals("html")) {
            com.google.gson.JsonArray paths = DynamicSvgDocumentTest.manifest(read(output)).getAsJsonArray("glyphPaths");
            for (int index = 0; index < paths.size(); index++)
                definitions.put("#" + SvgGlyphPaths.id(index), paths.get(index).getAsJsonObject().get("d").getAsString());
        } else {
            for (Element path : elements(artwork, "path"))
                if (path.getAttribute("id").startsWith("export-glyph-"))
                    definitions.put("#" + path.getAttribute("id"), path.getAttribute("d"));
        }
        return definitions;
    }

    private Shape parsePath(String data) throws Exception {
        return AWTPathProducer.createShape(new StringReader(data), Path2D.WIND_NON_ZERO);
    }

    private int[] outlinePixels(Shape outline) {
        BufferedImage image = new BufferedImage(160, 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D paint = image.createGraphics();
        try {
            paint.fill(outline);
        } finally {
            paint.dispose();
        }
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private Element textElement(Element artwork, String content) {
        return textElements(artwork).stream().filter(element -> element.getTextContent().equals(content)).findFirst()
                .orElseThrow(() -> new AssertionError("Artwork does not contain text: " + content));
    }

    private List<Integer> columnWidths(JTable table, Function<TableColumn, Integer> width) {
        return Collections.list(table.getColumnModel().getColumns()).stream().map(width).collect(Collectors.toList());
    }

    @Test
    public void restoresOriginalFontsAndLayoutAfterExport() throws Exception {
        byte[] replacementBytes = DynamicSvgTestMap.gentiumBytes();
        byte[] originalBytes = DynamicSvgTestMap.bundledFontBytes("listcontrols.ttf");
        Font replacement = registerTestFont(replacementBytes);
        Font original = registerTestFont(originalBytes).deriveFont(18f);
        URI replacementFile = fontFile("gentium.ttf", replacementBytes);
        URI originalFile = fontFile("listcontrols.ttf", originalBytes);
        String html = "<html>1 <span style='font-family: Monospaced; font-size: 20pt'>"
                + "llll llll llll llll llll llll llll llll</span> 2</html>";
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                NodeModel root = map.model.getRootNode();
                root.setUserObject(html);
                map.attach();
                map.view.setZoom(1.5f);
                NodeView rootView = map.node(root);
                MainView label = rootView.getMainView();
                List<Float> widthsDuringExport = new ArrayList<>();
                IllegalStateException paintFailure = new IllegalStateException("paint failed");
                boolean[] fail = {false};
                map.icon(root, new Icon() {
                    @Override public int getIconWidth() { return 12; }
                    @Override public int getIconHeight() { return 12; }
                    @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
                        assertThat(label.getFont().getPSName()).isEqualTo(original.getPSName());
                        widthsDuringExport.add(preferredHtmlWidth(label));
                        if (fail[0])
                            throw paintFailure;
                    }
                });
                map.configureLabel(root, original, Integer.MAX_VALUE);
                Dimension originalSize = label.getPreferredSize();
                Rectangle originalBounds = label.getBounds();
                float originalHtmlWidth = preferredHtmlWidth(label);
                String originalText = root.getText();
                map.model.setSaved(false);
                int changes = map.model.getNumberOfChangesSinceLastSave();
                IUndoHandler undo = mock(IUndoHandler.class);
                map.model.addExtension(IUndoHandler.class, undo);
                when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
                when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn(replacement.getFamily());

                List<String> errors = new ArrayList<>();
                BiConsumer<String, Exception> onFailure = (message, cause) -> {
                    assertThat(cause).isSameAs(paintFailure);
                    errors.add(message);
                };
                try (MockedStatic<SvgExportFonts> fonts = fontDiscovery(replacementFile, originalFile)) {
                    for (IExportEngine exporter : exporters(onFailure)) {
                        Path output = destination("restored", extension(exporter));
                        Path failedOutput = destination("paint-failure", extension(exporter));
                        for (Path destination : Arrays.asList(output, failedOutput)) {
                            fail[0] = destination.equals(failedOutput);
                            errors.clear();
                            widthsDuringExport.clear();

                            exporter.export(Collections.singletonList(root), destination.toFile());

                            assertThat(widthsDuringExport).as("preferred HTML widths during %s", extension(exporter))
                                    .isNotEmpty().doesNotContain(originalHtmlWidth);
                            if (fail[0]) {
                                assertThat(errors).singleElement().asString().contains("paint failed");
                                assertThat(destination).doesNotExist();
                            } else {
                                assertThat(errors).isEmpty();
                                assertThat(destination).exists();
                            }
                            assertThat(map.view.getRoot()).isSameAs(rootView);
                            assertThat(map.view.getZoom()).isEqualTo(1.5f);
                            assertThat(rootView.getMainView()).isSameAs(label);
                            assertThat(label.getFont()).isSameAs(original);
                            assertThat(label.getPreferredSize()).isEqualTo(originalSize);
                            assertThat(label.getBounds()).isEqualTo(originalBounds);
                            assertThat(preferredHtmlWidth(label)).isEqualTo(originalHtmlWidth);
                            assertThat(label.getText()).isEqualTo(originalText);
                            assertThat(root.getText()).isEqualTo(originalText);
                            assertThat(map.model.getNumberOfChangesSinceLastSave()).isEqualTo(changes);
                            verifyNoInteractions(undo);
                        }
                    }
                }
                return null;
            });
        }
    }

    @Test
    public void leavesDestinationUnchangedWhenTheReplacementIsUnavailable() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.EMBED_FONTS.name());
            when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn("Unavailable Family");
            List<String> errors = new ArrayList<>();
            map.onEdt(() -> {
                BiConsumer<String, Exception> onFailure = (message, cause) -> {
                    assertThat(cause).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Unavailable Family");
                    errors.add(message);
                };
                try (MockedStatic<SvgExportFonts> factory = fontDiscovery()) {
                    for (IExportEngine exporter : exporters(onFailure)) {
                        Path existing = destination("existing", extension(exporter));
                        Path missing = destination("missing", extension(exporter));
                        Files.write(existing, new byte[]{1, 2, 3});
                        List<NodeModel> branch = Collections.singletonList(map.model.getRootNode());

                        exporter.export(branch, existing.toFile());
                        exporter.export(branch, missing.toFile());

                        assertThat(Files.readAllBytes(existing)).containsExactly(1, 2, 3);
                        assertThat(Files.exists(missing)).isFalse();
                    }
                }
                return null;
            });
            assertThat(errors).hasSize(4).allSatisfy(error -> assertThat(error).contains("Unavailable Family", "Change or clear", "Preferences"));
            verify(map.resources, never()).setProperty(SvgExportText.REPLACEMENT_FONT, "");
        }
    }

    @Test
    public void exportsVisibleGlyphsWithoutOutlinesAsEmbeddedImages() throws Exception {
        Font font = TestFonts.gentium(32f);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            map.onEdt(() -> {
                List<BufferedImage> glyphPaintings = addPathlessGlyphIcon(map, font);
                NodeModel root = map.model.getRootNode();
                List<String> errors = new ArrayList<>();
                try (MockedStatic<SvgExportFonts> factory = fontDiscovery();
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    for (SvgTextOutput mode : Arrays.asList(SvgTextOutput.EMBED_FONTS, SvgTextOutput.CONVERT_TEXT_TO_SHAPES)) {
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(mode.name());
                        for (IExportEngine exporter : exporters()) {
                            String extension = extension(exporter);
                            Path output = destination("glyph", extension);
                            glyphPaintings.clear();

                            exporter.export(Collections.singletonList(root), output.toFile());

                            assertThat(errors).as("%s export to %s", mode, extension).isEmpty();
                            Element artwork = artwork(output, extension);
                            assertThat(elements(artwork, "use")).isNotEmpty();
                            assertThat(glyphPaintings).singleElement().satisfies(reference ->
                                    assertThat(elements(artwork, "image")).singleElement().satisfies(image ->
                                            ExportVectorGraphicTest.assertEmbeddedGlyphMatchesPainting(image, reference)));
                        }
                    }
                }
                return null;
            });
        }
    }

    @Test
    public void leavesDestinationUnchangedWhenAGlyphImageCannotBeEncoded() throws Exception {
        Font font = TestFonts.gentium(32f);
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            List<String> errors = new ArrayList<>();
            AtomicInteger encodingAttempts = new AtomicInteger();
            map.onEdt(() -> {
                addPathlessGlyphIcon(map, font);
                NodeModel root = map.model.getRootNode();
                BiConsumer<String, Exception> onFailure = (message, cause) -> {
                    assertThat(cause).isInstanceOf(IllegalStateException.class)
                            .hasCauseInstanceOf(SVGGraphics2DRuntimeException.class);
                    errors.add(message);
                };
                try (MockedStatic<SvgExportFonts> factory = fontDiscovery();
                        MockedStatic<SVGGeneratorContext> contexts = mockStatic(SVGGeneratorContext.class,
                                CALLS_REAL_METHODS)) {
                    contexts.when(() -> SVGGeneratorContext.createDefault(any(Document.class))).thenAnswer(call -> {
                        SVGGeneratorContext context = (SVGGeneratorContext) call.callRealMethod();
                        context.setImageHandler(new ImageHandlerBase64Encoder() {
                            @Override
                            public void encodeImage(RenderedImage image, OutputStream output) throws SVGGraphics2DIOException {
                                encodingAttempts.incrementAndGet();
                                throw new SVGGraphics2DIOException("PNG encoding failed");
                            }
                        });
                        return context;
                    });
                    for (SvgTextOutput mode : Arrays.asList(SvgTextOutput.EMBED_FONTS, SvgTextOutput.CONVERT_TEXT_TO_SHAPES)) {
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(mode.name());
                        for (IExportEngine exporter : exporters(onFailure)) {
                            Path existing = destination("existing", extension(exporter));
                            Path missing = destination("missing", extension(exporter));
                            Files.write(existing, new byte[]{1, 2, 3});

                            exporter.export(Collections.singletonList(root), existing.toFile());
                            exporter.export(Collections.singletonList(root), missing.toFile());

                            assertThat(Files.readAllBytes(existing)).containsExactly(1, 2, 3);
                            assertThat(Files.exists(missing)).isFalse();
                        }
                    }
                }
                return null;
            });
            assertThat(encodingAttempts.get()).isEqualTo(8);
            assertThat(errors).hasSize(8).allSatisfy(error -> assertThat(error).contains(font.getFontName(), "without an outline"));
        }
    }

    private List<BufferedImage> addPathlessGlyphIcon(DynamicSvgTestMap map, Font font) {
        NodeModel root = map.model.getRootNode();
        map.placeNode(root, 0, 0, 280, 90);
        map.node(root).getContent().setSize(280, 90);
        map.node(root).getMainView().setSize(280, 90);
        List<BufferedImage> glyphPaintings = new ArrayList<>();
        map.icon(root, new Icon() {
            @Override public int getIconWidth() { return 45; }
            @Override public int getIconHeight() { return 45; }
            @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
                Graphics2D paint = (Graphics2D) graphics;
                GlyphVector positionedGlyph = font.createGlyphVector(paint.getFontRenderContext(), "a");
                glyphPaintings.add(ExportVectorGraphicTest.paintGlyph(paint, positionedGlyph, x, y + 34, 280, 90));
                paint.drawGlyphVector(TestFonts.withoutOutline(positionedGlyph), x, y + 34);
            }
        });
        return glyphPaintings;
    }

    @Test
    public void exportsOriginalTextAsShapesWithoutDiscoveringFonts() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font font = registerTestFont(bytes).deriveFont(18f);
        URI file = fontFile("gentium.ttf", bytes);
        assertThat(new SvgExportFonts(Collections.singletonList(file), Collections.singletonList(font)).findOriginal(font)).isNotNull();
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            NodeModel root = map.model.getRootNode();
            root.setUserObject("<html>alpha beta alpha <span style='font-family: Monospaced'>alpha beta alpha</span></html>");
            List<String> errors = new ArrayList<>();
            map.onEdt(() -> {
                map.attach();
                map.configureLabel(root, font, 105);
                map.view.setZoom(1.5f);
                MainView label = map.node(root).getMainView();
                try (MockedStatic<SvgExportFonts> fonts = mockStatic(SvgExportFonts.class);
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn("Unavailable Family");
                    for (IExportEngine exporter : exporters()) {
                        String extension = extension(exporter);
                        List<NodeModel> branches = Collections.singletonList(root);
                        Path reference = destination("original", extension);
                        Path output = destination("shapes", extension);
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
                        exporter.export(branches, reference.toFile());
                        Rectangle originalBounds = label.getBounds();
                        Font originalFont = label.getFont();
                        float originalPreferredWidth = preferredHtmlWidth(label);
                        when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.CONVERT_TEXT_TO_SHAPES.name());

                        exporter.export(branches, output.toFile());

                        assertThat(errors).as("shape export to %s", extension).isEmpty();
                        Element expected = artwork(reference, extension);
                        Element actual = artwork(output, extension);
                        assertThat(textElements(actual)).isEmpty();
                        assertThat(read(output)).doesNotContain("@font-face", "export-font-0");
                        assertThat(actual.getAttribute("width")).isEqualTo(expected.getAttribute("width"));
                        assertThat(actual.getAttribute("height")).isEqualTo(expected.getAttribute("height"));
                        List<Element> text = textElements(expected);
                        List<Element> uses = elements(actual, "use");
                        assertThat(uses).hasSizeGreaterThan(text.size());
                        List<String> baselines = text.stream().map(element -> element.getAttribute("y"))
                                .distinct().collect(Collectors.toList());
                        assertThat(baselines).hasSizeGreaterThan(1);
                        assertThat(uses.stream().map(element -> element.getAttribute("y")).distinct().collect(Collectors.toList()))
                                .containsExactlyElementsOf(baselines);
                        assertThat(uses.get(0).getAttribute("x")).isEqualTo(text.get(0).getAttribute("x"));
                        assertThat(label.getBounds()).isEqualTo(originalBounds);
                        assertThat(label.getFont()).isSameAs(originalFont);
                        assertThat(preferredHtmlWidth(label)).isEqualTo(originalPreferredWidth);
                        assertThat(map.view.getZoom()).isEqualTo(1.5f);
                    }
                    fonts.verifyNoInteractions();
                }
                return null;
            });
        }
    }

    @Test
    public void keepsExistingExportsWhenFontEmbeddingIsDisabled() throws Exception {
        try (DynamicSvgTestMap map = new DynamicSvgTestMap()) {
            when(map.resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.USE_INSTALLED_FONTS.name());
            when(map.resources.getProperty(SvgExportText.REPLACEMENT_FONT, "")).thenReturn("Unavailable Family");
            NodeModel model = map.model.getRootNode();
            model.setUserObject("<html><span style='font-family: Serif'>serif text</span> "
                    + "<span style='font-family: SansSerif'>sans text</span> "
                    + "<span style='font-family: Monospaced'>mono text</span></html>");
            map.placeNode(model, 0, 0, 280, 60);
            List<String> errors = new ArrayList<>();
            map.onEdt(() -> {
                map.attach();
                map.configureLabel(model, new Font(Font.SANS_SERIF, Font.PLAIN, 14), 280);
                try (MockedStatic<SvgExportFonts> files = mockStatic(SvgExportFonts.class);
                        MockedStatic<UITools> dialogs = errorMessages(errors)) {
                    for (IExportEngine exporter : exporters()) {
                        String extension = extension(exporter);
                        Path output = destination("disabled", extension);

                        exporter.export(Collections.singletonList(map.model.getRootNode()), output.toFile());

                        assertThat(errors).isEmpty();
                        Element root = artwork(output, extension);
                        List<Element> text = textElements(root);
                        assertTextUsesFontFamily(text, "serif text", "serif");
                        assertTextUsesFontFamily(text, "sans text", "sans-serif");
                        assertTextUsesFontFamily(text, "mono text", "monospace");
                        assertThat(read(output)).doesNotContain("export-font-0", "export-glyph-0", "@font-face");
                    }
                    files.verifyNoInteractions();
                }
                return null;
            });
        }
    }

    static MockedStatic<SvgExportFonts> fontDiscovery(URI... files) throws Exception {
        List<Font> availableFonts = new ArrayList<>();
        for (URI file : files)
            availableFonts.add(loadFont(Paths.get(file)));
        return fontDiscovery(Arrays.asList(files), availableFonts);
    }

    private static MockedStatic<SvgExportFonts> fontDiscovery(List<URI> files, List<Font> availableFonts) {
        return mockStatic(SvgExportFonts.class, call -> {
            if (call.getMethod().getName().equals("discover"))
                return new SvgExportFonts(files, availableFonts);
            return call.callRealMethod();
        });
    }

    static MockedStatic<UITools> errorMessages(List<String> errors) {
        return mockStatic(UITools.class, call -> {
            if (call.getMethod().getName().equals("errorMessage")) {
                errors.add(String.valueOf(call.getArguments()[0]));
                return null;
            }
            return call.callRealMethod();
        });
    }

    private Font registerTestFont(byte[] bytes) throws Exception {
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes));
        GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font);
        Font named = new Font(font.getFamily(), Font.PLAIN, 12);
        assertThat(named.getPSName()).isEqualTo(font.getPSName());
        return named;
    }

    private URI fontFile(String name, byte[] bytes) throws Exception {
        return Files.write(temporary.newFile(name).toPath(), bytes).toUri();
    }

    private List<IExportEngine> exporters() {
        return Arrays.asList(new ExportSvg(), new ExportDynamicSvg());
    }

    private List<IExportEngine> exporters(BiConsumer<String, Exception> onFailure) {
        return Arrays.asList(new ExportSvg(onFailure), new ExportDynamicSvg(onFailure, cause -> {
            throw new AssertionError(cause);
        }));
    }

    private String extension(IExportEngine exporter) {
        return exporter instanceof ExportSvg ? "svg" : "html";
    }

    private Path destination(String name, String extension) {
        return temporary.getRoot().toPath().resolve(name + "." + extension);
    }

    private float preferredHtmlWidth(MainView label) {
        return ((ScaledHTML.Renderer) label.getClientProperty(BasicHTML.propertyKey)).getPreferredWidth();
    }

    private JsonObject exportedNode(JsonObject manifest, NodeModel model) {
        return manifest.getAsJsonArray("nodes").asList().stream().map(element -> element.getAsJsonObject())
                .filter(node -> node.get("id").getAsString().equals(model.getID())).findFirst().get();
    }

    private Element artwork(Path file, String extension) throws Exception {
        String markup = read(file);
        if (extension.equals("html")) {
            JsonObject manifest = DynamicSvgDocumentTest.manifest(markup);
            markup = manifest.getAsJsonArray("nodes").get(0).getAsJsonObject().get("artwork").getAsString();
        }
        return svgElement(markup);
    }

    private Element svgElement(String markup) throws Exception {
        DocumentBuilder parser = DocumentBuilderFactory.newInstance().newDocumentBuilder();
        parser.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
        return parser.parse(new InputSource(new StringReader(markup))).getDocumentElement();
    }

    private void assertThatTextUsesTheSameLinesAndPositions(Element actual, Element expected) {
        List<Element> text = textElements(actual);
        List<Element> reference = textElements(expected);
        assertThat(text).extracting(Element::getTextContent)
                .containsExactlyElementsOf(reference.stream().map(Element::getTextContent).collect(Collectors.toList()));
        for (int index = 0; index < text.size(); index++) {
            Element run = text.get(index);
            Element referenceRun = reference.get(index);
            assertThat(run.getAttribute("y")).isEqualTo(referenceRun.getAttribute("y"));
            // The font loaded from bytes can round advances differently from Swing's named font.
            assertThat(Double.parseDouble(run.getAttribute("x")))
                    .isCloseTo(Double.parseDouble(referenceRun.getAttribute("x")), within(1.0));
        }
    }

    private void assertTextUsesFontFamily(List<Element> text, String value, String family) {
        assertThat(text).filteredOn(element -> element.getTextContent().equals(value)).singleElement()
                .satisfies(element -> assertThat(inheritedFontFamily(element)).as("font family of %s", value).isEqualTo(family));
    }

    private String inheritedFontFamily(Element element) {
        for (Node node = element; node instanceof Element; node = node.getParentNode()) {
            Element ancestor = (Element) node;
            String attribute = ancestor.getAttribute("font-family");
            for (String declaration : ancestor.getAttribute("style").split(";")) {
                String[] property = declaration.split(":", 2);
                if (property.length == 2 && property[0].trim().equals("font-family"))
                    return property[1].trim();
            }
            if (!attribute.isEmpty())
                return attribute;
        }
        return "";
    }

    private List<Element> textElements(Element root) {
        return elements(root, "text");
    }

    private List<Element> elements(Element root, String tag) {
        NodeList nodes = root.getElementsByTagName(tag);
        List<Element> result = new ArrayList<>();
        for (int index = 0; index < nodes.getLength(); index++)
            result.add((Element) nodes.item(index));
        return result;
    }

    private String read(Path file) throws Exception {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
