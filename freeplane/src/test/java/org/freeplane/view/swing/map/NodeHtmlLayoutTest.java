package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeCss;
import org.freeplane.features.nodestyle.NodeGeometryModel;
import org.freeplane.features.nodestyle.NodeSizeModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.text.DetailModel;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class NodeHtmlLayoutTest extends MapViewTitleTestSupport {
    private static final Font FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 16);
    private static final int MAX_WIDTH = 240;
    private static final String LINK = "https://example.org/";
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private MapView mapView;
    private NodeView node;
    private NodeModel model;
    private MainView main;
    private NodeStyleController styles;
    private NodeViewFactory factory;

    private void createNode() {
        factory = NodeViewFactory.getInstance();
        MapModel map = newMap();
        model = map.getRootNode();
        styles = mock(NodeStyleController.class);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(styles);
        mapView = mock(MapView.class);
        when(mapView.getMap()).thenReturn(map);
        when(mapView.getModeController()).thenReturn(mode);
        when(mapView.getZoom()).thenReturn(1f);
        when(mapView.getPaintingMode()).thenReturn(PaintingMode.NODES);
        node = new NodeView(model, mapView) {
            @Override public Color getEdgeColor() { return Color.GRAY; }
            @Override public Color getTextBackground() { return Color.WHITE; }
        };
        main = new MainView();
        node.setMainView(main);
        main.setFont(FONT);
        main.setForeground(Color.BLACK);
        main.setMaximumWidth(MAX_WIDTH);
        shape(NodeStyleShape.fork, false);
    }

    private void shape(NodeStyleShape shape, boolean uniform) {
        NodeGeometryModel geometry = NodeGeometryModel.NULL_SHAPE.withShape(shape).withUniform(uniform)
                .withHorizontalMargin(new Quantity<>(8, LengthUnit.px))
                .withVerticalMargin(new Quantity<>(6, LengthUnit.px));
        when(styles.getShapeConfiguration(model, node.getStyleOption())).thenReturn(geometry);
        factory.updateViewPainter(node);
    }

    private BufferedImage layoutAndPaint() {
        JComponent content = node.getContent();
        content.setSize(content.getPreferredSize());
        content.doLayout();
        return paint(content);
    }

    @Test
    public void showsWideContentInEveryNodeShape() throws Exception {
        String square = image(folder, 512, 512);
        String tall = image(folder, 320, 640);
        String small = image(folder, 60, 35);
        SwingUtilities.invokeAndWait(() -> {
            createNode();
            main.setMaximumWidth(Integer.MAX_VALUE);
            main.setText("<html>" + TABLE + "</html>");
            Dimension lastCellSize = bounds(layoutAndPaint(), Color.GREEN).getSize();
            main.setMaximumWidth(MAX_WIDTH);
            for (NodeStyleShape shape : Arrays.asList(NodeStyleShape.fork, NodeStyleShape.bubble,
                    NodeStyleShape.rectangle, NodeStyleShape.oval, NodeStyleShape.wide_hexagon, NodeStyleShape.narrow_hexagon)) {
                for (boolean uniform : new boolean[] {false, true}) {
                    if (uniform && !shape.hasConfiguration)
                        continue;
                    shape(shape, uniform);
                    checkImageAndFollowingText(square, 512, 512);
                    checkImageAndFollowingText(tall, 320, 640);
                    main.setText("<html>" + TABLE + "<p>After</p></html>");
                    BufferedImage table = layoutAndPaint();
                    Rectangle lastCell = bounds(table, Color.GREEN);
                    assertThat(lastCell.getSize()).isEqualTo(lastCellSize);
                    assertThat(lastCell.width).isGreaterThan(MAX_WIDTH);
                    assertThat(lastCell.getMaxX()).isLessThan((double) main.getWidth());
                    assertThat(bounds(table, Color.BLACK).getMaxY()).isGreaterThan(lastCell.getMaxY());
                    assertUniformProportions();
                    main.setText("<html>" + small + "</html>");
                    assertThat(bounds(layoutAndPaint(), Color.MAGENTA).getSize()).isEqualTo(new Dimension(60, 35));
                    assertThat(main.getWidth()).isLessThanOrEqualTo(MAX_WIDTH);
                }
            }
        });
    }

    private void checkImageAndFollowingText(String image, int width, int height) {
        main.setText("<html><p>" + image + "</p><p>After</p></html>");
        BufferedImage result = layoutAndPaint();
        Rectangle pixels = bounds(result, Color.MAGENTA);
        assertThat(pixels.getSize()).as("%s uniform=%s", main.getShapeConfiguration().getShape(),
                main.getShapeConfiguration().isUniform()).isEqualTo(new Dimension(width, height));
        Insets margins = main.getInsets();
        assertThat(pixels.x).isGreaterThanOrEqualTo(margins.left);
        assertThat(pixels.y).isGreaterThanOrEqualTo(margins.top);
        assertThat(main.getWidth() - pixels.x - width).isGreaterThanOrEqualTo(margins.right);
        Rectangle after = bounds(result, Color.BLACK);
        assertThat(after.y).isGreaterThanOrEqualTo(pixels.y + height);
        assertThat(after.getMaxY()).isLessThanOrEqualTo((double) main.getHeight() - margins.bottom);
        if (main.getShapeConfiguration().isUniform() && main.getShapeConfiguration().getShape() == NodeStyleShape.narrow_hexagon)
            assertThat(main.getPaintedShape().contains(pixels.union(after))).isTrue();
        assertUniformProportions();
        assertThat(bounds(layoutAndPaint(), Color.MAGENTA)).isEqualTo(pixels);
    }

    private void assertUniformProportions() {
        NodeGeometryModel geometry = main.getShapeConfiguration();
        if (!geometry.isUniform())
            return;
        double ratio = geometry.getShape() == NodeStyleShape.narrow_hexagon ? 2 / Math.sqrt(3)
                : geometry.getShape() == NodeStyleShape.wide_hexagon ? Math.sqrt(3) / 2 : 1;
        assertThat(Math.abs(main.getHeight() - main.getWidth() * ratio)).isLessThan(2d);
    }

    @Test
    public void widestVisibleContentDoesNotChangeOtherLineBreaks() throws Exception {
        String wide = image(folder, 512, 50);
        SwingUtilities.invokeAndWait(() -> {
            createNode();
            configureDetailsAndNotes();
            String ordinary = "<html><p>" + TEXT + "</p></html>";
            String withImage = "<html><p>" + TEXT + "</p>" + wide + "</html>";
            setContent(ordinary, ordinary, ordinary);
            BufferedImage reference = layoutAndPaint();
            Dimension original = node.getContent().getSize();
            List<Integer> mainLines = lineStarts(main, TEXT);
            List<Integer> detailLines = lineStarts(details(), TEXT);
            List<Integer> noteLines = lineStarts(note(), TEXT);
            for (int position : new int[] {NodeView.MAIN_VIEWER_POSITION, NodeView.DETAIL_VIEWER_POSITION, NodeView.NOTE_VIEWER_POSITION}) {
                setContent(position == NodeView.MAIN_VIEWER_POSITION ? withImage : ordinary,
                        position == NodeView.DETAIL_VIEWER_POSITION ? withImage : ordinary,
                        position == NodeView.NOTE_VIEWER_POSITION ? withImage : ordinary);
                String storedMain = model.getText();
                String storedDetails = DetailModel.getDetailText(model);
                String storedNote = NoteModel.getNoteText(model);
                BufferedImage result = layoutAndPaint();
                assertThat(bounds(result, Color.MAGENTA).getSize()).isEqualTo(new Dimension(512, 50));
                assertThat(lineStarts(main, TEXT)).isEqualTo(mainLines);
                assertThat(lineStarts(details(), TEXT)).isEqualTo(detailLines);
                assertThat(lineStarts(note(), TEXT)).isEqualTo(noteLines);
                int y = 0;
                int originalY = 0;
                assertThat(node.getContent().getComponents()).containsExactly(main, details(), note());
                for (ZoomableLabel label : Arrays.asList(main, details(), note())) {
                    int height = label.getPreferredSize().height;
                    assertThat(label.getBounds()).isEqualTo(new Rectangle(0, y, result.getWidth(), height));
                    if (label == node.getContent(position)) {
                        Rectangle pixels = bounds(result, Color.MAGENTA);
                        assertThat(label.getBounds().contains(pixels)).isTrue();
                        originalY += height - pixels.height;
                    }
                    else {
                        assertThat(result.getRGB(0, y, original.width, height, null, 0, original.width))
                                .isEqualTo(reference.getRGB(0, originalY, original.width, height, null, 0, original.width));
                        originalY += height;
                    }
                    y += height;
                }
                assertThat(y).isEqualTo(result.getHeight());
                assertThat(originalY).isEqualTo(original.height);
                assertThat(model.getText()).isEqualTo(storedMain);
                assertThat(DetailModel.getDetailText(model)).isEqualTo(storedDetails);
                assertThat(NoteModel.getNoteText(model)).isEqualTo(storedNote);
                assertThat(NodeSizeModel.getMaxNodeWidth(model)).isEqualTo(new Quantity<>(MAX_WIDTH, LengthUnit.px));
                assertThat(model.getMap().isSaved()).isTrue();
                if (position != NodeView.MAIN_VIEWER_POSITION) {
                    DetailModel.getDetail(model).setHidden(position == NodeView.DETAIL_VIEWER_POSITION);
                    when(mapView.showNotes()).thenReturn(position != NodeView.NOTE_VIEWER_POSITION);
                    updateDetailsAndNotes();
                    assertThat(layoutAndPaint().getWidth()).isEqualTo(original.width);
                    DetailModel.getDetail(model).setHidden(false);
                    when(mapView.showNotes()).thenReturn(true);
                    updateDetailsAndNotes();
                    assertThat(bounds(layoutAndPaint(), Color.MAGENTA)).isEqualTo(bounds(result, Color.MAGENTA));
                }
                setContent(ordinary, ordinary, ordinary);
                layoutAndPaint();
                assertThat(node.getContent().getSize()).isEqualTo(original);
            }
        });
    }

    private void configureDetailsAndNotes() {
        when(mapView.resolveFont(any())).thenAnswer(call -> call.getArgument(0));
        when(mapView.getNoteFont()).thenReturn(FONT);
        when(mapView.getDetailFont()).thenReturn(FONT);
        when(mapView.getDetailForeground()).thenReturn(Color.BLACK);
        when(mapView.getNoteForeground()).thenReturn(Color.BLACK);
        when(mapView.getDetailCss()).thenReturn(NodeCss.EMPTY);
        when(mapView.getNoteCss()).thenReturn(NodeCss.EMPTY);
        when(mapView.getDetailHorizontalAlignment()).thenReturn(SwingConstants.RIGHT);
        when(mapView.getNoteHorizontalAlignment()).thenReturn(SwingConstants.CENTER);
        when(mapView.showNotes()).thenReturn(true);
        try {
            when(text.getTransformedObject(any(), any(), any(), any(Component.class))).thenAnswer(call -> call.getArgument(2));
        }
        catch (Exception e) {
            throw new AssertionError(e);
        }
        Quantity<LengthUnit> maxWidth = new Quantity<>(MAX_WIDTH, LengthUnit.px);
        NodeSizeModel.setMaxNodeWidth(model, maxWidth);
        when(styles.getMaxWidth(model, node.getStyleOption())).thenReturn(maxWidth);
        when(mapView.getZoomed(maxWidth.toBaseUnits())).thenReturn(MAX_WIDTH);
    }

    private void setContent(String nodeText, String details, String note) {
        model.setText(nodeText);
        DetailModel.createDetailText(model).setText(details);
        NoteModel.createNote(model).setText(note);
        main.updateText(model.getText());
        updateDetailsAndNotes();
        model.getMap().setSaved(true);
    }

    private void updateDetailsAndNotes() {
        factory.updateDetails(node, 0, MAX_WIDTH, UpdateCause.UNKNOWN);
        factory.updateNoteViewer(node, 0, MAX_WIDTH, UpdateCause.UNKNOWN);
    }

    private ZoomableLabel details() {
        return (ZoomableLabel) node.getContent(NodeView.DETAIL_VIEWER_POSITION);
    }

    private ZoomableLabel note() {
        return (ZoomableLabel) node.getContent(NodeView.NOTE_VIEWER_POSITION);
    }

    @Test
    public void remeasuresWhenWrappingWidthChanges() throws Exception {
        String image = image(folder, 512, 64);
        SwingUtilities.invokeAndWait(() -> {
            createNode();
            main.setText("<html><p>" + TEXT + "</p>" + image + "</html>");
            Dimension narrow = layoutSizeWithImage();
            List<Integer> narrowLines = lineStarts(main, TEXT);
            main.setMaximumWidth(360);
            Dimension wider = layoutSizeWithImage();
            assertThat(wider.width).isEqualTo(narrow.width);
            assertThat(wider.height).isLessThan(narrow.height);
            assertThat(lineStarts(main, TEXT).size()).isLessThan(narrowLines.size());
            main.setMaximumWidth(516);
            assertThat(layoutSizeWithImage().width).isEqualTo(516);
            assertThat(renderer(main).requiresMoreThanWrappingWidth()).isFalse();
            main.setMaximumWidth(600);
            assertThat(layoutSizeWithImage().width).isEqualTo(600);
            main.setMaximumWidth(Integer.MAX_VALUE);
            assertThat(layoutSizeWithImage().width).isGreaterThan(600);
            assertThat(lineStarts(main, TEXT)).containsExactly(0);

            main.setMaximumWidth(MAX_WIDTH);
            assertThat(layoutSizeWithImage()).isEqualTo(narrow);
            main.setForeground(Color.BLUE);
            assertThat(bounds(paint(main), Color.MAGENTA).getSize()).isEqualTo(new Dimension(512, 64));
            assertThat(lineStarts(main, TEXT)).isEqualTo(narrowLines);
            main.setFont(FONT.deriveFont(24f));
            assertThat(layoutSizeWithImage().height).isGreaterThan(narrow.height);
            main.setFont(FONT);
            main.setIcon(new ImageIcon(new BufferedImage(100, 25, BufferedImage.TYPE_INT_ARGB)));
            assertThat(layoutSizeWithImage().width).isEqualTo(narrow.width + 100 + main.getIconTextGap());
            assertThat(lineStarts(main, TEXT).size()).isGreaterThan(narrowLines.size());
            main.setVerticalTextPosition(SwingConstants.BOTTOM);
            main.setHorizontalTextPosition(SwingConstants.CENTER);
            assertThat(layoutSizeWithImage().height).isEqualTo(narrow.height + 25 + main.getIconTextGap());
            assertThat(lineStarts(main, TEXT)).isEqualTo(narrowLines);
            main.setIcon(null);
            shape(NodeStyleShape.oval, false);
            assertThat(layoutSizeWithImage().width).isGreaterThan(narrow.width);
            assertThat(lineStarts(main, TEXT).size()).isGreaterThan(narrowLines.size());
            shape(NodeStyleShape.rectangle, false);
            main.setPreferredSize(new Dimension(125, 45));
            assertThat(main.getPreferredSize()).isEqualTo(new Dimension(125, 45));
            main.setPreferredSize(null);
            main.setText("short");
            main.setMinimumWidth(140);
            assertThat(main.getPreferredSize().width).isEqualTo(142);
            main.setTextRenderingIcon(new ImageIcon(new BufferedImage(512, 40, BufferedImage.TYPE_INT_ARGB)));
            assertThat(main.getPreferredSize().width).isEqualTo(MAX_WIDTH);
        });
    }

    private Dimension layoutSizeWithImage() {
        BufferedImage result = layoutAndPaint();
        assertThat(bounds(result, Color.MAGENTA).getSize()).isEqualTo(new Dimension(512, 64));
        assertThat(main.getPreferredSize()).isEqualTo(main.getSize());
        return main.getSize();
    }

    @Test
    public void paintsNoteBackgroundOutsideIconArea() throws Exception {
        runAtDifferentScales("noteBackground");
    }

    private void checkNoteBackground() {
        createNode();
        configureDetailsAndNotes();
        when(mapView.getNoteFont()).thenReturn(UITools.scale(FONT));
        when(mapView.getZoomed(anyInt())).thenAnswer(call -> (int) Math.ceil(call.<Integer>getArgument(0) * mapView.getZoom()));
        setContent("Node", "Details", "<html><a href='" + LINK + "'>click here</a></html>");
        ZoomableLabel note = note();
        int iconSize = Math.round(16 * UITools.FONT_SCALE_FACTOR);
        note.setIcon(new ImageIcon(new BufferedImage(iconSize, iconSize, BufferedImage.TYPE_INT_ARGB)));
        for (float zoom : new float[] {1f, 1.5f}) {
            when(mapView.getZoom()).thenReturn(zoom);
            for (Color background : Arrays.asList(Color.YELLOW, new Color(0, 255, 0, 128))) {
                when(mapView.getNoteBackground()).thenReturn(background);
                updateDetailsAndNotes();
                layoutAndPaint();
                BufferedImage rendered = paint(note);
                Rectangle fill = bounds(rendered, background);
                int iconWidth = Math.round(iconSize * zoom);
                assertThat(fill.x).isBetween(iconWidth, iconWidth + note.getZoomedIconTextGap());
                assertThat(fill.width).isEqualTo(note.getWidth() - fill.x);
                assertThat(fill.height).isEqualTo(note.getHeight());
                checkLink(note, rendered);
            }
        }
    }

    @Test
    public void leavesNoteBackgroundTransparentWhenStyleBackgroundIsRemoved() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            createNode();
            configureDetailsAndNotes();
            when(mapView.getBackground()).thenReturn(Color.RED);
            when(mapView.getNoteBackground()).thenReturn(Color.YELLOW);
            setContent("Node", "Details", "Note");
            layoutAndPaint();
            assertThat(bounds(paint(note()), Color.YELLOW).width).isPositive();

            when(mapView.getNoteBackground()).thenReturn(null);
            updateDetailsAndNotes();
            BufferedImage rendered = paint(note());
            assertThat(rendered.getRGB(rendered.getWidth() - 1, 0)).isZero();
            assertThat(bounds(rendered, Color.BLACK).width).isPositive();
        });
    }

    @Test
    public void keepsRenderedLinksClickableAtDifferentScales() throws Exception {
        runAtDifferentScales("links", image(folder, 512, 64));
    }

    private void runAtDifferentScales(String... arguments) throws Exception {
        String java = Paths.get(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "java.exe" : "java").toString();
        Path log = folder.newFile().toPath();
        for (String scale : new String[] {"1", "1.5"}) {
            ProcessBuilder builder = new ProcessBuilder(java, "-Djava.awt.headless=" + GraphicsEnvironment.isHeadless(),
                    "-cp", testClasspath(), getClass().getName(), scale);
            builder.command().addAll(Arrays.asList(arguments));
            Process process = builder.redirectErrorStream(true).redirectOutput(log.toFile()).start();
            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly().waitFor();
                throw new AssertionError("Timed out at scale " + scale);
            }
            assertThat(process.exitValue()).as("scale %s: %s", scale,
                    new String(Files.readAllBytes(log), StandardCharsets.UTF_8)).isZero();
        }
    }

    private String testClasspath() throws Exception {
        Set<String> entries = new LinkedHashSet<>();
        for (ClassLoader loader = getClass().getClassLoader(); loader != null; loader = loader.getParent())
            if (loader instanceof URLClassLoader)
                for (URL url : ((URLClassLoader) loader).getURLs())
                    if ("file".equals(url.getProtocol()))
                        entries.add(Paths.get(url.toURI()).toString());
        entries.add(System.getProperty("java.class.path"));
        return String.join(File.pathSeparator, entries);
    }

    public static void main(String[] args) throws Exception {
        float scale = Float.parseFloat(args[0]);
        UITools.Defaults.DEFAULT_FONT_SCALING_FACTOR = scale;
        LengthUnit.setScalingFactor(scale);
        assertThat(UITools.FONT_SCALE_FACTOR).isEqualTo(scale);
        NodeHtmlLayoutTest test = new NodeHtmlLayoutTest();
        test.setUpTitleServices();
        try {
            if ("noteBackground".equals(args[1]))
                SwingUtilities.invokeAndWait(test::checkNoteBackground);
            else
                SwingUtilities.invokeAndWait(() -> test.checkLinksAndImage(scale, args[2]));
        }
        finally {
            test.restoreTitleServices();
        }
    }

    private void checkLinksAndImage(float scale, String image) {
        createNode();
        main.setFont(UITools.scale(FONT));
        main.setText("<html>Start <a href='" + LINK + "'>click here</a> " + TEXT + "</html>");
        ZoomableLabel wider = new ZoomableLabel();
        node.addContent(wider, NodeView.NOTE_VIEWER_POSITION);
        wider.setFont(main.getFont());
        wider.setForeground(Color.BLACK);
        wider.setText("<html>" + image + "</html>");
        for (float zoom : new float[] {0.75f, 1, 1.5f}) {
            when(mapView.getZoom()).thenReturn(zoom);
            for (LengthUnit unit : new LengthUnit[] {LengthUnit.pt, LengthUnit.px}) {
                int logicalWidth = new Quantity<>(MAX_WIDTH, unit).toBaseUnitsRounded();
                assertThat(logicalWidth).isEqualTo(Math.round(MAX_WIDTH * (unit == LengthUnit.pt ? scale : 1)));
                int width = Math.round(logicalWidth * zoom);
                main.setMaximumWidth(width);
                wider.setMaximumWidth(width);
                wider.setVisible(false);
                BufferedImage textOnly = layoutAndPaint();
                Rectangle link = checkLink(main, textOnly);
                Rectangle textBounds = bounds(textOnly, Color.BLACK);
                assertThat(textBounds.width).isPositive();
                assertThat(main.getWidth()).isEqualTo(width);
                List<Integer> lines = lineStarts(main, TEXT);
                wider.setVisible(true);
                BufferedImage result = layoutAndPaint();
                assertThat(checkLink(main, result)).isEqualTo(link);
                assertThat(bounds(result, Color.BLACK)).isEqualTo(textBounds);
                assertThat(lineStarts(main, TEXT)).isEqualTo(lines);
                double factor = zoom == 1 ? zoom : zoom * ZoomableLabelUI.EXTRA_SCALING_FACTOR;
                Rectangle pixels = bounds(result, Color.MAGENTA);
                assertThat(Math.abs(pixels.width - 512 * factor)).isLessThanOrEqualTo(1d);
                assertThat(Math.abs(pixels.height - 64 * factor)).isLessThanOrEqualTo(1d);
                assertThat(pixels.y).isGreaterThanOrEqualTo(main.getHeight());
            }
        }
    }

    private Rectangle checkLink(ZoomableLabel label, BufferedImage result) {
        Rectangle link = bounds(result, Color.BLUE);
        assertThat(link.width).isPositive();
        Point onLink = new Point((int) link.getCenterX(), link.y + link.height - 1);
        while (onLink.x < link.getMaxX() && result.getRGB(onLink.x, onLink.y) != Color.BLUE.getRGB())
            onLink.x++;
        assertThat(link.contains(onLink)).isTrue();
        assertThat(label.getLink(onLink)).isEqualTo(LINK);
        assertThat(label.getLink(new Point(link.x / 2, onLink.y))).isNull();
        return link;
    }
}
