package org.freeplane.features.treetable;

import static org.assertj.core.api.Assertions.assertThat;

import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.StyleFactory;
import org.junit.Before;
import org.junit.Test;

public class TreeTableGridStylesTest {

	private MapFake mapFake;
	private NodeModel table;
	private NodeModel header;
	private NodeModel columnGroup;
	private NodeModel column;
	private NodeModel row;
	private NodeModel subRow;

	@Before
	public void setUp() {
		mapFake = new MapFake();
		table = childOf(mapFake.getRoot(), "Access analysis");
		TreeTableModel.createFor(table);
		header = styledChildOf(table, "Cas", TreeTableHeader.style());
		columnGroup = childOf(header, "F");
		column = childOf(columnGroup, "KO");
		row = childOf(table, "Titi");
		subRow = childOf(row, "toto");
	}

	private NodeModel childOf(final NodeModel parent, final String text) {
		final NodeModel child = mapFake.createNode(text);
		parent.insert(child);
		return child;
	}

	private NodeModel styledChildOf(final NodeModel parent, final String text, final IStyle style) {
		final NodeModel child = childOf(parent, text);
		LogicalStyleModel.createExtension(child).setStyle(style);
		return child;
	}

	@Test
	public void drawsRowLinesWithRowStyle() {
		assertThat(TreeTableGridStyles.styleOfLineBelow(row)).isEqualTo(TreeTableAutoStyle.ROW.style());
		assertThat(TreeTableGridStyles.styleOfLineBelow(subRow)).isEqualTo(TreeTableAutoStyle.ROW.style());
	}

	@Test
	public void drawsHeaderLinesWithColumnStyle() {
		assertThat(TreeTableGridStyles.styleOfLineBelow(header)).isEqualTo(TreeTableAutoStyle.COLUMN.style());
		assertThat(TreeTableGridStyles.styleOfLineBelow(columnGroup)).isEqualTo(TreeTableAutoStyle.COLUMN.style());
		assertThat(TreeTableGridStyles.styleOfLineBelow(column)).isEqualTo(TreeTableAutoStyle.COLUMN.style());
	}

	@Test
	public void drawsNestedTableRowLineWithRowStyle() {
		final NodeModel nestedTable = childOf(table, "Nested");
		TreeTableModel.createFor(nestedTable);

		assertThat(TreeTableGridStyles.styleOfLineBelow(nestedTable)).isEqualTo(TreeTableAutoStyle.ROW.style());
	}

	@Test
	public void drawsFrameWithTableStyleAndInnerVerticalLinesWithColumnStyle() {
		assertThat(TreeTableGridStyles.styleOfFrame()).isEqualTo(TreeTableAutoStyle.TABLE.style());
		assertThat(TreeTableGridStyles.styleOfColumnLines()).isEqualTo(TreeTableAutoStyle.COLUMN.style());
	}

	@Test
	public void ignoresStyleAssignedToRow() {
		LogicalStyleModel.createExtension(row).setStyle(StyleFactory.create("Concept"));

		assertThat(TreeTableGridStyles.styleOfLineBelow(row)).isEqualTo(TreeTableAutoStyle.ROW.style());
	}

	@Test
	public void gridDrawsLinesBelowHeaderNodesAndRowsOnly() {
		final NodeModel cell = childOf(row, "KO");
		TreeTableCellModel.markAsCell(cell);
		final NodeModel cellContent = childOf(cell, "contenu");
		final NodeModel outside = childOf(mapFake.getRoot(), "hors tableau");

		assertThat(TreeTableGridStyles.hasLineBelowDrawnByGrid(header)).isTrue();
		assertThat(TreeTableGridStyles.hasLineBelowDrawnByGrid(column)).isTrue();
		assertThat(TreeTableGridStyles.hasLineBelowDrawnByGrid(row)).isTrue();
		assertThat(TreeTableGridStyles.hasLineBelowDrawnByGrid(subRow)).isTrue();
		assertThat(TreeTableGridStyles.hasLineBelowDrawnByGrid(table)).isFalse();
		assertThat(TreeTableGridStyles.hasLineBelowDrawnByGrid(cell)).isFalse();
		assertThat(TreeTableGridStyles.hasLineBelowDrawnByGrid(cellContent)).isFalse();
		assertThat(TreeTableGridStyles.hasLineBelowDrawnByGrid(outside)).isFalse();
	}
}
