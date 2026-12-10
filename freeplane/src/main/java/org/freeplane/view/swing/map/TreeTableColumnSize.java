package org.freeplane.view.swing.map;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.treetable.TreeTableCells;
import org.freeplane.features.treetable.TreeTableColumn;
import org.freeplane.features.treetable.TreeTableHeader;
import org.freeplane.features.treetable.TreeTableModel;
import org.freeplane.features.treetable.TreeTableNodes;

class TreeTableColumnSize {

	static Dimension preferredSize(final NodeView columnView, final Dimension size) {
		if (TreeTableModel.wrapsText(TreeTableNodes.treeTableRootOf(columnView.getNode())))
			return size;
		final int requiredWidth = Math.min(requiredWidth(columnView), maxWidthOf(columnView));
		return requiredWidth > size.width ? new Dimension(requiredWidth, size.height) : size;
	}

	private static int requiredWidth(final NodeView columnView) {
		final NodeModel columnNode = columnView.getNode();
		final NodeModel treeTableRoot = TreeTableNodes.treeTableRootOf(columnNode);
		final MapView map = columnView.getMap();
		final String key = TreeTableHeader.keyOf(columnNode);
		final int textPadding = map.getZoomed(TreeTableView.TEXT_PADDING);
		int requiredWidth = 0;
		for (final NodeModel row : TreeTableNodes.rowsOf(treeTableRoot)) {
			final NodeModel cell = TreeTableCells.cellOf(row, key);
			final NodeView cellView = cell == null ? null : map.getNodeView(cell);
			if (cellView != null) {
				cellView.validate();
				requiredWidth = Math.max(requiredWidth,
					TreeTableCellPlacement.contentBoundsOf(cellView).width + 2 * textPadding);
			}
		}
		return requiredWidth;
	}

	static Quantity<LengthUnit> fittingWidth(final NodeView columnView) {
		final NodeModel columnNode = columnView.getNode();
		final MapView map = columnView.getMap();
		final String key = TreeTableHeader.keyOf(columnNode);
		final List<Integer> cellContentWidths = new ArrayList<Integer>();
		for (final NodeModel row : TreeTableNodes.rowsOf(TreeTableNodes.treeTableRootOf(columnNode))) {
			final NodeModel cell = TreeTableCells.cellOf(row, key);
			final NodeView cellView = cell == null ? null : map.getNodeView(cell);
			if (cellView != null && cellView.isVisible())
				cellContentWidths.add(naturalContentWidthOf(cellView));
		}
		final int[] widths = new int[cellContentWidths.size()];
		for (int index = 0; index < widths.length; index++)
			widths[index] = cellContentWidths.get(index);
		return TreeTableColumn.fittingWidthFromZoomedPixels(columnView.getMainView().getNaturalWidth(Integer.MAX_VALUE),
			widths, map.getZoomed(TreeTableView.TEXT_PADDING), map.getZoom());
	}

	private static int naturalContentWidthOf(final NodeView cellView) {
		final Rectangle content = TreeTableCellPlacement.contentBoundsOf(cellView);
		int right = content.x;
		for (final NodeView contentView : cellView.getChildrenViews())
			right = Math.max(right, naturalRightOf(contentView, cellView));
		return right - content.x;
	}

	private static int naturalRightOf(final NodeView contentView, final NodeView cellView) {
		if (!contentView.isVisible())
			return Integer.MIN_VALUE;
		final MainView mainView = contentView.getMainView();
		final int maximumWidth = contentView.getMap().getZoomed(NodeStyleController.getController()
			.getMaxWidth(contentView.getNode(), contentView.getStyleOption()).toBaseUnits());
		int right = SwingUtilities.convertPoint(mainView, 0, 0, cellView).x + mainView.getNaturalWidth(maximumWidth);
		for (final NodeView child : contentView.getChildrenViews())
			right = Math.max(right, naturalRightOf(child, cellView));
		return right;
	}

	static int maxCellContentWidth(final NodeView view, final int maxNodeWidth) {
		final NodeModel cell = TreeTableCells.cellAbove(view.getNode());
		if (cell == null || cell == view.getNode())
			return maxNodeWidth;
		final NodeModel treeTableRoot = TreeTableNodes.treeTableRootOf(cell);
		if (!TreeTableModel.wrapsText(treeTableRoot))
			return maxNodeWidth;
		final NodeModel columnNode = columnNodeOf(treeTableRoot, TreeTableCells.keyOf(cell));
		if (columnNode == null)
			return maxNodeWidth;
		final MapView map = view.getMap();
		final int columnWidth = map.getZoomed(NodeStyleController.getController()
			.getMinWidth(columnNode, view.getStyleOption()).toBaseUnits());
		return Math.max(map.getZoomed(TreeTableView.TEXT_PADDING), columnWidth - 2 * map.getZoomed(TreeTableView.TEXT_PADDING));
	}

	private static NodeModel columnNodeOf(final NodeModel treeTableRoot, final String key) {
		for (final NodeModel columnNode : TreeTableHeader.distinctColumnNodesOf(treeTableRoot)) {
			if (TreeTableHeader.keyOf(columnNode).equals(key))
				return columnNode;
		}
		return null;
	}

	private static int maxWidthOf(final NodeView columnView) {
		return columnView.getMap().getZoomed(NodeStyleController.getController()
			.getMaxWidth(columnView.getNode(), columnView.getStyleOption()).toBaseUnits());
	}

	private TreeTableColumnSize() {
	}
}
