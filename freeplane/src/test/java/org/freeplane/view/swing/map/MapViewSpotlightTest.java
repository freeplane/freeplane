package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.freeplane.features.link.LinkController;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class MapViewSpotlightTest extends MapViewTitleTestSupport {
    private static final int WHITE = Color.WHITE.getRGB();
    private static final int DIMMED = Color.GRAY.getRGB();
    private static final int WIDTH = 200;
    private static final int HEIGHT = 100;
    private static final int CONTENT_Y = 60;

    private final List<NodeView> selection = new ArrayList<>();
    private MapView uut;
    private boolean previousBubbles;
    private Color previousSpotlightColor;
    private int contentPaintings;

    @Before
    public void createView() throws Exception {
        LinkController links = mock(LinkController.class);
        when(mode.getExtension(LinkController.class)).thenReturn(links);
        SwingUtilities.invokeAndWait(this::createViewWithContent);
        previousBubbles = (boolean) field(uut, "drawsRectangleForSelection");
        previousSpotlightColor = (Color) field(uut, "spotlightBackgroundColor");
        field(uut, "drawsRectangleForSelection", false);
        field(uut, "spotlightBackgroundColor", Color.GRAY);
    }

    private void createViewWithContent() {
        uut = spy(newView(newMap(), "map"));
        uut.setSize(WIDTH, HEIGHT);
        uut.setBackground(Color.WHITE);
        uut.putClientProperty(MapView.SPOTLIGHT_ENABLED, Boolean.TRUE);
        doReturn(selection).when(uut).getSelection();
        JComponent content = new JComponent() {
            @Override
            public void paint(Graphics graphics) {
                contentPaintings++;
                graphics.setColor(Color.RED);
                graphics.fillRect(0, CONTENT_Y, getWidth(), getHeight() - CONTENT_Y);
            }
        };
        content.setSize(uut.getSize());
        JComponent hiddenEditor = new JPanel();
        uut.add(hiddenEditor);
        uut.add(content);
    }

    @After
    public void restoreColors() throws Exception {
        field(uut, "drawsRectangleForSelection", previousBubbles);
        field(uut, "spotlightBackgroundColor", previousSpotlightColor);
    }

    @Test
    public void dimsEverythingButSelectedNodes() throws Exception {
        select(30, 30, 20, 20);
        select(130, 30, 20, 20);

        BufferedImage image = paint(new Rectangle(WIDTH, HEIGHT));

        assertThat(image.getRGB(40, 40)).isEqualTo(WHITE);
        assertThat(image.getRGB(140, 40)).isEqualTo(WHITE);
        assertThat(image.getRGB(90, 40)).isEqualTo(DIMMED);
        assertThat(image.getRGB(40, 80)).isEqualTo(DIMMED);
    }

    @Test
    public void dimsContentOutsideSelectedNodes() throws Exception {
        field(uut, "spotlightBackgroundColor", new Color(0, 0, 0, 51));
        select(30, 60, 20, 20);

        BufferedImage image = paint(new Rectangle(WIDTH, HEIGHT));

        assertThat(image.getRGB(40, 70)).isEqualTo(Color.RED.getRGB());
        assertThat(image.getRGB(90, 70)).isEqualTo(new Color(204, 0, 0).getRGB());
    }

    @Test
    public void highlightsPlaceSharedBySelectedNodes() throws Exception {
        select(30, 30, 40, 20);
        select(50, 30, 40, 20);

        BufferedImage image = paint(new Rectangle(WIDTH, HEIGHT));

        assertThat(image.getRGB(60, 40)).isEqualTo(WHITE);
        assertThat(image.getRGB(100, 40)).isEqualTo(DIMMED);
    }

    @Test
    public void fillsPlaceOfSelectedNodeWithMapBackground() throws Exception {
        select(30, 30, 20, 20);
        SwingUtilities.invokeAndWait(() -> uut.setBackground(Color.YELLOW));

        BufferedImage image = paint(new Rectangle(WIDTH, HEIGHT));

        assertThat(image.getRGB(40, 40)).isEqualTo(Color.YELLOW.getRGB());
        assertThat(image.getRGB(90, 40)).isEqualTo(DIMMED);
    }

    @Test
    public void partialPaintingKeepsPictureAtFractionalScale() throws Exception {
        field(uut, "spotlightBackgroundColor", new Color(0, 0, 0, 100));
        select(30, 30, 20, 20);
        BufferedImage image = new BufferedImage(WIDTH * 6 / 5, HEIGHT * 6 / 5, BufferedImage.TYPE_INT_RGB);
        paint(image, 1.2, new Rectangle(WIDTH, HEIGHT));
        int[] wholePicture = pixels(image);

        for (int i = 0; i < 20; i++)
            paint(image, 1.2, new Rectangle(7 * i, 3 * i, 23, 31));

        assertThat(pixels(image)).isEqualTo(wholePicture);
    }

    @Test
    public void dimsOnlyPaintedPart() throws Exception {
        select(30, 30, 20, 20);

        BufferedImage image = paint(new Rectangle(0, 0, 100, HEIGHT));

        assertThat(image.getRGB(40, 40)).isEqualTo(WHITE);
        assertThat(image.getRGB(90, 40)).isEqualTo(DIMMED);
        assertThat(image.getRGB(110, 40)).isEqualTo(WHITE);
    }

    @Test
    public void dimsWholeViewPaintedWithoutClip() throws Exception {
        select(30, 30, 20, 20);

        BufferedImage image = paint(null);

        assertThat(image.getRGB(40, 40)).isEqualTo(WHITE);
        assertThat(image.getRGB(WIDTH - 1, HEIGHT - 1)).isEqualTo(DIMMED);
    }

    @Test
    public void paintsContentAsOftenForManySelectedNodesAsWithoutSelection() throws Exception {
        paint(new Rectangle(WIDTH, HEIGHT));
        int paintingsWithoutSelection = contentPaintings;
        contentPaintings = 0;
        for (int i = 0; i < 20; i++)
            select(10 * i, 30, 5, 5);

        paint(new Rectangle(WIDTH, HEIGHT));

        assertThat(contentPaintings).isEqualTo(paintingsWithoutSelection);
    }

    private void select(int x, int y, int width, int height) throws Exception {
        SwingUtilities.invokeAndWait(() -> addSelectedNode(x, y, width, height));
    }

    private void addSelectedNode(int x, int y, int width, int height) {
        JPanel content = new JPanel();
        content.setBounds(x, y, width, height);
        content.setVisible(false);
        uut.add(content);
        NodeView node = mock(NodeView.class);
        when(node.getContent()).thenReturn(content);
        selection.add(node);
    }

    private BufferedImage paint(Shape clip) throws Exception {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, WIDTH, HEIGHT);
        graphics.dispose();
        paint(image, 1, clip);
        return image;
    }

    private void paint(BufferedImage image, double scale, Shape clip) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Graphics2D graphics = image.createGraphics();
            try {
                graphics.scale(scale, scale);
                graphics.setClip(clip);
                if (scale != 1) {
                    graphics.setColor(uut.getBackground());
                    graphics.fillRect(0, 0, WIDTH, HEIGHT);
                }
                uut.paintChildren(graphics);
            }
            finally {
                graphics.dispose();
            }
        });
    }

    private static int[] pixels(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }
}
