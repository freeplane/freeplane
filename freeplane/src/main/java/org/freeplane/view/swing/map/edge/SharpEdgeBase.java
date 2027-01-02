package org.freeplane.view.swing.map.edge;

import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

import org.freeplane.view.swing.map.MainView.ConnectorLocation;

class SharpEdgeBase {
	static final float END_OVERLAP = 1f;
	static final float OUTLINE_STROKE = 1f;
	private static final double BASE_WIDTH_PRECISION = 1.0 / 64;

	static float endHalfWidth(float borderWidth) {
		return Math.max(0f, (borderWidth - OUTLINE_STROKE) / 2);
	}

	static Point2D.Float startOffset(Point2D.Float start, Point2D.Float end, float requestedHalfWidth,
            Shape sourceShape, float outlineRadius, ConnectorLocation compactStartSide) {
        final double nx;
        final double ny;
        if (compactStartSide != null && compactStartSide != ConnectorLocation.CENTER) {
            int[] outward = direction(compactStartSide);
            nx = -outward[1];
            ny = outward[0];
        }
        else {
            float dx = end.x - start.x;
            float dy = end.y - start.y;
            double length = Math.hypot(dx, dy);
            nx = length == 0 ? 0 : -dy / length;
            ny = length == 0 ? 1 : dx / length;
        }
        double halfWidth = clampedHalfWidth(start, nx, ny, requestedHalfWidth, sourceShape, outlineRadius);
        return new Point2D.Float((float) (nx * halfWidth), (float) (ny * halfWidth));
	}

	private static double clampedHalfWidth(Point2D.Float start, double nx, double ny, float requested,
			Shape sourceShape, float outlineRadius) {
		if (sourceShape == null || containsBase(sourceShape, start, nx, ny, requested, outlineRadius))
			return requested;
		double inside = 0;
		double outside = requested;
		while (outside - inside > BASE_WIDTH_PRECISION) {
			final double halfWidth = (inside + outside) / 2;
			if (containsBase(sourceShape, start, nx, ny, halfWidth, outlineRadius))
				inside = halfWidth;
			else
				outside = halfWidth;
		}
		return inside;
	}

	private static boolean containsBase(Shape shape, Point2D.Float center, double nx, double ny, double halfWidth,
			float outlineRadius) {
		return contains(shape, center.x - nx * halfWidth, center.y - ny * halfWidth, outlineRadius)
				&& contains(shape, center.x + nx * halfWidth, center.y + ny * halfWidth, outlineRadius);
	}

	private static boolean contains(Shape shape, double x, double y, float outlineRadius) {
		return outlineRadius == 0 ? shape.contains(x, y)
				: shape.contains(x - outlineRadius, y - outlineRadius, 2 * outlineRadius, 2 * outlineRadius);
	}

	static void appendEnd(Path2D path, float minusX, float minusY, float plusX, float plusY,
			int outwardX, int outwardY, float length) {
		if (outwardX != 0 || outwardY != 0) {
			final float dx = -outwardX * length;
			final float dy = -outwardY * length;
			path.lineTo(minusX + dx, minusY + dy);
			path.lineTo(plusX + dx, plusY + dy);
		}
		path.lineTo(plusX, plusY);
	}

	static int[] direction(ConnectorLocation location) {
		if (location == null)
			return new int[] { 0, 0 };
		switch (location) {
		case LEFT:
			return new int[] { -1, 0 };
		case RIGHT:
			return new int[] { 1, 0 };
		case TOP:
			return new int[] { 0, -1 };
		case BOTTOM:
			return new int[] { 0, 1 };
		default:
			return new int[] { 0, 0 };
		}
	}
}
