package org.freeplane.features.styles.mindmapmode.stylespane;

import java.awt.Point;
import java.awt.Rectangle;

import org.freeplane.core.ui.components.UITools;

class StyleRowLayout {
	enum Target {
		STYLE, ASSIGN_AND_REMOVE, MENU, EXPANSION_MARK
	}

	static final int PADDING = scaled(4);
	static final int MENU_SIZE = scaled(18);
	static final int ASSIGN_AND_REMOVE_ICON_SIZE = scaled(17);
	static final int GAP = scaled(6);
	static final int ROW_INSET = scaled(8);
	static final int EDGE_WIDTH = scaled(20);
	static final int ROW_VERTICAL_PADDING = scaled(12);

	static int scaled(int size) {
		return Math.round(size * UITools.FONT_SCALE_FACTOR);
	}

	final Rectangle edge;
	final Rectangle style;
	final Rectangle accelerator;
	final Rectangle assignAndRemove;
	final Rectangle menu;
	final Rectangle expansionMark = new Rectangle();

	StyleRowLayout(int width, int height, int acceleratorWidth) {
		menu = new Rectangle(width - ROW_INSET - MENU_SIZE, (height - MENU_SIZE) / 2, MENU_SIZE, MENU_SIZE);
		assignAndRemove = new Rectangle(menu.x - MENU_SIZE, menu.y, MENU_SIZE, MENU_SIZE);
		final int acceleratorGap = acceleratorWidth > 0 ? GAP : 0;
		accelerator = new Rectangle(assignAndRemove.x - GAP - acceleratorWidth, 0, acceleratorWidth, height);
		final int styleRight = accelerator.x - acceleratorGap;
		edge = new Rectangle(ROW_INSET, 0, EDGE_WIDTH, height);
		final int styleLeft = edge.x + edge.width;
		style = new Rectangle(styleLeft, ROW_VERTICAL_PADDING / 2, Math.max(0, styleRight - styleLeft), height - ROW_VERTICAL_PADDING);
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
