package org.freeplane.view.swing.map.edge;

import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;

import org.freeplane.view.swing.map.MainView.ConnectorLocation;

class SharpLinearGeometry {
	private static final float JOIN_LENGTH_BEFORE_CHILD = 1f;

	private final Point2D.Float start;
	private final Point2D.Float end;
	private final Point2D.Float startOffset;
	private final int endDirectionX;
	private final int endDirectionY;
	private final float endHalfWidth;

	SharpLinearGeometry(Point2D.Float start, Point2D.Float end, int endDirectionX, int endDirectionY,
			float startHalfWidth, float endHalfWidth, Shape sourceShape, ConnectorLocation compactStartSide) {
		this.start = start;
		this.end = end;
		this.endDirectionX = endDirectionX;
		this.endDirectionY = endDirectionY;
		this.endHalfWidth = endHalfWidth;
		this.startOffset = SharpEdgeBase.startOffset(start, end, startHalfWidth, sourceShape, 0, compactStartSide);
	}

	Path2D shape() {
		final Path2D.Float path = new Path2D.Float();
		final float endOffsetX = endDirectionY * endHalfWidth;
		final float endOffsetY = -endDirectionX * endHalfWidth;
		final float joinX = end.x + endDirectionX * JOIN_LENGTH_BEFORE_CHILD;
		final float joinY = end.y + endDirectionY * JOIN_LENGTH_BEFORE_CHILD;
		path.moveTo(start.x - startOffset.x, start.y - startOffset.y);
		path.lineTo(joinX - endOffsetX, joinY - endOffsetY);
		SharpEdgeBase.appendEnd(path, joinX - endOffsetX, joinY - endOffsetY,
				joinX + endOffsetX, joinY + endOffsetY, endDirectionX, endDirectionY,
				JOIN_LENGTH_BEFORE_CHILD + SharpEdgeBase.END_OVERLAP);
		path.lineTo(start.x + startOffset.x, start.y + startOffset.y);
		path.closePath();
		return path;
	}
}
