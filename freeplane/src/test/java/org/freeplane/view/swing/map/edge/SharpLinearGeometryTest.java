package org.freeplane.view.swing.map.edge;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.freeplane.view.swing.map.MainView.ConnectorLocation;
import org.junit.Test;

public class SharpLinearGeometryTest {
	private static Path2D shape(float endX, float endY, float halfWidth, float nodeHalfWidth, float nodeHalfHeight) {
		return shape(endX, endY, halfWidth, 0.5f, nodeHalfWidth, nodeHalfHeight);
	}

	private static Path2D shape(float endX, float endY, float halfWidth, float endHalfWidth, float nodeHalfWidth,
	                            float nodeHalfHeight) {
		final Rectangle2D sourceShape = new Rectangle2D.Float(-nodeHalfWidth, -nodeHalfHeight, 2 * nodeHalfWidth, 2 * nodeHalfHeight);
		return new SharpLinearGeometry(new Point2D.Float(0, 0), new Point2D.Float(endX, endY), -1, 0, halfWidth,
				endHalfWidth, sourceShape, null).shape();
	}

    @Test
    public void compactEdgesRunStraightFromTheBaseToTheChildJoin() {
        for (int sign : new int[]{-1, 1}) {
            ConnectorLocation horizontal = sign < 0 ? ConnectorLocation.LEFT : ConnectorLocation.RIGHT;
            SharpLinearGeometry sideways = new SharpLinearGeometry(new Point2D.Float(), new Point2D.Float(sign * 100, 50),
                    -sign, 0, 10, 2, null, horizontal);
            assertStraightBorders(sideways.shape(), sign, false);
            ConnectorLocation vertical = sign < 0 ? ConnectorLocation.TOP : ConnectorLocation.BOTTOM;
            SharpLinearGeometry upright = new SharpLinearGeometry(new Point2D.Float(), new Point2D.Float(50, sign * 100),
                    0, -sign, 10, 2, null, vertical);
            assertStraightBorders(upright.shape(), sign, true);
        }
    }

    private static void assertStraightBorders(Path2D shape, int sign, boolean vertical) {
        PathIterator path = shape.getPathIterator(null);
        float[] point = new float[2];
        int along = vertical ? 1 : 0;
        int across = 1 - along;
        int order = vertical ? -sign : sign;
        assertThat(path.currentSegment(point)).isEqualTo(PathIterator.SEG_MOVETO);
        assertThat(point[along]).isZero();
        assertThat(point[across]).isEqualTo(-order * 10f);
        float[][] joinAndReturn = {{99, 50 - order * 2}, {101, 50 - order * 2},
                {101, 50 + order * 2}, {99, 50 + order * 2}, {0, order * 10}};
        for (float[] expected : joinAndReturn) {
            path.next();
            assertThat(path.currentSegment(point)).isEqualTo(PathIterator.SEG_LINETO);
            assertThat(point[along]).isEqualTo(sign * expected[0]);
            assertThat(point[across]).isEqualTo(expected[1]);
        }
        path.next();
        assertThat(path.currentSegment(point)).isEqualTo(PathIterator.SEG_CLOSE);
    }

	@Test
	public void baseIsCenteredOnStartAcrossTheChord() {
		final Path2D shape = shape(200, 0, 20f, 1000f, 1000f);

		assertThat(shape.contains(1, 19)).isTrue();
		assertThat(shape.contains(1, -19)).isTrue();
		assertThat(shape.contains(1, 25)).isFalse();
	}

	@Test
	public void narrowsToTheOnePixelBorderAndOverlapsItByOnePixel() {
		final Path2D shape = shape(200, 0, 20f, 1000f, 1000f);

		assertThat(shape.contains(200.5, 0.49)).isTrue();
		assertThat(shape.contains(200.5, -0.49)).isTrue();
		assertThat(shape.contains(200.5, 0.51)).isFalse();
		assertThat(shape.contains(200.5, -0.51)).isFalse();
		assertThat(shape.getBounds2D().getMaxX()).isEqualTo(201);
	}

	@Test
	public void baseCornersStayInsideSourceNode() {
		final Path2D shape = shape(300, 300, 40f, 30f, 10f);

		assertThat(shape.getBounds2D().getMinX()).isGreaterThanOrEqualTo(-30.5);
		assertThat(shape.getBounds2D().getMaxY()).isGreaterThanOrEqualTo(299);
		assertThat(shape.getBounds2D().getMaxX()).isGreaterThanOrEqualTo(299);
		assertThat(shape.getBounds2D().getMinY()).isGreaterThanOrEqualTo(-10.5);
	}

	@Test
	public void endsWithGivenThicknessAcrossTheUnderline() {
		final Path2D shape = shape(200, 0, 20f, 2f, 1000f, 1000f);

		assertThat(shape.contains(199.5, 1.5)).isTrue();
		assertThat(shape.contains(199.5, -1.5)).isTrue();
		assertThat(shape.contains(199.5, 3)).isFalse();
	}

	@Test
	public void endCapIsVerticalForSidewaysEntry() {
		final Path2D shape = shape(200, 100, 20f, 2f, 1000f, 1000f);

		assertThat(shape.contains(199.5, 101.5)).isTrue();
		assertThat(shape.contains(199.5, 98.5)).isTrue();
	}
}
