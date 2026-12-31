package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Collections;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.map.MapModel;
import org.freeplane.view.swing.map.link.ConnectorView;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class MapViewConnectorSelectionTest extends MapViewTitleTestSupport {
    private MapView view;
    private ConnectorView connectorView;
    private boolean previousBubbles;
    private Color previousRectangleColor;
    private Color previousSpotlightColor;

    @Before
    public void prepareSelection() throws Exception {
        MapModel map = newMap();
        view = spy(newView(map, "map"));
        view.setSize(120, 100);
        view.setBackground(Color.WHITE);
        previousBubbles = (boolean) field(view, "drawsRectangleForSelection");
        previousRectangleColor = (Color) field(view, "selectionRectangleColor");
        previousSpotlightColor = (Color) field(view, "spotlightBackgroundColor");

        NodeView selectedNode = mock(NodeView.class);
        JPanel content = new JPanel();
        content.setBounds(30, 30, 40, 30);
        content.setOpaque(false);
        view.add(content);
        when(selectedNode.getContent()).thenReturn(content);
        MainView mainView = new MainView();
        when(selectedNode.getMainView()).thenReturn(mainView);
        when(selectedNode.getMap()).thenReturn(view);
        doReturn(Collections.singletonList(selectedNode)).when(view).getSelection();

        ConnectorModel connector = new ConnectorModel(map.getRootNode(), "target");
        LinkController links = mock(LinkController.class);
        when(mode.getExtension(LinkController.class)).thenReturn(links);
        when(links.getColor(connector)).thenReturn(Color.BLUE);
        when(links.getOpacity(connector)).thenReturn(255);
        connectorView = new ConnectorView(connector, selectedNode, selectedNode, Color.WHITE, false);
    }

    @After
    public void restoreSelectionColors() throws Exception {
        field(view, "drawsRectangleForSelection", previousBubbles);
        field(view, "selectionRectangleColor", previousRectangleColor);
        field(view, "spotlightBackgroundColor", previousSpotlightColor);
    }

    @Test
    public void connectorSelectionHidesNodeBubblesUntilDeselection() throws Exception {
        field(view, "drawsRectangleForSelection", true);
        field(view, "selectionRectangleColor", Color.RED);

        SwingUtilities.invokeAndWait(() -> {
            assertThat(selectionPixel(49, 27)).isEqualTo(Color.RED.getRGB());

            connectorView.enableControlPoints();
            assertThat(selectionPixel(49, 27)).isEqualTo(Color.WHITE.getRGB());

            ConnectorView.disableControlPoints(view);
            assertThat(selectionPixel(49, 27)).isEqualTo(Color.RED.getRGB());
        });
    }

    @Test
    public void connectorSelectionHidesThePreviousSpotlightHighlightUntilDeselection() throws Exception {
        field(view, "drawsRectangleForSelection", false);
        field(view, "spotlightBackgroundColor", Color.BLACK);
        view.putClientProperty(MapView.SPOTLIGHT_ENABLED, Boolean.TRUE);

        SwingUtilities.invokeAndWait(() -> {
            assertThat(selectionPixel(50, 45)).isEqualTo(Color.WHITE.getRGB());

            connectorView.enableControlPoints();
            assertThat(selectionPixel(50, 45)).isEqualTo(Color.BLACK.getRGB());

            ConnectorView.disableControlPoints(view);
            assertThat(selectionPixel(50, 45)).isEqualTo(Color.WHITE.getRGB());
        });
    }

    private int selectionPixel(int x, int y) {
        BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, view.getWidth(), view.getHeight());
            graphics.setClip(0, 0, view.getWidth(), view.getHeight());
            view.paintChildren(graphics);
        }
        finally {
            graphics.dispose();
        }
        return image.getRGB(x, y);
    }
}
