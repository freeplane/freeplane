package org.freeplane.view.swing.map.edge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

import java.awt.geom.CubicCurve2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import org.freeplane.view.swing.map.MainView.ConnectorLocation;
import org.junit.Test;

public class SharpBezierGeometryTest {
	private static SharpBezierGeometry geometry(float startX, float startY, float endX, float endY, float startHalf,
	                                            float endHalf) {
		final Point2D.Float start = new Point2D.Float(startX, startY);
		return new SharpBezierGeometry(start, new Point2D.Float(endX, endY), -1, 0, startHalf, endHalf, 12f, null, null);
	}

	private static int thicknessAt(GeneralPath shape, float x, float fromY, float toY) {
		int count = 0;
		for (float y = fromY; y <= toY; y += 0.25f)
			if (shape.contains(x, y))
				count++;
		return Math.round(count * 0.25f);
	}

    @Test
    public void compactCurvesLeavePerpendicularToTheParentSide() {
        for (int sign : new int[]{-1, 1}) {
            ConnectorLocation horizontal = sign < 0 ? ConnectorLocation.LEFT : ConnectorLocation.RIGHT;
            SharpBezierGeometry sideways = new SharpBezierGeometry(new Point2D.Float(1276, 703),
                    new Point2D.Float(1276 + sign * 35, 840), -sign, 0, 13, 1, 12, null, horizontal);
            for (CubicCurve2D.Float curve : bordersAndCenterLine(sideways)) {
                assertThat(curve.ctrlx1).isEqualTo(1276f + sign * 7);
                assertThat(curve.ctrly1).isEqualTo(curve.y1);
                assertThat(curve.ctrlx2).isEqualTo(curve.ctrlx1);
                assertThat(curve.ctrly2).isEqualTo(curve.y2);
            }
            assertThat(centerLine(sideways).getCtrlP2()).isEqualTo(new Point2D.Float(1276 + sign * 7, 840));

            ConnectorLocation vertical = sign < 0 ? ConnectorLocation.TOP : ConnectorLocation.BOTTOM;
            SharpBezierGeometry upright = new SharpBezierGeometry(new Point2D.Float(703, 1276),
                    new Point2D.Float(840, 1276 + sign * 35), 0, -sign, 13, 1, 12, null, vertical);
            for (CubicCurve2D.Float curve : bordersAndCenterLine(upright)) {
                assertThat(curve.ctrly1).isEqualTo(1276f + sign * 7);
                assertThat(curve.ctrlx1).isEqualTo(curve.x1);
                assertThat(curve.ctrly2).isEqualTo(curve.ctrly1);
                assertThat(curve.ctrlx2).isEqualTo(curve.x2);
            }
        }

        for (int gap : new int[]{0, 10}) {
            SharpBezierGeometry shortEdge = new SharpBezierGeometry(new Point2D.Float(), new Point2D.Float(gap, 5),
                    -1, 0, 2, 1, 12, null, ConnectorLocation.RIGHT);
            assertThat(centerLine(shortEdge).ctrlx2).isEqualTo(gap * 0.2f);
        }
        SharpBezierGeometry corner = new SharpBezierGeometry(new Point2D.Float(), new Point2D.Float(100, 10),
                0, -1, 2, 1, 12, null, ConnectorLocation.RIGHT);
        for (CubicCurve2D.Float curve : bordersAndCenterLine(corner)) {
            assertThat(curve.ctrlx1).isEqualTo(curve.x2 * 0.2f);
            assertThat(curve.ctrly1).isEqualTo(curve.y1);
            assertThat(curve.ctrly2).isEqualTo(curve.y1);
        }
    }

    @Test
    public void longEdgesBendTowardTheChildWithoutTurningBack() {
        Point2D.Float start = new Point2D.Float(644, 733);
        for (int direction : new int[]{-1, 1}) {
            for (int across : new int[]{-994, 994}) {
                Point2D.Float end = new Point2D.Float(start.x + across, start.y + direction * 50);
                SharpBezierGeometry edge = new SharpBezierGeometry(start, end, 0, -direction, 13.5f, 0.5f, 12f, null, null);
                SharpBezierGeometry transposed = new SharpBezierGeometry(new Point2D.Float(start.y, start.x),
                        new Point2D.Float(end.y, end.x), -direction, 0, 13.5f, 0.5f, 12f, null, null);

                assertThat(centerLine(edge).ctrly1).isEqualTo(direction > 0 ? 743f : 723f);
                for (CubicCurve2D.Float curve : bordersAndCenterLine(edge)) {
                    assertFirstControlPoint(curve);
                    assertThat(curve.ctrly2).isEqualTo(curve.ctrly1);
                    assertThat(curve.ctrlx2).isEqualTo(curve.x2);
                }
                for (CubicCurve2D.Float curve : bordersAndCenterLine(transposed)) {
                    assertFirstControlPoint(curve);
                    assertThat(curve.ctrlx2).isEqualTo(curve.ctrlx1);
                    assertThat(curve.ctrly2).isEqualTo(curve.y2);
                }
            }
        }
    }

    @Test
    public void shortEdgesLimitTheMinimumBendToTheAvailableSpace() {
        CubicCurve2D.Float straight = centerLine(geometry(0, 0, 10, 0, 2, 0.5f));
        assertThat(straight.x2 - straight.ctrlx2).isEqualTo(8f);

        CubicCurve2D.Float zeroGap = centerLine(geometry(0, 0, 0, 10, 2, 0.5f));
        assertThat(zeroGap.ctrlx2).isEqualTo(zeroGap.x2);

        SharpBezierGeometry wide = geometry(0, 0, 10, 30, 15, 0.5f);
        CubicCurve2D.Float beyondTarget = curvesFromStartToEnd(wide.shape()).get(0);
        assertThat(beyondTarget.x1).isGreaterThan(beyondTarget.x2);
        assertThat(beyondTarget.ctrlx2).isEqualTo(beyondTarget.x2);
    }

    @Test
    public void eachCurveKeepsItsBendWhenItFits() {
        CubicCurve2D.Float longSpan = centerLine(geometry(0, 0, 200, 0, 10, 0.5f));
        CubicCurve2D.Float shortSpan = centerLine(geometry(0, 0, 30, 0, 10, 0.5f));
        assertThat(longSpan.x2 - longSpan.ctrlx2).isEqualTo(60f);
        assertThat(shortSpan.x2 - shortSpan.ctrlx2).isEqualTo(12f);

        SharpBezierGeometry diagonal = geometry(0, 0, 90, 200, 15, 0.5f);
        List<CubicCurve2D.Float> borders = curvesFromStartToEnd(diagonal.shape());
        assertThat(borders.get(0).x1).isPositive();
        assertThat(borders.get(0).ctrlx2).isEqualTo(borders.get(0).ctrlx1);
        assertProportionalBend(borders.get(1));
        assertProportionalBend(centerLine(diagonal));

        SharpBezierGeometry noDirection = new SharpBezierGeometry(new Point2D.Float(),
                new Point2D.Float(10, 20), 0, 0, 2, 0.5f, 12f, null, null);
        CubicCurve2D.Float center = centerLine(noDirection);
        assertThat(center.getCtrlP2()).isEqualTo(center.getP2());
    }

    private static void assertFirstControlPoint(CubicCurve2D.Float curve) {
        assertThat(curve.ctrlx1).isCloseTo(curve.x1 + (curve.x2 - curve.x1) * 0.2f, offset(0.001f));
        assertThat(curve.ctrly1).isCloseTo(curve.y1 + (curve.y2 - curve.y1) * 0.2f, offset(0.001f));
    }

    private static void assertProportionalBend(CubicCurve2D.Float curve) {
        double length = curve.getP1().distance(curve.getP2());
        assertThat(curve.x2 - curve.ctrlx2).isCloseTo((float) (length * 0.3), offset(0.001f));
    }

    private static List<CubicCurve2D.Float> bordersAndCenterLine(SharpBezierGeometry edge) {
        List<CubicCurve2D.Float> curves = curvesFromStartToEnd(edge.shape());
        assertThat(curves).hasSize(2);
        curves.add(centerLine(edge));
        return curves;
    }

    private static CubicCurve2D.Float centerLine(SharpBezierGeometry edge) {
        return curvesFromStartToEnd(edge.centerLine()).get(0);
    }

    private static List<CubicCurve2D.Float> curvesFromStartToEnd(Path2D path) {
        List<CubicCurve2D.Float> curves = new ArrayList<>();
        float[] p = new float[6];
        float x = 0;
        float y = 0;
        for (PathIterator it = path.getPathIterator(null); !it.isDone(); it.next()) {
            int segment = it.currentSegment(p);
            if (segment == PathIterator.SEG_MOVETO || segment == PathIterator.SEG_LINETO) {
                x = p[0];
                y = p[1];
            } else if (segment == PathIterator.SEG_CUBICTO) {
                if (curves.isEmpty())
                    curves.add(new CubicCurve2D.Float(x, y, p[0], p[1], p[2], p[3], p[4], p[5]));
                else
                    curves.add(new CubicCurve2D.Float(p[4], p[5], p[2], p[3], p[0], p[1], x, y));
            }
        }
        return curves;
    }

	@Test
	public void taperNeverRegrowsOnStraightRun() {
		final GeneralPath shape = geometry(0, 0, 200, 0, 20f, 0.5f).shape();

		int previous = Integer.MAX_VALUE;
		for (int x = 2; x < 198; x += 4) {
			final int thickness = thicknessAt(shape, x, -30, 30);
			assertThat(thickness).isLessThanOrEqualTo(previous);
			previous = thickness;
		}
	}

	@Test
	public void startsWithFullWidthAndEndsWithBorderWidth() {
		final GeneralPath shape = geometry(0, 0, 200, 0, 20f, 0.5f).shape();

		assertThat(thicknessAt(shape, 1, -30, 30)).isBetween(38, 40);
		assertThat(thicknessAt(shape, 199, -30, 30)).isLessThanOrEqualTo(2);
	}

	@Test
	public void bordersStayNearStraightChordBeforeBendingAtTheEnd() {
		final GeneralPath shape = geometry(0, 0, 200, 200, 20f, 0.5f).shape();

		assertThat(shape.contains(30, 30)).isTrue();
		assertThat(shape.contains(150, 0)).isFalse();
		assertThat(shape.contains(0, 150)).isFalse();
	}

	@Test
	public void arrivesHorizontallyAtChild() {
		final GeneralPath shape = geometry(0, 0, 200, 200, 20f, 0.5f).shape();

		assertThat(thicknessAt(shape, 190, 150, 250)).isLessThanOrEqualTo(3);
		assertThat(shape.contains(190, 185)).isFalse();
	}

	@Test
	public void centerLineEndsAtTarget() {
		final Point2D end = geometry(0, 0, 200, 50, 20f, 0.5f).centerLine().getCurrentPoint();

		assertThat(end.getX()).isEqualTo(200);
		assertThat(end.getY()).isEqualTo(50);
	}

	@Test
	public void baseStaysInsideSourceNode() {
		final Point2D.Float start = new Point2D.Float(0, 0);
		final Rectangle2D sourceShape = new Rectangle2D.Float(-30, -10, 60, 20);
		final GeneralPath shape = new SharpBezierGeometry(start, new Point2D.Float(300, 300), -1, 0, 40f, 0.5f, 12f,
				sourceShape, null).shape();

		assertThat(shape.getBounds2D().getMinX()).isGreaterThanOrEqualTo(-30.5);
		assertThat(shape.getBounds2D().getMinY()).isGreaterThanOrEqualTo(-10.5);
	}

	@Test
	public void baseKeepsFullWidthWhenNodeIsLargeEnough() {
		final GeneralPath shape = geometry(0, 0, 200, 0, 20f, 0.5f).shape();

		assertThat(thicknessAt(shape, 1, -30, 30)).isBetween(38, 40);
	}
}
