package org.freeplane.view.swing.map.link;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;

import javax.swing.SwingUtilities;

import org.freeplane.features.link.ConnectorArrows;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.map.MapModel;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewTitleTestSupport;
import org.freeplane.view.swing.map.NodeView;
import org.junit.Test;

public class ConnectorViewSelectionTest extends MapViewTitleTestSupport {
    @Test
    public void selectingAnArrowOnlyConnectorShowsBothHandlesWithoutPaintingItsLine() throws Exception {
        MapModel map = newMap();
        MapView mapView = newView(map, "map");
        field(mapView, "showConnectors", "false");
        ConnectorModel connector = new ConnectorModel(map.getRootNode(), "target");
        connector.setStartInclination(new Point(40, 0));
        connector.setEndInclination(new Point(-40, 0));
        LinkController links = mock(LinkController.class);
        when(mode.getExtension(LinkController.class)).thenReturn(links);
        when(links.getShape(connector)).thenReturn(ConnectorShape.CUBIC_CURVE);
        when(links.getColor(connector)).thenReturn(Color.BLUE);
        when(links.getOpacity(connector)).thenReturn(255);
        ConnectorArrows arrows = ConnectorArrows.BOTH;
        when(links.getArrows(connector)).thenReturn(arrows);
        NodeView source = endpoint(mapView, new Point(50, 60));
        NodeView target = endpoint(mapView, new Point(250, 60));
        ConnectorView connectorView = new ConnectorView(connector, source, target, Color.WHITE);
        Point sourceHandle = new Point(90, 60);
        Point targetHandle = new Point(210, 60);

        SwingUtilities.invokeAndWait(() -> {
            connectorView.enableControlPoints();
            BufferedImage image = new BufferedImage(300, 120, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = image.createGraphics();
            try {
                connectorView.paint(graphics);
            }
            finally {
                graphics.dispose();
            }

            assertThat(connectorView.controlPointAt(sourceHandle)).isEqualTo(ConnectorEnd.SOURCE);
            assertThat(connectorView.controlPointAt(targetHandle)).isEqualTo(ConnectorEnd.TARGET);
            assertThat(image.getRGB(sourceHandle.x, sourceHandle.y)).isEqualTo(Color.BLUE.getRGB());
            assertThat(image.getRGB(targetHandle.x, targetHandle.y)).isEqualTo(Color.BLUE.getRGB());
            assertThat(image.getRGB(150, 60)).isZero();
            assertThat(connectorView.getArrowLinkCurve()).isNull();
        });
    }

    private NodeView endpoint(MapView mapView, Point linkPoint) {
        NodeView view = mock(NodeView.class);
        when(view.getMap()).thenReturn(mapView);
        when(view.isContentVisible()).thenReturn(true);
        when(view.getLinkPoint(any(Point.class))).thenAnswer(call -> new Point(linkPoint));
        when(view.getZoomedFoldingMarkHalfSize()).thenReturn(4);
        return view;
    }
}
