package org.freeplane.features.treetable;

import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.IStyle;

public class TreeTableGridStyles {

	public static IStyle styleOfLineBelow(final NodeModel node) {
		if (TreeTableModel.isTreeTableRoot(node))
			return TreeTableAutoStyle.TABLE.style();
		if (TreeTableHeader.isHeaderRoot(node))
			return TreeTableHeader.style();
		if (TreeTableHeader.isBelowHeaderRoot(node))
			return TreeTableAutoStyle.COLUMN.style();
		return TreeTableAutoStyle.ROW.style();
	}

	private TreeTableGridStyles() {
	}
}
