package org.freeplane.view.swing.map.edge;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.freeplane.view.swing.map.MainView.ConnectorLocation;
import org.junit.Test;

public class SharpEdgeBaseTest {
    @Test
    public void compactBasesAreParallelToTheParentSide() {
        Shape rectangle = new Rectangle2D.Float(-50, -20, 100, 40);
        for (int sign : new int[]{-1, 1}) {
            ConnectorLocation side = sign < 0 ? ConnectorLocation.LEFT : ConnectorLocation.RIGHT;
            Point2D.Float start = new Point2D.Float(sign * 49, 0);
            Point2D.Float child = new Point2D.Float(sign * 100, 75);
            assertThat(SharpEdgeBase.startOffset(start, child, 8, rectangle, 0, side))
                    .isEqualTo(new Point2D.Float(0, sign * 8));
            Point2D.Float wide = SharpEdgeBase.startOffset(start, child, 100, rectangle, 0.5f, side);
            assertThat(wide.x).isZero();
            assertThat(sign * wide.y).isBetween(19.48f, 19.5f);

            ConnectorLocation verticalSide = sign < 0 ? ConnectorLocation.TOP : ConnectorLocation.BOTTOM;
            Point2D.Float verticalStart = new Point2D.Float(0, sign * 19);
            Point2D.Float verticalChild = new Point2D.Float(75, sign * 100);
            Point2D.Float vertical = SharpEdgeBase.startOffset(verticalStart, verticalChild, 100, rectangle, 0, verticalSide);
            assertThat(vertical.y).isZero();
            assertThat(-sign * vertical.x).isBetween(49.98f, 50f);
        }

        Shape oval = new Ellipse2D.Float(-50, -20, 100, 40);
        Point2D.Float offset = SharpEdgeBase.startOffset(new Point2D.Float(49, 0), new Point2D.Float(100, 75),
                100, oval, 0.5f, ConnectorLocation.RIGHT);
        assertThat(offset.x).isZero();
        assertThat(offset.y).isBetween(2.3f, 2.33f);
    }

	@Test
	public void endsAsPointWhenBorderIsOnePixel() {
		assertThat(SharpEdgeBase.endHalfWidth(1f)).isZero();
	}

	@Test
	public void compensatesOutlineStrokeForThickerBorders() {
		assertThat(SharpEdgeBase.endHalfWidth(2f)).isEqualTo(0.5f);
		assertThat(SharpEdgeBase.endHalfWidth(5f)).isEqualTo(2f);
	}

	@Test
	public void neverGoesNegative() {
		assertThat(SharpEdgeBase.endHalfWidth(0f)).isZero();
	}
}
