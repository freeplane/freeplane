package org.freeplane.features.treetable;

import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.IStyle;

public class TreeTableGridStyles {

	public static IStyle styleOfFrame() {
		return TreeTableAutoStyle.TABLE.style();
	}

	public static IStyle styleOfColumnLines() {
		return TreeTableAutoStyle.COLUMN.style();
	}

	public static IStyle styleOfLineBelow(final NodeModel node) {
		if (TreeTableHeader.isInHeader(node))
			return styleOfColumnLines();
		return TreeTableAutoStyle.ROW.style();
	}

	public static boolean hasLineBelowDrawnByGrid(final NodeModel node) {
		return TreeTableHeader.isInHeader(node) || TreeTableNodes.isRow(node);
	}

	private TreeTableGridStyles() {
	}
}
