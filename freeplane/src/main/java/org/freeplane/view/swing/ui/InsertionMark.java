package org.freeplane.view.swing.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;

import org.freeplane.api.LayoutOrientation;
import org.freeplane.core.ui.components.UITools;

public class InsertionMark {
	private static final int UNSCALED_SIZE = 18;

	private InsertionMark() {
	}

	public static void paint(Graphics2D graphics, Rectangle area, ChildInsertion insertion,
			LayoutOrientation orientation, Color foreground, Color background) {
		if (insertion == ChildInsertion.NONE)
			return;
		double size = Math.min(UNSCALED_SIZE * UITools.FONT_SCALE_FACTOR, Math.min(area.width, area.height));
		Graphics2D g = (Graphics2D) graphics.create();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g.translate(area.getCenterX(), area.getCenterY());
			g.setColor(background);
			g.fill(new Ellipse2D.Double(-size / 2, -size / 2, size, size));
			g.setColor(foreground);
			g.rotate(Math.toRadians(clockwiseDegreesFromUp(insertion, orientation)));
			g.setStroke(new BasicStroke((float) (size / 9), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(upwardChevron(size, -0.27));
			g.draw(upwardChevron(size, 0.01));
		}
		finally {
			g.dispose();
		}
	}

	private static int clockwiseDegreesFromUp(ChildInsertion insertion, LayoutOrientation orientation) {
		boolean isFirst = insertion == ChildInsertion.FIRST;
		if (orientation == LayoutOrientation.LEFT_TO_RIGHT)
			return isFirst ? 270 : 90;
		return isFirst ? 0 : 180;
	}

	private static Path2D upwardChevron(double size, double top) {
		Path2D chevron = new Path2D.Double();
		chevron.moveTo(-0.22 * size, (top + 0.2) * size);
		chevron.lineTo(0, top * size);
		chevron.lineTo(0.22 * size, (top + 0.2) * size);
		return chevron;
	}
}
