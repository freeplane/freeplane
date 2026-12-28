package org.freeplane.plugin.svg;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.Assume.assumeTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.awt.font.TextHitInfo;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.text.AttributedString;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import javax.imageio.ImageIO;

import org.apache.batik.parser.AWTPathProducer;
import org.apache.batik.parser.AWTTransformProducer;
import org.apache.batik.svggen.SVGGraphics2D;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.image.PNGTranscoder;
import org.freeplane.core.awt.GraphicsHints;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.view.swing.map.DynamicSvgTestMap;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ExportVectorGraphicTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();

    private Controller previousController;
    private ResourceController resources;

    @Before
    public void installResources() {
        previousController = Controller.getCurrentController();
        Controller controller = mock(Controller.class);
        resources = mock(ResourceController.class);
        when(controller.getResourceController()).thenReturn(resources);
        when(resources.getProperty(anyString())).thenReturn("");
        Controller.setCurrentController(controller);
    }

    @After
    public void restoreController() {
        Controller.setCurrentController(previousController);
    }

    @Test
    public void retainsExistingVectorTextAndShapeBehavior() throws Exception {
        ExportVectorGraphic exporter = new ExportVectorGraphic() {
            public void export(List<NodeModel> nodes, File destination) { }
        };
        SVGGraphics2D graphics = exporter.createSVGGraphics2D(new Dimension(240, 120), null);
        assertThat(graphics.getGeneratorContext().getPrecision()).isEqualTo(12);
        assertThat(graphics.getGeneratorContext().getExtensionHandler()).isInstanceOf(GradientExtensionHandler.class);
        assertThat(graphics.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING))
                .isSameAs(RenderingHints.VALUE_TEXT_ANTIALIAS_DEFAULT);
        assertThat(graphics.getRenderingHint(RenderingHints.KEY_ANTIALIASING))
                .isSameAs(RenderingHints.VALUE_ANTIALIAS_DEFAULT);
        graphics.drawString("normal text", 10f, 20f);
        graphics.setRenderingHint(GraphicsHints.FORCE_TEXT_TO_SHAPE, Boolean.TRUE);
        graphics.drawString("forced shapes", 10f, 40f);
        graphics.setRenderingHint(GraphicsHints.FORCE_TEXT_TO_SHAPE, Boolean.FALSE);
        AttributedString attributed = new AttributedString("attributed text");
        attributed.addAttribute(TextAttribute.FONT, new Font(Font.SERIF, Font.BOLD, 14));
        graphics.drawString(attributed.getIterator(), 10f, 60f);
        Graphics2D child = (Graphics2D) graphics.create();
        child.drawString("child text", 10f, 80f);
        child.dispose();
        graphics.setPaint(new GradientPaint(0, 0, Color.RED, 100, 100, Color.BLUE));
        graphics.fillRect(0, 90, 100, 20);

        String svg = svg(graphics);
        assertThat(svg).contains("normal text", "attributed text", "child text", "linearGradient", "<path")
                .doesNotContain("forced shapes");
        assertThat(new ExportSvg().createSVGGraphics2D(new Dimension(1, 1), null)
                .getGeneratorContext().isEmbeddedFontsOn()).isFalse();
        when(resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.CONVERT_TEXT_TO_SHAPES.name());
        assertThat(new ExportPdf().createSVGGraphics2D(new Dimension(1, 1), null)
                .getGeneratorContext().isEmbeddedFontsOn()).isFalse();
        when(resources.getBooleanProperty("org.freeplane.plugin.svg.export.pdf.convert_text_to_shapes")).thenReturn(true);
        assertThat(new ExportPdf().createSVGGraphics2D(new Dimension(1, 1), null)
                .getGeneratorContext().isEmbeddedFontsOn()).isFalse();
    }

    @Test
    public void convertsPlainAndAttributedTextToSharedGlyphPaths() throws Exception {
        when(resources.getProperty(SvgTextOutput.PROPERTY)).thenReturn(SvgTextOutput.CONVERT_TEXT_TO_SHAPES.name());
        SvgExportText export = SvgExportText.fromPreferences(resources);
        SVGGraphics2D graphics = new ExportSvg().createSVGGraphics2D(new Dimension(200, 140), export);
        Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 18);
        graphics.setFont(font);
        graphics.setColor(Color.BLUE);
        graphics.setClip(0, 0, 180, 130);
        TextLayout plainLayout = new TextLayout("AA ", font, graphics.getFontRenderContext());
        AttributedString attributed = new AttributedString("\u05D0\u05D1");
        attributed.addAttribute(TextAttribute.FONT, font);
        attributed.addAttribute(TextAttribute.FOREGROUND, Color.RED);
        attributed.addAttribute(TextAttribute.BACKGROUND, Color.YELLOW);
        Graphics2D child = (Graphics2D) graphics.create();
        child.setRenderingHint(GraphicsHints.FORCE_TEXT_TO_SHAPE, Boolean.TRUE);
        TextLayout attributedLayout = new TextLayout(attributed.getIterator(), child.getFontRenderContext());

        graphics.drawString("AA ", 12f, 32f);
        child.drawString(attributed.getIterator(), 17f, 65f);
        child.dispose();

        Element root = graphics.getRoot();
        export.addToSvg(root);
        NodeList uses = root.getElementsByTagName("use");
        assertThat(uses.getLength()).isEqualTo(4);
        assertThat(root.getElementsByTagName("text").getLength()).isZero();
        assertThat(root.getElementsByTagName("style").getLength()).isZero();
        assertThat(root.getElementsByTagName("image").getLength()).isZero();
        assertThat(export.glyphPaths.paths()).hasSize(3);
        Element first = (Element) uses.item(0);
        Element second = (Element) uses.item(1);
        assertThat(glyphReference(first)).isEqualTo("#export-glyph-0");
        assertThat(glyphReference(second)).isEqualTo(glyphReference(first));
        assertThat(isStyled(first, "fill", "blue")).isTrue();
        assertThat(isStyled(first, "clip-path", "url(#clipPath1)")).isTrue();
        assertThat(isStyled((Element) uses.item(2), "fill", "red")).isTrue();
        NodeList backgrounds = root.getElementsByTagName("rect");
        assertThat(isStyled((Element) backgrounds.item(backgrounds.getLength() - 1), "fill", "yellow")).isTrue();
        assertThatOutlineMatches(plainLayout.getOutline(AffineTransform.getTranslateInstance(12f, 32f)),
                capturedOutline(export, uses, 0, 2));
        assertThatOutlineMatches(attributedLayout.getOutline(AffineTransform.getTranslateInstance(17f, 65f)),
                capturedOutline(export, uses, 2, 4));
    }

    private Shape capturedOutline(SvgExportText export, NodeList uses, int from, int to) throws Exception {
        List<SvgGlyphPaths.Path> paths = export.glyphPaths.paths();
        Path2D outline = new Path2D.Double();
        for (int i = from; i < to; i++) {
            Element use = (Element) uses.item(i);
            int glyph = Integer.parseInt(glyphReference(use).substring("#export-glyph-".length()));
            Shape path = AWTPathProducer.createShape(new StringReader(paths.get(glyph).d), Path2D.WIND_NON_ZERO);
            AffineTransform placement = AffineTransform.getTranslateInstance(
                    Double.parseDouble(use.getAttribute("x")), Double.parseDouble(use.getAttribute("y")));
            outline.append(placement.createTransformedShape(path), false);
        }
        return outline;
    }

    private String glyphReference(Element use) {
        return use.getAttributeNS("http://www.w3.org/1999/xlink", "href");
    }

    private void assertThatOutlineMatches(Shape expected, Shape actual) {
        Rectangle2D bounds = expected.getBounds2D();
        Rectangle2D captured = actual.getBounds2D();
        assertThat(captured.getMinX()).isCloseTo(bounds.getMinX(), within(0.001));
        assertThat(captured.getMinY()).isCloseTo(bounds.getMinY(), within(0.001));
        assertThat(captured.getMaxX()).isCloseTo(bounds.getMaxX(), within(0.001));
        assertThat(captured.getMaxY()).isCloseTo(bounds.getMaxY(), within(0.001));
        for (double y = bounds.getMinY() + 0.25; y < bounds.getMaxY(); y += 0.5)
            for (double x = bounds.getMinX() + 0.25; x < bounds.getMaxX(); x += 0.5)
                assertThat(actual.contains(x, y)).as("outline at %s,%s", x, y).isEqualTo(expected.contains(x, y));
    }

    @Test
    public void capturesEmbeddedFontsAcrossChildGraphics() throws Exception {
        byte[] bytes = DynamicSvgTestMap.gentiumBytes();
        Font font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(bytes)).deriveFont(12f);
        SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(
                Files.write(temporary.newFile("gentium.ttf").toPath(), bytes).toUri()), Collections.singleton(font));
        SvgExportText export = new SvgExportText(fonts, "");
        SVGGraphics2D graphics = new ExportSvg().createSVGGraphics2D(new Dimension(300, 120), export);
        graphics.setFont(export.resolve(font));
        graphics.drawString("alpha", 3f, 15f);
        Graphics2D child = (Graphics2D) graphics.create();
        child.translate(2, 4);
        AttributedString attributed = new AttributedString("alphabeta");
        attributed.addAttribute(TextAttribute.FONT, export.resolve(font.deriveFont(15f)), 0, 5);
        attributed.addAttribute(TextAttribute.FONT, export.resolve(font.deriveFont(18f)), 5, 9);
        attributed.addAttribute(TextAttribute.FOREGROUND, Color.RED, 5, 9);

        child.drawString(attributed.getIterator(), 1f, 30f);
        child.dispose();

        Element root = graphics.getRoot();
        NodeList text = root.getElementsByTagName("text");
        assertThat(text.getLength()).isEqualTo(2);
        Element plain = (Element) text.item(0);
        assertThat(plain.getAttribute("font-family")).isEqualTo("export-font-0");
        assertThat(plain.getAttribute("x")).isEqualTo("3");
        assertThat(plain.getTextContent()).isEqualTo("alpha");
        Element multi = (Element) text.item(1);
        NodeList spans = multi.getElementsByTagName("tspan");
        assertThat(spans.getLength()).isEqualTo(2);
        assertThat(((Element) spans.item(0)).getAttribute("font-size")).isEqualTo("15");
        assertThat(((Element) spans.item(1)).getAttribute("font-size")).isEqualTo("18");
        assertThat(((Element) spans.item(1)).getAttribute("font-family")).isEqualTo("export-font-0");
        assertThat(((Element) spans.item(1)).getAttribute("fill")).isEqualTo("red");
        assertThat(export.fontFaces()).containsOnlyKeys("export-font-0");
    }

    @Test
    public void positionsSyntheticStylesFromTheWholeLine() throws Exception {
        FontFixture fixture = FontFixture.inter();
        Font font = fixture.font().deriveFont(24f);
        SvgExportText text = embeddedText(fixture);
        SVGGraphics2D uut = new ExportSvg().createSVGGraphics2D(new Dimension(320, 130), text);
        uut.setColor(new Color(10, 20, 30, 128));
        uut.translate(3, 7);
        uut.setClip(0, 0, 300, 120);
        uut.setFont(text.resolve(font.deriveFont(Font.BOLD)));
        uut.drawString("alpha", 8f, 30f);
        AttributedString line = new AttributedString("ab 18");
        line.addAttribute(TextAttribute.FONT, text.resolve(font.deriveFont(Font.BOLD | Font.ITALIC)), 0, 3);
        line.addAttribute(TextAttribute.FOREGROUND, Color.RED, 0, 3);
        line.addAttribute(TextAttribute.FONT, text.resolve(font), 3, 5);
        TextLayout layout = new TextLayout(line.getIterator(), uut.getFontRenderContext());

        uut.drawString(line.getIterator(), 8f, 75f);

        NodeList labels = uut.getRoot().getElementsByTagName("text");
        assertThat(labels.getLength()).isEqualTo(3);
        Element bold = (Element) labels.item(0);
        assertThat(bold.getAttribute("stroke")).isEqualTo("rgb(10,20,30)");
        assertThat(Float.parseFloat(bold.getAttribute("stroke-opacity"))).isCloseTo(128 / 255f, within(0.001f));
        assertThat(Float.parseFloat(bold.getAttribute("stroke-width"))).isCloseTo(24 / 35f, within(0.001f));
        assertThat(bold.getAttribute("stroke-linejoin")).isEqualTo("round");
        assertThat(isStyled(bold, "clip-path", "url(#clipPath1)")).isTrue();
        assertThat(isStyled(bold, "transform", "translate(3,7)")).isTrue();
        Element both = (Element) labels.item(1);
        assertThat(both.getAttribute("stroke")).isEqualTo("rgb(255,0,0)");
        AffineTransform shear = AWTTransformProducer.createAffineTransform(both.getAttribute("transform"));
        assertThat(shear.getShearX()).isCloseTo(-0.2125, within(0.001));
        assertThat(shear.transform(new Point2D.Float(8, 75), null).getX()).isCloseTo(8, within(0.001));
        String[] x = both.getAttribute("x").split(" ");
        assertThat(x).hasSize(3);
        for (int i = 0; i < x.length; i++)
            assertThat(Float.parseFloat(x[i])).isCloseTo(8 + layout.getCaretInfo(TextHitInfo.leading(i))[0], within(0.001f));
        Element plain = (Element) labels.item(2);
        assertThat(plain.getTextContent()).isEqualTo("18");
        assertThat(plain.getAttribute("stroke")).isIn("", "none");
        assertThat(plain.getAttribute("transform")).doesNotContain("matrix");
        assertThat(Float.parseFloat(plain.getAttribute("x"))).isCloseTo(
                8 + layout.getCaretInfo(TextHitInfo.leading(3))[0], within(0.001f));
        assertThat(text.fontFaces()).hasSize(1);
    }

    private SvgExportText embeddedText(FontFixture fixture) throws Exception {
        SvgExportFonts fonts = new SvgExportFonts(Collections.singleton(
                Files.write(temporary.newFolder().toPath().resolve("face.otf"), fixture.standalone()).toUri()),
                Collections.singleton(fixture.font()));
        return new SvgExportText(fonts, "");
    }

    @Test
    public void keepsDesignedItalicWithoutAnExtraShear() throws Exception {
        FontFixture fixture = FontFixture.italic();
        SvgExportText text = embeddedText(fixture);
        SVGGraphics2D uut = new ExportSvg().createSVGGraphics2D(new Dimension(200, 80), text);
        uut.setFont(text.resolve(fixture.font().deriveFont(Font.ITALIC, 24f)));

        uut.drawString("alpha", 8f, 42f);

        Element label = (Element) uut.getRoot().getElementsByTagName("text").item(0);
        assertThat(label.getAttribute("font-style")).isEqualTo("italic");
        assertThat(label.getAttribute("transform")).doesNotContain("matrix");
    }

    @Test
    public void outlinesUnsafeSyntheticRunsWithoutSplittingClusters() throws Exception {
        FontFixture fixture = FontFixture.inter();
        Font bold = fixture.font().deriveFont(Font.BOLD, 24f);
        for (String value : Arrays.asList("e\u0301", "office", "\u202e1234\u202c")) {
            SvgExportText text = embeddedText(fixture);
            SVGGraphics2D uut = new ExportSvg().createSVGGraphics2D(new Dimension(240, 80), text);
            Font requested = value.equals("office")
                    ? bold.deriveFont(Collections.singletonMap(TextAttribute.LIGATURES, TextAttribute.LIGATURES_ON)) : bold;
            uut.setFont(text.resolve(requested));
            TextLayout layout = new TextLayout(value, uut.getFont(), uut.getFontRenderContext());

            uut.drawString(value, 8f, 40f);

            Element root = uut.getRoot();
            assertThat(root.getElementsByTagName("text").getLength()).isZero();
            assertThat(text.fontFaces()).isEmpty();
            NodeList uses = root.getElementsByTagName("use");
            assertThatOutlineMatches(layout.getOutline(AffineTransform.getTranslateInstance(8, 40)),
                    capturedOutline(text, uses, 0, uses.getLength()));
        }
    }

    @Test
    public void keepsPlainTextSelectableNextToAnOutlinedCluster() throws Exception {
        FontFixture fixture = FontFixture.inter();
        Font font = fixture.font().deriveFont(24f);
        SvgExportText text = embeddedText(fixture);
        SVGGraphics2D uut = new ExportSvg().createSVGGraphics2D(new Dimension(240, 80), text);
        AttributedString line = new AttributedString("alphae\u0301");
        line.addAttribute(TextAttribute.FONT, text.resolve(font), 0, 5);
        line.addAttribute(TextAttribute.FONT, text.resolve(font.deriveFont(Font.BOLD)), 5, 7);

        uut.drawString(line.getIterator(), 8f, 40f);

        Element root = uut.getRoot();
        NodeList labels = root.getElementsByTagName("text");
        assertThat(labels.getLength()).isOne();
        assertThat(labels.item(0).getTextContent()).isEqualTo("alpha");
        assertThat(root.getElementsByTagName("use").getLength()).isPositive();
    }

    @Test
    public void keepsSyntheticBoldOutOfUnsupportedPaints() throws Exception {
        FontFixture fixture = FontFixture.inter();
        SvgExportText text = embeddedText(fixture);
        SVGGraphics2D uut = new ExportSvg().createSVGGraphics2D(new Dimension(240, 80), text);
        uut.setFont(text.resolve(fixture.font().deriveFont(Font.BOLD, 24f)));
        uut.setPaint(new GradientPaint(0, 0, Color.RED, 80, 0, Color.BLUE));

        uut.drawString("alpha", 8f, 40f);

        Element root = uut.getRoot();
        assertThat(root.getElementsByTagName("use").getLength()).isEqualTo(5);
        assertThat(text.fontFaces()).isEmpty();
    }

    @Test
    public void sharesGlyphPathsWithoutChangingPlacements() throws Exception {
        SvgExportText export = new SvgExportText(new SvgExportFonts(Collections.emptyList(), Collections.emptyList()), "");
        SVGGraphics2D graphics = new ExportSvg().createSVGGraphics2D(new Dimension(300, 120), export);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        graphics.setClip(0, 0, 100, 100);
        graphics.setColor(Color.BLUE);
        graphics.translate(3, 7);
        GlyphVector glyphs = graphics.getFont().createGlyphVector(graphics.getFontRenderContext(), "AA");
        glyphs.setGlyphPosition(1, new Point2D.Float(13f, 4f));

        graphics.drawGlyphVector(glyphs, 2f, 20f);

        Element root = graphics.getRoot();
        export.addToSvg(root);
        NodeList uses = root.getElementsByTagName("use");
        assertThat(uses.getLength()).isEqualTo(2);
        assertThat(export.glyphPaths.paths()).hasSize(1);
        Element first = (Element) uses.item(0);
        Element second = (Element) uses.item(1);
        assertThat(first.getAttribute("x")).isEqualTo("2");
        assertThat(first.getAttribute("y")).isEqualTo("20");
        assertThat(second.getAttribute("x")).isEqualTo("15");
        assertThat(second.getAttribute("y")).isEqualTo("24");
        assertThat(first.getAttributeNS("http://www.w3.org/1999/xlink", "href")).isEqualTo("#export-glyph-0");
        assertThat(second.getAttributeNS("http://www.w3.org/1999/xlink", "href")).isEqualTo("#export-glyph-0");
        assertThat(isStyled(first, "fill", "blue")).isTrue();
        assertThat(isStyled(first, "clip-path", "url(#clipPath1)")).isTrue();
        assertThat(isStyled(first, "transform", "translate(3,7)")).isTrue();
    }

    @Test
    public void keepsSpacesWithoutAddingPaths() {
        SvgExportText export = new SvgExportText(new SvgExportFonts(Collections.emptyList(), Collections.emptyList()), "");
        SVGGraphics2D graphics = new ExportSvg().createSVGGraphics2D(new Dimension(300, 120), export);
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        GlyphVector glyphs = graphics.getFont().createGlyphVector(graphics.getFontRenderContext(), " A");
        assertThat(glyphs.getGlyphOutline(0).getPathIterator(null).isDone()).isTrue();

        graphics.drawGlyphVector(glyphs, 0f, 30f);

        Element root = graphics.getRoot();
        NodeList uses = root.getElementsByTagName("use");
        assertThat(root.getElementsByTagName("image").getLength()).isZero();
        assertThat(uses.getLength()).isEqualTo(1);
        assertThat(Double.parseDouble(((Element) uses.item(0)).getAttribute("x")))
                .isCloseTo(glyphs.getGlyphPosition(1).getX(), within(1e-9));
    }

    @Test
    public void preservesVisibleGlyphsWithoutOutlinesAsImages() throws Exception {
        PathlessGlyph glyph = findPathlessGlyph();
        assumeTrue("BLOCKED: No Java font paints the test emoji without an outline on this runtime", glyph != null);
        SvgExportText export = new SvgExportText(new SvgExportFonts(Collections.emptyList(), Collections.emptyList()), "");
        int width = 160;
        int height = 120;
        SVGGraphics2D graphics = new ExportSvg().createSVGGraphics2D(new Dimension(width, height), export);
        graphics.translate(17.5, 9.25);
        graphics.scale(1.25, 1.25);
        graphics.setClip(0, 0, 26, 87);
        graphics.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
        graphics.setColor(Color.BLUE);
        GlyphVector positionedGlyph = glyph.glyphs(graphics);
        positionedGlyph.setGlyphPosition(0, new Point2D.Float(3.25f, 2.5f));

        graphics.drawGlyphVector(positionedGlyph, 10, 55);

        Element root = graphics.getRoot(graphics.getDOMFactory().getDocumentElement());
        NodeList images = root.getElementsByTagName("image");
        assertThat(images.getLength()).isEqualTo(1);
        assertThat(export.glyphPaths.paths()).isEmpty();
        BufferedImage nativeGlyph = paintGlyph(graphics, positionedGlyph, 10, 55, width, height);
        assertEmbeddedGlyphMatchesPainting((Element) images.item(0), nativeGlyph);

        BufferedImage reference = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D composite = reference.createGraphics();
        try {
            composite.setClip(graphics.getTransform().createTransformedShape(graphics.getClip()));
            composite.setComposite(graphics.getComposite());
            composite.drawImage(nativeGlyph, 0, 0, null);
        } finally {
            composite.dispose();
        }
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        new PNGTranscoder().transcode(new TranscoderInput(root.getOwnerDocument()), new TranscoderOutput(png));
        BufferedImage rendered = ImageIO.read(new ByteArrayInputStream(png.toByteArray()));
        // Applying opacity to an image can round premultiplied colors differently in Batik and Java2D.
        assertThat(maximumPixelDelta(pixels(reference), pixels(rendered))).isLessThanOrEqualTo(1);
    }

    static BufferedImage paintGlyph(Graphics2D source, GlyphVector glyphs, int x, int y, int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D paint = image.createGraphics();
        try {
            paint.setRenderingHints(source.getRenderingHints());
            paint.setTransform(source.getTransform());
            paint.setPaint(source.getPaint());
            paint.drawGlyphVector(glyphs, x, y);
            return image;
        } finally {
            paint.dispose();
        }
    }

    static void assertEmbeddedGlyphMatchesPainting(Element image, BufferedImage reference) throws Exception {
        BufferedImage png = embeddedPng(image);
        assertThat(png.getWidth()).isLessThanOrEqualTo(128);
        assertThat(png.getHeight()).isLessThanOrEqualTo(128);
        assertThat(Arrays.stream(pixels(png)).anyMatch(pixel -> (pixel >>> 24) != 0)).isTrue();

        Point2D origin = imageOrigin(image);
        BufferedImage reconstructed = new BufferedImage(reference.getWidth(), reference.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = reconstructed.createGraphics();
        try {
            graphics.setComposite(AlphaComposite.Src);
            graphics.drawImage(png, (int) origin.getX(), (int) origin.getY(), null);
        } finally {
            graphics.dispose();
        }
        assertThat(Arrays.equals(pixels(reconstructed), pixels(reference)))
                .as("decoded PNG pixels at their SVG positions match Java's uncomposited glyph").isTrue();
    }

    private static Point2D imageOrigin(Element element) {
        AffineTransform toCanvas = new AffineTransform();
        for (Node node = element; node instanceof Element; node = node.getParentNode()) {
            String transform = ((Element) node).getAttribute("transform");
            if (!transform.isEmpty())
                toCanvas.preConcatenate(AWTTransformProducer.createAffineTransform(transform));
        }
        toCanvas.translate(Double.parseDouble(element.getAttribute("x")), Double.parseDouble(element.getAttribute("y")));
        assertThat(toCanvas.getScaleX()).isCloseTo(1d, within(1e-5));
        assertThat(toCanvas.getScaleY()).isCloseTo(1d, within(1e-5));
        assertThat(toCanvas.getShearX()).isCloseTo(0d, within(1e-5));
        assertThat(toCanvas.getShearY()).isCloseTo(0d, within(1e-5));
        int x = (int) Math.round(toCanvas.getTranslateX());
        int y = (int) Math.round(toCanvas.getTranslateY());
        assertThat(toCanvas.getTranslateX()).isCloseTo(x, within(1e-5));
        assertThat(toCanvas.getTranslateY()).isCloseTo(y, within(1e-5));

        return new Point2D.Double(x, y);
    }

    private int maximumPixelDelta(int[] reference, int[] actual) {
        assertThat(actual.length).isEqualTo(reference.length);
        int delta = 0;
        for (int i = 0; i < reference.length; i++) {
            int expectedAlpha = reference[i] >>> 24;
            int actualAlpha = actual[i] >>> 24;
            delta = Math.max(delta, Math.abs(expectedAlpha - actualAlpha));
            for (int shift = 0; shift < 24; shift += 8) {
                int expectedColor = (((reference[i] >>> shift) & 255) * expectedAlpha + 127) / 255;
                int actualColor = (((actual[i] >>> shift) & 255) * actualAlpha + 127) / 255;
                delta = Math.max(delta, Math.abs(expectedColor - actualColor));
            }
        }
        return delta;
    }

    private static BufferedImage embeddedPng(Element image) throws Exception {
        String href = image.getAttributeNS("http://www.w3.org/1999/xlink", "href");
        if (href.isEmpty())
            href = image.getAttribute("xlink:href");
        String prefix = "data:image/png;base64,";
        assertThat(href).startsWith(prefix);
        return ImageIO.read(new ByteArrayInputStream(Base64.getMimeDecoder().decode(href.substring(prefix.length()))));
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    static PathlessGlyph findPathlessGlyph() {
        String emoji = "\uD83D\uDE00";
        BufferedImage image = new BufferedImage(96, 96, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        int[] pixels = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        try {
            for (Font available : GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts()) {
                Font font = available.deriveFont(32f);
                if (font.canDisplayUpTo(emoji) >= 0)
                    continue;
                PathlessGlyph candidate = new PathlessGlyph(font, emoji);
                GlyphVector glyphs = candidate.glyphs(graphics);
                if (glyphs.getNumGlyphs() != 1 || !glyphs.getGlyphOutline(0).getPathIterator(null).isDone())
                    continue;
                Arrays.fill(pixels, 0);
                candidate.paint(graphics, 10, 55);
                if (Arrays.stream(pixels).anyMatch(pixel -> pixel >>> 24 != 0))
                    return candidate;
            }
            return null;
        } finally {
            graphics.dispose();
        }
    }

    static final class PathlessGlyph {
        final Font font;
        final char[] characters;

        PathlessGlyph(Font font, String text) {
            this.font = font;
            this.characters = text.toCharArray();
        }

        GlyphVector glyphs(Graphics2D graphics) {
            return font.layoutGlyphVector(graphics.getFontRenderContext(), characters, 0, characters.length, Font.LAYOUT_LEFT_TO_RIGHT);
        }

        void paint(Graphics2D graphics, int x, int y) {
            graphics.drawGlyphVector(glyphs(graphics), x, y);
        }
    }

    private boolean isStyled(Element element, String name, String value) {
        for (Node node = element; node instanceof Element; node = node.getParentNode()) {
            if (value.equals(((Element) node).getAttribute(name)))
                return true;
        }
        return false;
    }

    private String svg(SVGGraphics2D graphics) throws Exception {
        StringWriter writer = new StringWriter();
        graphics.stream(writer, true);
        return writer.toString();
    }
}
