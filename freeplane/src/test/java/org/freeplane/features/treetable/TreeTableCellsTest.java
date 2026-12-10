package org.freeplane.features.treetable;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.junit.Before;
import org.junit.Test;

public class TreeTableCellsTest {

	private MapFake mapFake;
	private NodeModel table;
	private NodeModel header;
	private NodeModel row;

	@Before
	public void setUp() {
		mapFake = new MapFake();
		table = childOf(mapFake.getRoot(), "Projets");
		TreeTableModel.createFor(table);
		header = styledChildOf(table, "Colonnes", TreeTableHeader.style());
		childOf(header, "Prix");
		row = childOf(table, "Projet A");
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

	private NodeModel cellOf(final NodeModel parent, final String key) {
		final NodeModel cell = childOf(parent, key);
		TreeTableCellModel.markAsCell(cell);
		return cell;
	}

	@Test
	public void recognizesStyledChildOfRowAsCell() {
		final NodeModel price = cellOf(row, "Prix");

		assertThat(TreeTableCells.isCell(price)).isTrue();
		assertThat(TreeTableCells.keyOf(price)).isEqualTo("Prix");
		assertThat(TreeTableNodes.isRow(price)).isFalse();
	}

	@Test
	public void treatsCellTreeAsCellContentNotAsRows() {
		final NodeModel price = cellOf(row, "Prix");
		final NodeModel amount = childOf(price, "12");
		final NodeModel discount = childOf(price, "remise 5 %");
		final NodeModel condition = childOf(discount, "si > 100 u.");

		assertThat(TreeTableCells.cellAbove(condition)).isSameAs(price);
		assertThat(TreeTableCells.isCellContent(amount)).isTrue();
		assertThat(TreeTableCells.isCellContent(price)).isFalse();
		assertThat(TreeTableNodes.isRow(condition)).isFalse();
		assertThat(TreeTableNodes.rowsOf(table)).containsExactly(row);
	}

	@Test
	public void keepsSubRowsBesideCells() {
		final NodeModel price = cellOf(row, "Prix");
		final NodeModel subRow = childOf(row, "Tache 1");

		assertThat(TreeTableCells.cellsOf(row)).containsExactly(price);
		assertThat(TreeTableCells.subRowsOf(row)).containsExactly(subRow);
		assertThat(TreeTableNodes.rowsOf(table)).containsExactly(row, subRow);
	}

	@Test
	public void keepsCellWhateverStyleUserApplies() {
		final NodeModel price = cellOf(row, "Prix");
		LogicalStyleModel.createExtension(price).setStyle(TreeTableHeader.style());

		assertThat(TreeTableCells.isCell(price)).isTrue();
	}

	@Test
	public void findsCellOfRowByColumnKey() {
		final NodeModel price = cellOf(row, "Prix");
		cellOf(row, "Delai");

		assertThat(TreeTableCells.cellOf(row, "Prix")).isSameAs(price);
		assertThat(TreeTableCells.cellOf(row, "Cout")).isNull();
	}

	@Test
	public void usesOutermostMarkedNodeAsCell() {
		final NodeModel price = cellOf(row, "Prix");
		final NodeModel nested = cellOf(price, "Prix");

		assertThat(TreeTableCells.isCell(nested)).isFalse();
		assertThat(TreeTableCells.cellAbove(nested)).isSameAs(price);
	}

	@Test
	public void ignoresCellMarkOnTableRootChildAndOutsideTables() {
		final NodeModel directChild = cellOf(table, "Prix");
		final NodeModel outside = cellOf(mapFake.getRoot(), "Prix");

		assertThat(TreeTableCells.isCell(directChild)).isFalse();
		assertThat(TreeTableCells.isCell(outside)).isFalse();
	}

	@Test
	public void ignoresCellMarkInHeader() {
		final NodeModel inHeader = cellOf(header, "Prix");

		assertThat(TreeTableCells.isCell(inHeader)).isFalse();
	}

	@Test
	public void exportsSingleContentAsIs() {
		final NodeModel price = cellOf(row, "Prix");
		final NodeModel amount = childOf(price, "<html><body><b>12</b></body></html>");

		assertThat(TreeTableCells.contentOf(price)).isEqualTo(amount.getText());
	}

	@Test
	public void exportsCellTreeAsIndentedLines() {
		final NodeModel delay = cellOf(row, "Delai");
		final NodeModel days = childOf(delay, "3 jours");
		childOf(days, "ouvres");
		childOf(delay, "ou 4 jours");

		assertThat(TreeTableCells.contentOf(delay)).isEqualTo("3 jours\n\u00A0\u00A0\u00A0\u00A0ouvres\nou 4 jours");
	}

	@Test
	public void exportsNothingForEmptyOrMissingCell() {
		assertThat(TreeTableCells.contentOf(cellOf(row, "Prix"))).isNull();
		assertThat(TreeTableNodes.cellValueOf(row, "Delai")).isNull();
	}

	@Test
	public void createsCellTreeFromParsedText() {
		final java.util.List<CellTextTree.Node> content = CellTextTree
			.parse(RichText.plain("3 jours\n\u00A0\u00A0\u00A0\u00A0ouvres\nou 4 jours"));

		final NodeModel cell = TreeTableCells.newCell(row.getMap(), "Delai", content);

		assertThat(TreeTableCellModel.isMarkedAsCell(cell)).isTrue();
		assertThat(TreeTableCells.keyOf(cell)).isEqualTo("Delai");
		assertThat(cell.getChildCount()).isEqualTo(2);
		assertThat(cell.getChildAt(0).getText()).isEqualTo("3 jours");
		assertThat(cell.getChildAt(0).getChildAt(0).getText()).isEqualTo("ouvres");
		assertThat(cell.getChildAt(1).getText()).isEqualTo("ou 4 jours");
		assertThat(TreeTableCells.contentOf(cell)).isEqualTo("3 jours\n\u00A0\u00A0\u00A0\u00A0ouvres\nou 4 jours");
	}

	@Test
	public void createsCellWithEmptyContentForEmptyText() {
		final NodeModel cell = TreeTableCells.newCell(row.getMap(), "Prix", CellTextTree.parse(RichText.plain("")));

		assertThat(cell.getChildCount()).isEqualTo(1);
		assertThat(cell.getChildAt(0).getText()).isEmpty();
	}

	@Test
	public void findsBlankContentOfEmptyCellWhenTargetingCellOrItsContent() {
		final NodeModel cell = cellOf(row, "Prix");
		final NodeModel blank = childOf(cell, "");

		assertThat(TreeTableCells.blankContentAt(cell)).isSameAs(blank);
		assertThat(TreeTableCells.blankContentAt(blank)).isSameAs(blank);
	}

	@Test
	public void findsNoBlankContentWhenCellHoldsText() {
		final NodeModel cell = cellOf(row, "Prix");
		final NodeModel text = childOf(cell, "12");

		assertThat(TreeTableCells.blankContentAt(cell)).isNull();
		assertThat(TreeTableCells.blankContentAt(text)).isNull();
	}

	@Test
	public void findsNoBlankContentWhenEmptyNodeHasChildrenOrSiblings() {
		final NodeModel cell = cellOf(row, "Prix");
		final NodeModel emptyWithChild = childOf(cell, "");
		childOf(emptyWithChild, "a");
		assertThat(TreeTableCells.blankContentAt(emptyWithChild)).isNull();
		assertThat(TreeTableCells.blankContentAt(cell)).isNull();

		final NodeModel otherCell = cellOf(row, "Delai");
		childOf(otherCell, "");
		childOf(otherCell, "x");
		assertThat(TreeTableCells.blankContentAt(otherCell)).isNull();
	}

	@Test
	public void findsNoBlankContentOutsideCells() {
		final NodeModel emptyRow = childOf(table, "");

		assertThat(TreeTableCells.blankContentAt(emptyRow)).isNull();
		assertThat(TreeTableCells.blankContentAt(row)).isNull();
		assertThat(TreeTableCells.blankContentAt(null)).isNull();
	}

	@Test
	public void treatsEmptyHtmlContentAsBlank() {
		final NodeModel cell = cellOf(row, "Prix");
		final NodeModel blank = childOf(cell, "<html><body><p></p></body></html>");

		assertThat(TreeTableCells.blankContentAt(cell)).isSameAs(blank);
	}

	@Test
	public void doesNotConfuseRowsNamedLikeColumnsWithCells() {
		final NodeModel price = cellOf(row, "Prix");
		childOf(price, "12");
		final NodeModel namedLikeColumn = childOf(row, "Prix");
		final NodeModel twin = childOf(table, "Projet A");

		assertThat(TreeTableCells.isCell(namedLikeColumn)).isFalse();
		assertThat(TreeTableNodes.isRow(namedLikeColumn)).isTrue();
		assertThat(TreeTableCells.cellOf(row, "Prix")).isSameAs(price);
		assertThat(TreeTableNodes.rowsOf(table)).containsExactly(row, namedLikeColumn, twin);
		assertThat(TreeTableCells.cellOf(twin, "Prix")).isNull();
	}

	@Test
	public void tellsWhetherCellHoldsContent() {
		final NodeModel withText = cellOf(row, "Prix");
		childOf(withText, "12");
		final NodeModel blank = cellOf(row, "Delai");
		childOf(blank, "");
		final NodeModel withoutChildren = cellOf(row, "Vide");
		final NodeModel htmlOnly = cellOf(row, "Html");
		childOf(htmlOnly, "<html><body><p></p></body></html>");
		final NodeModel nested = cellOf(row, "Arbre");
		childOf(childOf(nested, ""), "a");

		assertThat(TreeTableCells.hasContent(withText)).isTrue();
		assertThat(TreeTableCells.hasContent(blank)).isFalse();
		assertThat(TreeTableCells.hasContent(withoutChildren)).isFalse();
		assertThat(TreeTableCells.hasContent(htmlOnly)).isFalse();
		assertThat(TreeTableCells.hasContent(nested)).isTrue();
	}

	@Test
	public void removesCellsFromCopiedRowBranchButKeepsSubRows() {
		final NodeModel copiedRow = mapFake.createNode("Titi");
		cellOf(copiedRow, "Prix");
		final NodeModel subRow = childOf(copiedRow, "toto");
		final NodeModel subRowCell = cellOf(subRow, "Prix");
		childOf(subRowCell, "KO");

		TreeTableCells.removeCellsFrom(copiedRow);

		assertThat(copiedRow.getChildren()).containsExactly(subRow);
		assertThat(subRow.hasChildren()).isFalse();
	}

	@Test
	public void unmarksCopiedCellAndKeepsItsContent() {
		final NodeModel copiedCell = mapFake.createNode("Prix");
		TreeTableCellModel.markAsCell(copiedCell);
		final NodeModel content = childOf(copiedCell, "12");

		TreeTableCells.removeCellsFrom(copiedCell);

		assertThat(TreeTableCellModel.isMarkedAsCell(copiedCell)).isFalse();
		assertThat(copiedCell.getChildren()).containsExactly(content);
	}

	@Test
	public void findsOutermostCellsWithinMovedBranches() {
		final NodeModel movedRow = childOf(table, "Titi");
		final NodeModel rowCell = cellOf(movedRow, "Prix");
		cellOf(childOf(rowCell, "contenu"), "Prix");
		final NodeModel subRow = childOf(movedRow, "toto");
		final NodeModel subRowCell = cellOf(subRow, "Prix");
		final NodeModel otherRow = childOf(table, "tata");
		final NodeModel otherRowCell = cellOf(otherRow, "Prix");

		assertThat(TreeTableCells.cellsWithin(Arrays.asList(movedRow, otherRow)))
			.containsExactly(rowCell, subRowCell, otherRowCell);
	}
}
