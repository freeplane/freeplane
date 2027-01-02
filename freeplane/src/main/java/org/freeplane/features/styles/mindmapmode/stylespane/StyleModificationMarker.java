package org.freeplane.features.styles.mindmapmode.stylespane;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;

import org.freeplane.core.ui.components.UIScaler;
import org.freeplane.core.ui.components.UITools;

public class StyleModificationMarker {
	private static final int MAX_DISPLAYED = 9;

	private final int size;
	private final float countFontSize;

	public StyleModificationMarker(UIScaler scaler) {
		size = scaler.scale(14);
		countFontSize = scaler.scale(9f);
	}

	public int size() {
		return size;
	}

	public static String label(int count) {
		return count > MAX_DISPLAYED ? MAX_DISPLAYED + "+" : String.valueOf(count);
	}

	static int tooltipY(Rectangle badge, int height, int screenTop) {
		final int above = badge.y - height;
		return above >= screenTop ? above : badge.y + badge.height;
	}

	public Rectangle boundsIn(Rectangle style) {
		return new Rectangle(style.x + style.width - size + size / 3, style.y - size / 3, size, size);
	}

	public void paint(Graphics2D graphics, Rectangle marker, int count, Font baseFont, Component component) {
		final Graphics2D g = (Graphics2D) graphics.create();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			final Color background = component.getForeground();
			g.setColor(background);
			g.fillOval(marker.x, marker.y, marker.width, marker.height);
			g.setColor(UITools.getTextColorForBackground(background));
			g.setFont(baseFont.deriveFont(Font.BOLD, countFontSize));
			final FontMetrics metrics = g.getFontMetrics();
			final String label = label(count);
			g.drawString(label, marker.x + (marker.width - metrics.stringWidth(label)) / 2,
			    marker.y + (marker.height - metrics.getHeight()) / 2 + metrics.getAscent());
		}
		finally {
			g.dispose();
		}
	}
}
