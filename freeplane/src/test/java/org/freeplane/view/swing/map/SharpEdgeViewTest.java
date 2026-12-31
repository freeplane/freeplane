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
import org.freeplane.api.ChildrenSides;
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
    public void compactSharpEdgesClearSiblingTextAndAttributes() {
        when(target.getEdgeWidth()).thenReturn(12);
        for (boolean childrenBelow : new boolean[]{false, true}) {
            when(source.usesHorizontalLayout()).thenReturn(childrenBelow);
            when(source.layoutOrientation()).thenReturn(childrenBelow
                    ? LayoutOrientation.LEFT_TO_RIGHT : LayoutOrientation.TOP_TO_BOTTOM);
            if (childrenBelow) {
                placeSource(NodeStyleShape.fork, 38, 7, 30, 270);
                placeForkTarget(165, 311, 40, 3);
            } else {
                placeSource(NodeStyleShape.fork, 7, 38, 270, 30);
                placeForkTarget(311, 152, 40, 3);
            }
            for (EdgeStyle style : SHARP_STYLES) {
                boolean bezier = style == EdgeStyle.EDGESTYLE_SHARP_BEZIER;
                Point oldPath = bezier ? orientedPoint(215, 132, childrenBelow) : orientedPoint(226, 122, childrenBelow);
                Point newPath = orientedPoint(bezier ? 286 : 293, 122, childrenBelow);
                when(source.isAutoCompactLayoutEnabled()).thenReturn(false);
                BufferedImage original = paint(branch(style)::paint);
                assertThat(original.getRGB(oldPath.x, oldPath.y)).as("center start, %s", style).isNotZero();

                when(source.isAutoCompactLayoutEnabled()).thenReturn(true);
                EdgeView edge = branch(style);
                assertThat(edge.detectCollision(newPath)).isTrue();
                assertThat(edge.detectCollision(oldPath)).isFalse();
                BufferedImage image = paint(edge::paint);

                assertThat(edge.getShapeStart()).isEqualTo(orientedPoint(276, 53, childrenBelow));
                assertThat(image.getRGB(newPath.x, newPath.y)).isNotZero();
                assertThat(image.getRGB(edge.getEnd().x, edge.getEnd().y)).isNotZero();
                assertThat(edge.detectCollision(newPath)).isTrue();
                assertThat(edge.detectCollision(oldPath)).isFalse();
                assertNoPaint(image, childrenBelow, 14, 83, 240, 23, "Key Phenomena");
                assertNoPaint(image, childrenBelow, 14, 106, 240, 13, "attributes");
                assertNoPaint(image, childrenBelow, 14, 120, 261, 22, "Mathematical Framework");
            }
        }
    }

    private static Point orientedPoint(int x, int y, boolean childrenBelow) {
        return childrenBelow ? new Point(y, x) : new Point(x, y);
    }

    private static void assertNoPaint(BufferedImage image, boolean childrenBelow, int x, int y,
            int width, int height, String area) {
        Point corner = orientedPoint(x, y, childrenBelow);
        int w = childrenBelow ? height : width;
        int h = childrenBelow ? width : height;
        assertThat(image.getRGB(corner.x, corner.y, w, h, null, 0, w)).as(area).containsOnly(0);
    }

    @Test
    public void compactSharpEdgesShareOneStartPerParentSide() {
        placeSource(NodeStyleShape.fork, 150, 140, 100, 40);
        when(target.getEdgeWidth()).thenReturn(5);
        for (float zoom : new float[]{1f, 1.5f}) {
            when(mapView.getZoom()).thenReturn(zoom);
            when(source.usesHorizontalLayout()).thenReturn(false);
            when(source.layoutOrientation()).thenReturn(LayoutOrientation.TOP_TO_BOTTOM);
            when(target.isTopOrLeft()).thenReturn(false);
            assertSharedStart(new Point(249, 160), new Point(275, 60), new Point(340, 230));
            when(target.isTopOrLeft()).thenReturn(true);
            assertSharedStart(new Point(151, 160), new Point(50, 60), new Point(10, 230));

            when(source.usesHorizontalLayout()).thenReturn(true);
            when(source.layoutOrientation()).thenReturn(LayoutOrientation.LEFT_TO_RIGHT);
            assertSharedStart(new Point(200, 141), new Point(70, 60), new Point(300, 10));
            when(target.isTopOrLeft()).thenReturn(false);
            assertSharedStart(new Point(200, 179), new Point(70, 210), new Point(300, 310));
        }

        when(source.usesHorizontalLayout()).thenReturn(false);
        when(source.layoutOrientation()).thenReturn(LayoutOrientation.TOP_TO_BOTTOM);
        when(source.getChildNodesAlignment()).thenReturn(ChildNodesAlignment.AFTER_PARENT);
        when(source.childrenSides()).thenReturn(ChildrenSides.BOTH_SIDES);
        assertSharedStart(new Point(200, 179), new Point(210, 220), new Point(270, 290));
    }

    private void assertSharedStart(Point expected, Point near, Point far) {
        for (Point position : new Point[]{near, far}) {
            placeForkTarget(position.x, position.y, 40, 3);
            when(target.isFree()).thenReturn(position == far);
            when(target.isFolded()).thenReturn(position == near);
            for (EdgeStyle style : SHARP_STYLES) {
                when(source.isRoot()).thenReturn(false);
                when(source.isAutoCompactLayoutEnabled()).thenReturn(false);
                EdgeView ordinary = branch(style);
                assertThat(ordinary.getShapeStart()).isEqualTo(new Point(200, 160));

                when(source.isAutoCompactLayoutEnabled()).thenReturn(true);
                EdgeView compact = branch(style);
                BufferedImage image = paint(compact::paint);
                assertThat(compact.getShapeStart()).as("%s toward %s", style, position).isEqualTo(expected);
                assertThat(compact.getEnd()).isEqualTo(ordinary.getEnd());
                assertThat(image.getRGB(expected.x - 1, expected.y - 1, 2, 2, null, 0, 2))
                        .as("%s base toward %s", style, position).contains(Color.BLACK.getRGB());

                when(source.isRoot()).thenReturn(true);
                EdgeView rootEdge = branch(style);
                assertThat(rootEdge.getShapeStart()).isEqualTo(ordinary.getShapeStart());
                assertThat(rootEdge.getEnd()).isEqualTo(ordinary.getEnd());
            }
        }
    }

    @Test
    public void sharpEdgesUseTheSideFacingTheChildEndpoint() {
        placeSource(NodeStyleShape.rectangle, 150, 80, 100, 40);
        when(source.isAutoCompactLayoutEnabled()).thenReturn(true);
        when(source.layoutOrientation()).thenReturn(LayoutOrientation.LEFT_TO_RIGHT);
        when(source.usesHorizontalLayout()).thenReturn(true);
        for (EdgeStyle style : SHARP_STYLES) {
            when(target.isTopOrLeft()).thenReturn(false);
            placeForkTarget(335, 115, 40, 3);
            assertThat(branch(style).getShapeStart()).isEqualTo(new Point(248, 100));
            placeForkTarget(335, 125, 40, 3);
            assertThat(branch(style).getShapeStart()).isEqualTo(new Point(200, 118));

            when(target.isTopOrLeft()).thenReturn(true);
            placeForkTarget(10, 45, 40, 3);
            assertThat(branch(style).getShapeStart()).isEqualTo(new Point(151, 100));
            placeForkTarget(10, 35, 40, 3);
            assertThat(branch(style).getShapeStart()).isEqualTo(new Point(200, 81));
        }
    }

    @Test
    public void wideCompactSharpEdgesStayInsideTheParentAtTheBase() {
        when(source.isAutoCompactLayoutEnabled()).thenReturn(true);
        when(target.getEdgeWidth()).thenReturn(100);
        placeForkTarget(260, 12, 40, 3);
        for (NodeStyleShape shape : new NodeStyleShape[]{NodeStyleShape.rectangle, NodeStyleShape.oval,
                NodeStyleShape.bubble, NodeStyleShape.wide_hexagon, NodeStyleShape.narrow_hexagon}) {
            placeSource(shape, 30, 30, 41, 41);
            for (EdgeStyle style : SHARP_STYLES) {
                EdgeView edge = branch(style);
                Point start = edge.getShapeStart();
                BufferedImage image = paint(edge::paint);
                assertThat(start).as("%s on %s", style, shape).isEqualTo(new Point(69, 50));
                assertThat(image.getRGB(100, 50)).as("%s from %s", style, shape).isNotZero();
                for (int y = 0; y < 100; y++) {
                    if (image.getRGB(start.x, y) != 0)
                        assertThat(source.getMainView().getPaintedShape().intersects(start.x - 30, y - 30, 1, 1))
                                .as("%s base on %s at y=%s", style, shape, y).isTrue();
                }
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

                boolean shifted = compact && !root;
                assertThat(edge.getShapeStart()).isEqualTo(new Point(shifted ? 108 : 60, 100));
                assertThat(edge.getEnd()).isEqualTo(new Point(360, 115));
                assertThat(image.getRGB(232, shifted ? 101 : 104)).isNotZero();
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
        for (boolean compact : new boolean[]{false, true}) {
            when(source.isAutoCompactLayoutEnabled()).thenReturn(compact);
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
        when(view.getParent()).thenReturn(mapView);
        when(view.getChildNodesAlignment()).thenReturn(ChildNodesAlignment.NOT_SET);
        when(view.layoutOrientation()).thenReturn(LayoutOrientation.TOP_TO_BOTTOM);
        when(view.getEdgeColor()).thenReturn(Color.BLACK);
        when(view.getEdgeDash()).thenReturn(Dash.SOLID);
        return view;
    }

    private MainView mainView(NodeView node, int borderWidth) {
        MainView view = new MainView() {
            @Override
            public NodeView getParent() {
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
            case fork: painter = new ForkPainter(view); break;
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
        BufferedImage image = new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB);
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
