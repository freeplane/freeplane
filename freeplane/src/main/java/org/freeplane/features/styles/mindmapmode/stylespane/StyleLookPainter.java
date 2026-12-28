package org.freeplane.features.styles.mindmapmode.stylespane;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import org.freeplane.core.ui.components.UIScaler;
import org.freeplane.features.cloud.CloudShape;
import org.freeplane.features.nodestyle.NodeStyleShape;

public class StyleLookPainter {
	private final UIScaler scaler;

	public StyleLookPainter(UIScaler scaler) {
		this.scaler = scaler;
	}

	private static final float MAX_BORDER_WIDTH = 8f;

	float paintedBorderWidth(StyleLook look) {
		return Math.max(scaler.scale(1f), Math.min(look.borderWidth, scaler.scale(MAX_BORDER_WIDTH)));
	}

	public static Shape shapeIn(NodeStyleShape shape, double x, double y, double width, double height) {
		switch (shape) {
		case oval:
			return new Ellipse2D.Double(x, y, width, height);
		case rectangle:
		case fork:
			return new Rectangle2D.Double(x, y, width, height);
		case wide_hexagon:
			return hexagon(x, y, width, height, height / 2);
		case narrow_hexagon:
			return hexagon(x, y, width, height, height / 4);
		default:
			return new RoundRectangle2D.Double(x, y, width, height, height * 0.6, height * 0.6);
		}
	}

	void paintCloud(Graphics2D g, StyleLook look, Rectangle bounds) {
		if (look.cloudShape == null || bounds.isEmpty())
			return;
		final Graphics2D graphics = (Graphics2D) g.create();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			graphics.setColor(look.cloudColor);
			graphics.fill(cloudShape(look, bounds));
		}
		finally {
			graphics.dispose();
		}
	}

	private Shape cloudShape(StyleLook look, Rectangle bounds) {
		final double x = bounds.getX();
		final double right = bounds.getMaxX();
		final double top = bounds.getY();
		final double bottom = bounds.getMaxY();
		final double height = bounds.getHeight();
		final double radius = Math.min(scaler.scale(7), Math.min(bounds.width / 2., height / 2.));
		switch (look.cloudShape) {
		case RECT:
			return bounds;
		case ROUND_RECT:
			return new RoundRectangle2D.Double(x, top, bounds.width, height, 2 * radius, 2 * radius);
		default:
			final Path2D path = new Path2D.Double();
			path.moveTo(x + radius, top);
			path.lineTo(right - radius, top);
			for (int i = 0; i < 3; i++) {
				final double start = top + i * height / 3;
				final double end = top + (i + 1) * height / 3;
				final double mid = (start + end) / 2;
				if (look.cloudShape == CloudShape.ARC)
					path.quadTo(right + radius, mid, right - radius, end);
				else {
					path.lineTo(right, mid);
					path.lineTo(right - radius, end);
				}
			}
			path.lineTo(x + radius, bottom);
			path.quadTo(x, bottom, x, bottom - radius);
			path.lineTo(x, top + radius);
			path.quadTo(x, top, x + radius, top);
			path.closePath();
			return path;
		}
	}

	public int textInset(NodeStyleShape shape, int height) {
		switch (shape) {
		case oval:
			return height / 2 + scaler.scale(2);
		case wide_hexagon:
			return height / 2;
		case narrow_hexagon:
			return height / 4 + scaler.scale(4);
		default:
			return scaler.scale(8);
		}
	}

	public void paintBackground(Graphics2D g, StyleLook look, int x, int y, int width, int height) {
		final Graphics2D graphics = (Graphics2D) g.create();
		try {
			graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			final float borderWidth = paintedBorderWidth(look);
			final double inset = borderWidth / 2;
			final Shape shape = shapeIn(look.shape, x + inset, y + inset, width - 2 * inset - 1, height - 2 * inset - 1);
			if (look.background != null) {
				graphics.setColor(look.background);
				graphics.fill(shape);
			}
			final int[] dash = look.borderDash.pattern;
			graphics.setStroke(dash.length == 0 ? new BasicStroke(borderWidth)
			        : scaler.createStroke(borderWidth, dash, BasicStroke.JOIN_MITER));
			if (look.shape == NodeStyleShape.fork) {
				graphics.setColor(underlineColor(look));
				final double lineY = StyleEdgePainter.attachmentY(NodeStyleShape.fork, y, height, borderWidth);
				graphics.draw(new Line2D.Double(x, lineY, x + width - 1, lineY));
			}
			else if (look.border != null) {
				graphics.setColor(look.border);
				graphics.draw(shape);
			}
		}
		finally {
			graphics.dispose();
		}
	}

	private static Color underlineColor(StyleLook look) {
		return look.border != null ? look.border : look.foreground != null ? look.foreground : Color.GRAY;
	}

	private static Shape hexagon(double x, double y, double width, double height, double point) {
		final double p = Math.min(point, width / 2);
		final Path2D.Double path = new Path2D.Double();
		path.moveTo(x + p, y);
		path.lineTo(x + width - p, y);
		path.lineTo(x + width, y + height / 2);
		path.lineTo(x + width - p, y + height);
		path.lineTo(x + p, y + height);
		path.lineTo(x, y + height / 2);
		path.closePath();
		return path;
	}
}
