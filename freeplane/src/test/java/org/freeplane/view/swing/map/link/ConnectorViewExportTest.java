package org.freeplane.view.swing.map.link;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.geom.PathIterator;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.link.ConnectorArrows;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewTitleTestSupport;
import org.freeplane.view.swing.map.NodeView;
import org.junit.Before;
import org.junit.Test;

public class ConnectorViewExportTest extends MapViewTitleTestSupport {
    private MapView mapView;
    private NodeView source;
    private NodeView target;
    private ConnectorModel connector;
    private LinkController links;

    @Before
    public void prepareConnector() {
        MapModel map = newMap();
        NodeModel targetNode = new NodeModel("target", map);
        map.getRootNode().insert(targetNode);
        connector = new ConnectorModel(map.getRootNode(), "target");
        connector.setStartInclination(new Point(60, 20));
        connector.setEndInclination(new Point(70, -30));
        mapView = mock(MapView.class);
        when(mapView.getModeController()).thenReturn(mode);
        when(mapView.getZoom()).thenReturn(1f);
        when(mapView.getZoomed(anyInt())).thenAnswer(call -> call.getArgument(0));
        source = endpoint(map.getRootNode(), new Point(10, 20));
        target = endpoint(targetNode, new Point(250, 130));
        links = mock(LinkController.class);
        when(mode.getExtension(LinkController.class)).thenReturn(links);
        when(links.getColor(connector)).thenReturn(Color.BLUE);
        when(links.getOpacity(connector)).thenReturn(128);
        when(links.getWidth(connector)).thenReturn(3);
        when(links.getDashArray(connector)).thenReturn(new int[]{4, 7});
        when(links.getShape(connector)).thenReturn(ConnectorShape.CUBIC_CURVE);
        ConnectorArrows arrows = ConnectorArrows.BOTH;
        when(links.getArrows(connector)).thenReturn(arrows);
    }

    @Test
    public void capturesCompleteCubicGeometryWithoutChangingVisibility() {
        for (boolean showsLines : new boolean[]{false, true}) {
            when(mapView.showsConnectorLines(false)).thenReturn(showsLines);
            ConnectorView normal = new ConnectorView(connector, source, target, Color.WHITE);
            paint(normal);
            if (showsLines)
                assertThat(normal.getArrowLinkCurve()).isNotNull();
            else
                assertThat(normal.getArrowLinkCurve()).isNull();

            ConnectorView capture = new ConnectorView(connector, source, target, Color.WHITE, true);
            paint(capture);
            ConnectorView.ExportGeometry geometry = capture.getExportGeometry();

            PathIterator path = geometry.path.getPathIterator(null);
            assertSegment(path, PathIterator.SEG_MOVETO, 10, 20);
            assertSegment(path, PathIterator.SEG_CUBICTO, 70, 40, 320, 100, 250, 130);
            assertThat(path.isDone()).isTrue();
            assertThat(arrowTip(geometry.sourceArrow)).isEqualTo(new Point(10, 20));
            assertThat(arrowTip(geometry.targetArrow)).isEqualTo(new Point(250, 130));
            assertThat(geometry.stroke.getLineWidth()).isEqualTo(3);
            assertThat(geometry.stroke.getDashArray()).containsExactly(
                    4f * UITools.FONT_SCALE_FACTOR, 7f * UITools.FONT_SCALE_FACTOR);
            assertThat(mapView.showsConnectorLines(false)).isEqualTo(showsLines);
        }
        verify(mapView, never()).putClientProperty(any(), any());
        assertThat(connector.getStartInclination()).isEqualTo(new Point(60, 20));
        assertThat(connector.getEndInclination()).isEqualTo(new Point(70, -30));
    }

    @Test
    public void returnsDetachedConnectorGeometry() {
        for (NodeView end : new NodeView[]{target, source}) {
            ConnectorView capture = new ConnectorView(connector, source, end, Color.WHITE, true);
            paint(capture);
            ConnectorView.ExportGeometry original = capture.getExportGeometry();
            Point sourceTip = arrowTip(original.sourceArrow);
            Point targetTip = arrowTip(original.targetArrow);

            original.path.reset();
            original.sourceArrow.translate(123, 456);
            original.targetArrow.translate(456, 123);

            ConnectorView.ExportGeometry next = capture.getExportGeometry();
            assertSegment(next.path.getPathIterator(null), PathIterator.SEG_MOVETO, 10, 20);
            assertThat(arrowTip(next.sourceArrow)).isEqualTo(sourceTip);
            assertThat(arrowTip(next.targetArrow)).isEqualTo(targetTip);
            assertThat(connector.getStartInclination()).isEqualTo(new Point(60, 20));
            assertThat(connector.getEndInclination()).isEqualTo(new Point(70, -30));
        }
    }

    @Test
    public void capturesTheFarAnchorOfALineSelfConnector() {
        when(links.getShape(connector)).thenReturn(ConnectorShape.LINE);
        ConnectorView capture = new ConnectorView(connector, source, source, Color.WHITE, true);

        paint(capture);

        ConnectorView.ExportGeometry geometry = capture.getExportGeometry();
        PathIterator path = geometry.path.getPathIterator(null);
        assertSegment(path, PathIterator.SEG_MOVETO, 10, 20);
        assertSegment(path, PathIterator.SEG_LINETO, 70, 40);
        assertThat(path.isDone()).isTrue();
        assertThat(arrowTip(geometry.sourceArrow)).isEqualTo(new Point(10, 20));
        assertThat(arrowTip(geometry.targetArrow)).isEqualTo(new Point(70, 40));
    }

    @Test
    public void capturesLinearPathBendsAndThePaintedArrowEnd() {
        when(links.getShape(connector)).thenReturn(ConnectorShape.LINEAR_PATH);
        connector.setStartInclination(new Point(0, 0));
        ConnectorView capture = new ConnectorView(connector, source, target, Color.WHITE, true);

        paint(capture);

        ConnectorView.ExportGeometry geometry = capture.getExportGeometry();
        PathIterator path = geometry.path.getPathIterator(null);
        assertSegment(path, PathIterator.SEG_MOVETO, 10, 20);
        assertSegment(path, PathIterator.SEG_LINETO, 10, 20);
        assertSegment(path, PathIterator.SEG_LINETO, 320, 100);
        assertSegment(path, PathIterator.SEG_LINETO, 250, 130);
        assertThat(path.isDone()).isTrue();
        assertThat(geometry.sourceArrow).isNull();
        assertThat(arrowTip(geometry.targetArrow)).isEqualTo(new Point(250, 130));
    }

    private void assertSegment(PathIterator path, int type, double... expected) {
        double[] coords = new double[6];
        assertThat(path.currentSegment(coords)).isEqualTo(type);
        assertThat(Arrays.copyOf(coords, expected.length)).containsExactly(expected);
        path.next();
    }

    private static Point arrowTip(Polygon arrow) {
        return new Point(arrow.xpoints[0], arrow.ypoints[0]);
    }

    private NodeView endpoint(NodeModel node, Point point) {
        NodeView view = mock(NodeView.class);
        when(view.getNode()).thenReturn(node);
        when(view.getMap()).thenReturn(mapView);
        when(view.isContentVisible()).thenReturn(true);
        when(view.getLinkPoint(any(Point.class))).thenAnswer(call -> new Point(point));
        return view;
    }

    private void paint(ConnectorView view) {
        Graphics2D graphics = new BufferedImage(400, 200, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try {
            view.paint(graphics);
        } finally {
            graphics.dispose();
        }
    }
}
