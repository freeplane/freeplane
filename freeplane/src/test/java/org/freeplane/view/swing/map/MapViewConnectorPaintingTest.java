package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.util.Collections;

import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import org.freeplane.features.link.ConnectorArrows;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.junit.Before;
import org.junit.Test;

public class MapViewConnectorPaintingTest extends MapViewTitleTestSupport {
    private MapView uut;
    private NodeView source;
    private NodeView target;
    private ConnectorModel connector;
    private JViewport viewport;

    @Before
    public void connectTwoRegisteredViews() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MapModel map = newMap();
            NodeModel targetNode = new NodeModel("target", map);
            map.getRootNode().insert(targetNode);
            targetNode.setID("target");
            uut = newView(map, "connectors");
            viewport = new JViewport();
            viewport.setSize(220, 100);
            viewport.setView(uut);
            uut.setSize(1000, 100);
            source = endpoint(map.getRootNode(), 20);
            target = endpoint(targetNode, 180);
            uut.attachRootViewForTest(source);
            source.add(target, 0);

            connector = new ConnectorModel(map.getRootNode(), targetNode.getID());
            connector.setStartInclination(new Point(40, 0));
            connector.setEndInclination(new Point(-40, 0));
            LinkController links = mock(LinkController.class);
            when(mode.getExtension(LinkController.class)).thenReturn(links);
            when(links.hasNodeLinks(map, uut)).thenReturn(true);
            doReturn(Collections.singletonList(connector)).when(links).getLinksFrom(map.getRootNode(), uut);
            when(links.getShape(connector)).thenReturn(ConnectorShape.LINE);
            when(links.getColor(connector)).thenReturn(Color.BLUE);
            when(links.getOpacity(connector)).thenReturn(255);
            when(links.getWidth(connector)).thenReturn(1);
            ConnectorArrows arrows = ConnectorArrows.NONE;
            when(links.getArrows(connector)).thenReturn(arrows);
        });
        field(uut, "showConnectors", "true");
    }

    private NodeView endpoint(NodeModel node, int x) {
        NodeView view = new TestNodeView(node, uut) {
            @Override
            public Point getLinkPoint(Point inclination) {
                return new Point(x, 40);
            }

            @Override
            public boolean isTopOrLeft() {
                return false;
            }

            @Override
            public int getZoomedFoldingMarkHalfSize() {
                return 3;
            }
        };
        MainView main = view.getMainView();
        main.setPainter(new ForkPainter(main));
        main.setBounds(x, 40, 10, 10);
        node.addViewer(view);
        return view;
    }

    @Test
    public void paintsConnectorBetweenAttachedEndpoints() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            BufferedImage image = paint();

            assertThat(image.getRGB(100, 40)).isEqualTo(Color.BLUE.getRGB());
            assertThat(uut.detectObject(new Point(100, 40))).isSameAs(connector);
        });
    }

    @Test
    public void treatsDetachedEndpointAsAbsent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            source.remove(target);
            assertThat(uut.getNodeView(target.getNode())).isSameAs(target);

            assertOnlySourceEndIsPainted(paint());
        });
    }

    @Test
    public void hidesSingleEndedConnectorWhenConfigured() throws Exception {
        field(uut, "hideSingleEndConnectors", true);
        SwingUtilities.invokeAndWait(() -> {
            source.remove(target);

            BufferedImage image = paint();

            assertThat(image.getRGB(40, 40)).isZero();
            assertThat(uut.detectObject(new Point(40, 40))).isNull();
        });
    }

    @Test
    public void skipsConnectorWithoutAttachedEndpoints() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            uut.remove(source);
            uut.attachRootViewForTest(new TestNodeView(source.getNode(), uut));
            assertThat(uut.getNodeView(source.getNode())).isSameAs(source);

            BufferedImage image = paint();

            assertThat(image.getRGB(40, 40)).isZero();
            assertThat(image.getRGB(160, 40)).isZero();
            assertThat(uut.detectObject(new Point(100, 40))).isNull();
        });
    }

    @Test
    public void ignoresDetachedEndpointsWhenPrinting() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            source.remove(target);
            target.getMainView().setLocation(730, 40);
            viewport.setViewPosition(new Point(700, 0));
            assertThat(viewport.getViewRect().contains(target.getMainView().getBounds())).isTrue();
            assertThat(paint().getRGB(40, 40)).isZero();
            when(resources.getProperty("fit_map")).thenReturn("PAGE");

            uut.preparePrinting();
            try {
                assertOnlySourceEndIsPainted(paint());
            } finally {
                uut.endPrinting();
            }
        });
    }

    private void assertOnlySourceEndIsPainted(BufferedImage image) {
        assertThat(image.getRGB(40, 40)).isEqualTo(Color.BLUE.getRGB());
        assertThat(image.getRGB(100, 40)).isZero();
        assertThat(uut.detectObject(new Point(40, 40))).isSameAs(connector);
        assertThat(uut.detectObject(new Point(100, 40))).isNull();
    }

    private BufferedImage paint() {
        BufferedImage image = new BufferedImage(220, 100, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setClip(0, 0, image.getWidth(), image.getHeight());
            uut.paintChildren(graphics);
            return image;
        } finally {
            graphics.dispose();
        }
    }
}
