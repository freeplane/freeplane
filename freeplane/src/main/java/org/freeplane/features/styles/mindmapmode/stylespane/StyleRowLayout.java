package org.freeplane.features.styles.mindmapmode.stylespane;

import java.awt.Point;
import java.awt.Rectangle;

class StyleRowLayout {
	enum Target {
		STYLE, ASSIGN_AND_REMOVE, MENU, EXPANSION_MARK
	}

	final Rectangle edge;
	final Rectangle style;
	final Rectangle accelerator;
	final Rectangle assignAndRemove;
	final Rectangle menu;
	final Rectangle expansionMark = new Rectangle();

	StyleRowLayout(int width, int height, int acceleratorWidth, StyleRowMetrics metrics) {
		final int buttonSize = metrics.menuSize;
		final int verticalPadding = metrics.rowVerticalPadding;
		menu = new Rectangle(width - metrics.rowInset - buttonSize, (height - buttonSize) / 2, buttonSize, buttonSize);
		assignAndRemove = new Rectangle(menu.x - buttonSize, menu.y, buttonSize, buttonSize);
		final int acceleratorGap = acceleratorWidth > 0 ? metrics.gap : 0;
		accelerator = new Rectangle(assignAndRemove.x - metrics.gap - acceleratorWidth, 0, acceleratorWidth, height);
		final int styleRight = accelerator.x - acceleratorGap;
		edge = new Rectangle(metrics.rowInset, 0, metrics.edgeWidth, height);
		final int styleLeft = edge.x + edge.width;
		style = new Rectangle(styleLeft, verticalPadding / 2, Math.max(0, styleRight - styleLeft), height - verticalPadding);
	}

	Target targetAt(Point point) {
		if (expansionMark.contains(point))
			return Target.EXPANSION_MARK;
		if (menu.contains(point))
			return Target.MENU;
		if (assignAndRemove.contains(point))
			return Target.ASSIGN_AND_REMOVE;
		final boolean edgeTarget = (style.width > 0 || !expansionMark.isEmpty()) && edge.contains(point);
		return style.contains(point) || edgeTarget ? Target.STYLE : null;
	}
}
