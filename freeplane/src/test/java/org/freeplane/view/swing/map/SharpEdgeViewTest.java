package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import org.freeplane.api.ChildNodesAlignment;
import org.freeplane.api.Dash;
import org.freeplane.api.LayoutOrientation;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.features.edge.EdgeStyle;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeGeometryModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.styles.MapViewLayout;
import org.freeplane.view.swing.map.edge.EdgeView;
import org.freeplane.view.swing.map.edge.EdgeViewFactory;
import org.freeplane.view.swing.map.link.EdgeLinkView;
import org.junit.Before;
import org.junit.Test;

public class SharpEdgeViewTest extends MapViewTitleTestSupport {
    private static final EdgeStyle[] SHARP_STYLES = {EdgeStyle.EDGESTYLE_SHARP_LINEAR, EdgeStyle.EDGESTYLE_SHARP_BEZIER};
    private static final int CHILD_WIDTH = 50;

    private MapView mapView;
    private NodeStyleController nodeStyles;
    private NodeView source;
    private NodeView target;

    @Before
    public void prepareNodes() {
        mapView = mock(MapView.class);
        when(mapView.getModeController()).thenReturn(mode);
        when(mapView.getLayoutType()).thenReturn(MapViewLayout.MAP);
        when(mapView.getZoom()).thenReturn(1f);
        when(mapView.getZoomed(anyInt())).thenAnswer(call -> Math.round(call.<Integer>getArgument(0) * mapView.getZoom()));
        nodeStyles = mock(NodeStyleController.class);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(nodeStyles);
        source = node("source");
        target = node("target");
        when(source.getRelativeLocation(target)).thenAnswer(call -> new Point(
                target.getMainView().getX() - source.getMainView().getX(),
                target.getMainView().getY() - source.getMainView().getY()));
    }

    @Test
    public void sharpLinearMatchesTheLeftEndOfTheForkUnderlineThroughTheOverlap() {
        placeSource(NodeStyleShape.rectangle, 10, 50, 100, 40);
        int childLeft = 260;

        assertSharpLinearJoinsForkUnderline(childLeft, childLeft - 1, 1);
    }

    @Test
    public void sharpLinearMatchesTheRightEndOfTheForkUnderlineThroughTheOverlap() {
        placeSource(NodeStyleShape.rectangle, 270, 50, 100, 40);
        int childLeft = 60;

        assertSharpLinearJoinsForkUnderline(childLeft, childLeft + CHILD_WIDTH, -1);
    }

    private void assertSharpLinearJoinsForkUnderline(int childLeft, int beforeChild, int directionToChild) {
        int underlineY = 70;
        int childHeight = 40;
        when(target.getEdgeWidth()).thenReturn(16);
        for (float zoom : new float[]{1f, 2f}) {
            when(mapView.getZoom()).thenReturn(zoom);
            int borderWidth = (int) (5 * zoom);
            int childTop = underlineY - childHeight + 1 + borderWidth / 2;
            ForkPainter fork = placeForkTarget(childLeft, childTop, childHeight, 5);
            EdgeView edge = branch(EdgeStyle.EDGESTYLE_SHARP_LINEAR);

            for (Object antialiasing : new Object[]{RenderingHints.VALUE_ANTIALIAS_OFF, RenderingHints.VALUE_ANTIALIAS_ON}) {
                BufferedImage paintedEdge = paint(edge::paint, antialiasing);
                BufferedImage paintedUnderline = paint(graphics -> {
                    graphics.translate(childLeft, childTop);
                    fork.paintNodeShape(graphics);
                }, antialiasing);

                int[] underlineColumn = column(paintedUnderline, childLeft + 10);
                assertThat(underlineColumn[underlineY]).isEqualTo(Color.BLACK.getRGB());
                assertThat(column(paintedEdge, beforeChild)).as("zoom %s, %s, before child", zoom, antialiasing)
                        .containsExactly(underlineColumn);
                assertThat(column(paintedEdge, beforeChild + directionToChild)).as("zoom %s, %s, inside child", zoom, antialiasing)
                        .containsExactly(underlineColumn);
                assertThat(column(paintedEdge, beforeChild + 2 * directionToChild)).as("zoom %s, %s, after overlap", zoom, antialiasing)
                        .containsOnly(0);
            }
        }
    }

    @Test
    public void longSharpBezierEdgesStayOutOfTheRowAboveTheParent() {
        placeSource(NodeStyleShape.rectangle, 10, 80, 100, 40);
        placeForkTarget(335, 115, 40, 3);
        when(source.layoutOrientation()).thenReturn(LayoutOrientation.LEFT_TO_RIGHT);
        when(source.usesHorizontalLayout()).thenReturn(true);
        when(target.getEdgeWidth()).thenReturn(4);
        when(mapView.getZoom()).thenReturn(1.5f);

        for (boolean root : new boolean[]{true, false}) {
            when(source.isRoot()).thenReturn(root);
            for (boolean compact : new boolean[]{true, false}) {
                when(source.isAutoCompactLayoutEnabled()).thenReturn(compact);
                EdgeView edge = branch(EdgeStyle.EDGESTYLE_SHARP_BEZIER);

                BufferedImage image = paint(edge::paint);

                assertThat(edge.getShapeStart()).isEqualTo(new Point(60, 100));
                assertThat(edge.getEnd()).isEqualTo(new Point(360, 115));
                assertThat(image.getRGB(232, 104)).isNotZero();
                assertThat(image.getRGB(360, 115)).isNotZero();
                assertThat(image.getRGB(0, 75, image.getWidth(), 1, null, 0, image.getWidth()))
                        .as("above parent: root=%s, compact=%s", root, compact).containsOnly(0);
            }
        }
    }

    @Test
    public void sharpBezierConnectorHitsFollowThePaintedBend() {
        placeSource(NodeStyleShape.rectangle, 10, 40, 100, 40);
        placeForkTarget(124, 232, 40, 3);
        when(target.getEdgeWidth()).thenReturn(5);
        EdgeLinkView connector = connector(EdgeStyle.EDGESTYLE_SHARP_BEZIER);
        Point constrainedBend = new Point(113, 181);
        Point oldBend = new Point(94, 181);

        assertThat(connector.detectCollision(constrainedBend, false)).isTrue();
        assertThat(connector.detectCollision(oldBend, false)).isFalse();

        BufferedImage image = paint(connector::paint);

        assertThat(image.getRGB(constrainedBend.x, constrainedBend.y)).isNotZero();
        assertThat(image.getRGB(oldBend.x, oldBend.y)).isZero();
        assertThat(connector.detectCollision(constrainedBend, false)).isTrue();
        assertThat(connector.detectCollision(oldBend, false)).isFalse();
    }

    @Test
    public void sharpEdgesMeetAnUnderlineOnePixelBelowTheParentCenter() {
        placeSource(NodeStyleShape.rectangle, 10, 50, 100, 40);
        placeForkTarget(260, 34, 40, 5);
        when(target.getEdgeWidth()).thenReturn(16);

        for (EdgeStyle style : SHARP_STYLES) {
            EdgeView edge = branch(style);

            BufferedImage paintedEdge = paint(edge::paint);

            assertThat(edge.getShapeStart()).as("%s start", style).isEqualTo(new Point(60, 70));
            assertThat(edge.getEnd()).as("%s end", style).isEqualTo(new Point(260, 71));
            assertThat(paintedEdge.getRGB(259, 73)).as("%s at bottom of underline", style).isEqualTo(Color.BLACK.getRGB());
            assertThat(paintedEdge.getRGB(259, 68)).as("%s above underline", style).isZero();
        }
    }

    @Test
    public void wideSharpEdgesKeepTheirBasesInsideRoundedAndHexagonalNodes() {
        NodeStyleShape[] sourceShapes = {NodeStyleShape.oval, NodeStyleShape.bubble,
                NodeStyleShape.wide_hexagon, NodeStyleShape.narrow_hexagon};
        placeForkTarget(220, 181, 40, 1);
        when(target.getEdgeWidth()).thenReturn(100);
        for (NodeStyleShape shape : sourceShapes) {
            placeSource(shape, 30, 30, 40, 40);
            for (EdgeStyle style : SHARP_STYLES) {
                BufferedImage edge = paint(branch(style)::paint);

                assertThat(edge.getRGB(69, 31)).as("%s outside %s at corner", style, shape).isZero();
                assertThat(edge.getRGB(60, 43)).as("%s inside %s near base", style, shape).isNotZero();
            }
        }
    }

    @Test
    public void sharpEdgeLikeConnectorsLeaveTheSourceContentUnpainted() {
        placeSource(NodeStyleShape.rectangle, 10, 50, 100, 40);
        placeForkTarget(260, 34, 40, 5);
        when(target.getEdgeWidth()).thenReturn(16);
        for (EdgeStyle style : SHARP_STYLES) {
            EdgeLinkView connector = connector(style);

            BufferedImage image = paint(graphics -> {
                graphics.setColor(Color.RED);
                graphics.fillRect(68, 62, 20, 16);
                connector.paint(graphics);
            });

            assertThat(image.getRGB(68, 62, 20, 16, null, 0, 20)).as("%s at source content", style)
                    .containsOnly(Color.RED.getRGB());
            assertThat(image.getRGB(150, 70)).as("%s outside source", style).isNotZero();
        }
    }

    @Test
    public void steepSharpEdgeLikeConnectorsPaintedInFrontDoNotCoverSourceContent() {
        placeSource(NodeStyleShape.rectangle, 10, 50, 100, 40);
        placeForkTarget(130, 148, 40, 5);
        when(target.getEdgeWidth()).thenReturn(100);
        for (EdgeStyle style : SHARP_STYLES) {
            EdgeLinkView connector = connector(style);

            BufferedImage image = paint(graphics -> {
                graphics.setColor(Color.RED);
                graphics.fillRect(68, 73, 20, 14);
                connector.paint(graphics);
            });

            assertThat(image.getRGB(68, 73, 20, 14, null, 0, 20)).as("%s at source content", style)
                    .containsOnly(Color.RED.getRGB());
            assertThat(image.getRGB(119, 120)).as("%s outside source", style).isNotZero();
            assertThat(connector.detectCollision(new Point(70, 84), false)).as("%s inside source", style).isFalse();
        }
    }

    @Test
    public void sharpLinearConnectorsPaintedBehindNodesAreNotClippedAtTheSource() {
        when(mapView.paintsConnectorsBehindNodes()).thenReturn(true);
        placeSource(NodeStyleShape.rectangle, 10, 50, 100, 40);
        placeForkTarget(130, 148, 40, 5);
        when(target.getEdgeWidth()).thenReturn(100);
        EdgeLinkView connector = connector(EdgeStyle.EDGESTYLE_SHARP_LINEAR);

        BufferedImage image = paint(connector::paint);

        assertThat(image.getRGB(70, 84)).isNotZero();
    }

    @Test
    public void sharpLinearConnectorHitDetectionIncludesItsPaintedInterior() {
        placeSource(NodeStyleShape.rectangle, 10, 50, 100, 40);
        placeForkTarget(310, 34, 40, 5);
        when(target.getEdgeWidth()).thenReturn(40);
        EdgeLinkView connector = connector(EdgeStyle.EDGESTYLE_SHARP_LINEAR);
        Point insideConnector = new Point(150, 70);
        BufferedImage image = paint(connector::paint);
        assertThat(image.getRGB(insideConnector.x, insideConnector.y)).isNotZero();

        assertThat(connector.detectCollision(insideConnector, false)).isTrue();
        assertThat(connector.detectCollision(new Point(150, 34), false)).isTrue();
        assertThat(connector.detectCollision(new Point(150, 15), false)).isFalse();
    }

    private NodeView node(String text) {
        NodeView view = mock(NodeView.class);
        when(view.getNode()).thenReturn(new NodeModel(text, null));
        when(view.getMap()).thenReturn(mapView);
        when(view.getChildNodesAlignment()).thenReturn(ChildNodesAlignment.NOT_SET);
        when(view.layoutOrientation()).thenReturn(LayoutOrientation.TOP_TO_BOTTOM);
        when(view.getEdgeColor()).thenReturn(Color.BLACK);
        when(view.getEdgeDash()).thenReturn(Dash.SOLID);
        return view;
    }

    private MainView mainView(NodeView node, int borderWidth) {
        MainView view = new MainView() {
            @Override
            public NodeView getNodeView() {
                return node;
            }
        };
        NodeModel model = node.getNode();
        when(nodeStyles.getBorderWidthMatchesEdgeWidth(model, null)).thenReturn(false);
        when(nodeStyles.getBorderWidth(model, null)).thenReturn(new Quantity<>(borderWidth, LengthUnit.px));
        when(nodeStyles.getBorderDashMatchesEdgeDash(model, null)).thenReturn(true);
        when(nodeStyles.getBorderColorMatchesEdgeColor(model, null)).thenReturn(true);
        when(node.getMainView()).thenReturn(view);
        view.updateBorder(node);
        return view;
    }

    private void placeSource(NodeStyleShape shape, int x, int y, int width, int height) {
        MainView view = mainView(source, 1);
        NodeGeometryModel geometry = NodeGeometryModel.NULL_SHAPE.withShape(shape).withUniform(true);
        MainViewPainter painter;
        switch (shape) {
            case oval: painter = new OvalPainter(view, geometry); break;
            case bubble: painter = new BubblePainter(view, geometry); break;
            case wide_hexagon: painter = new WideHexagonPainter(view, geometry); break;
            case narrow_hexagon: painter = new NarrowHexagonPainter(view, geometry); break;
            case rectangle: painter = new RectanglePainter(view, geometry); break;
            default: throw new AssertionError(shape);
        }
        view.setPainter(painter);
        view.setBoundsDefault(x, y, width, height);
    }

    private ForkPainter placeForkTarget(int x, int y, int height, int borderWidth) {
        MainView view = mainView(target, borderWidth);
        ForkPainter painter = new ForkPainter(view);
        view.setPainter(painter);
        view.setBoundsDefault(x, y, CHILD_WIDTH, height);
        return painter;
    }

    private EdgeView branch(EdgeStyle style) {
        when(target.getEdgeStyle()).thenReturn(style);
        return EdgeViewFactory.getInstance().getEdge(source, target, mapView, false);
    }

    private EdgeLinkView connector(EdgeStyle style) {
        when(target.getEdgeStyle()).thenReturn(style);
        ConnectorModel connector = mock(ConnectorModel.class);
        LinkController links = mock(LinkController.class);
        when(mode.getExtension(LinkController.class)).thenReturn(links);
        when(links.getShape(connector)).thenReturn(ConnectorShape.EDGE_LIKE);
        return new EdgeLinkView(connector, mode, source, target);
    }

    private BufferedImage paint(Consumer<Graphics2D> draw) {
        return paint(draw, RenderingHints.VALUE_ANTIALIAS_OFF);
    }

    private BufferedImage paint(Consumer<Graphics2D> draw, Object antialiasing) {
        BufferedImage image = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, antialiasing);
            draw.accept(graphics);
        } finally {
            graphics.dispose();
        }
        return image;
    }

    private int[] column(BufferedImage image, int x) {
        return IntStream.range(0, image.getHeight()).map(y -> image.getRGB(x, y)).toArray();
    }
}
