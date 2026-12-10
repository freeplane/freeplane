package org.freeplane.features.treetable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;

import org.freeplane.core.resources.ResourceBundles;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.styles.ConditionalStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.StyleFactory;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class TreeTableStyleRenamingTest {
	private static final IStyle OLD_ROW_STYLE = StyleFactory.create("TreeNode");
	private static final IStyle OLD_HEADER_STYLE = StyleFactory.create("TreeHeader");
	private static final IStyle CONCEPT_STYLE = StyleFactory.create("Concept");

	private MapFake mapFake;
	private MapStyleModel styleModel;
	private NodeModel styleGroup;

	private Controller previousController;

	@Before
	public void setUp() {
		previousController = Controller.getCurrentController();
		final Controller controller = mock(Controller.class);
		final ResourceController resourceController = mock(ResourceController.class);
		when(resourceController.getResources()).thenReturn(mock(ResourceBundles.class));
		when(controller.getResourceController()).thenReturn(resourceController);
		Controller.setCurrentController(controller);
		mapFake = new MapFake();
		styleModel = new MapStyleModel();
		styleGroup = mapFake.createNode("styles");
		mapFake.getRoot().insert(styleGroup);
	}

	@After
	public void tearDown() {
		Controller.setCurrentController(previousController);
	}

	private NodeModel styleNode(final IStyle style) {
		final NodeModel node = mapFake.createNode("");
		node.setUserObject(style);
		styleGroup.insert(node);
		styleModel.addStyleNode(node);
		return node;
	}

	private NodeModel styledChildOf(final NodeModel parent, final IStyle style) {
		final NodeModel child = mapFake.createNode("node");
		parent.insert(child);
		LogicalStyleModel.createExtension(child).setStyle(style);
		return child;
	}

	@Test
	public void renamesOldStyleNodes() {
		final NodeModel rowStyle = styleNode(OLD_ROW_STYLE);
		final NodeModel headerStyle = styleNode(OLD_HEADER_STYLE);

		assertThat(TreeTableStyleRenaming.renameStyleNodes(styleModel)).isTrue();

		assertThat(styleModel.getStyleNode(StyleFactory.create("TreeRow"))).isSameAs(rowStyle);
		assertThat(styleModel.getStyleNode(StyleFactory.create("TreeColumnRoot"))).isSameAs(headerStyle);
		assertThat(styleModel.getStyleNode(OLD_ROW_STYLE)).isNull();
		assertThat(styleModel.getStyleNode(OLD_HEADER_STYLE)).isNull();
	}

	@Test
	public void keepsOldStyleNodeWhenNewStyleAlreadyExists() {
		final NodeModel oldRowStyle = styleNode(OLD_ROW_STYLE);
		final NodeModel newRowStyle = styleNode(TreeTableAutoStyle.ROW.style());

		assertThat(TreeTableStyleRenaming.renameStyleNodes(styleModel)).isFalse();

		assertThat(styleModel.getStyleNode(OLD_ROW_STYLE)).isSameAs(oldRowStyle);
		assertThat(styleModel.getStyleNode(TreeTableAutoStyle.ROW.style())).isSameAs(newRowStyle);
	}

	@Test
	public void renamesStyleReferencesInWholeTree() {
		final NodeModel header = styledChildOf(mapFake.getRoot(), OLD_HEADER_STYLE);
		final NodeModel nestedHeader = styledChildOf(header, OLD_HEADER_STYLE);
		final NodeModel row = styledChildOf(mapFake.getRoot(), OLD_ROW_STYLE);
		final NodeModel concept = styledChildOf(row, CONCEPT_STYLE);

		assertThat(TreeTableStyleRenaming.renameStyleReferences(mapFake.getRoot())).isTrue();

		assertThat(LogicalStyleModel.getStyle(header)).isEqualTo(TreeTableHeader.style());
		assertThat(LogicalStyleModel.getStyle(nestedHeader)).isEqualTo(TreeTableHeader.style());
		assertThat(LogicalStyleModel.getStyle(row)).isEqualTo(TreeTableAutoStyle.ROW.style());
		assertThat(LogicalStyleModel.getStyle(concept)).isEqualTo(CONCEPT_STYLE);
	}

	@Test
	public void renamesConditionalStyleReferences() {
		final ConditionalStyleModel conditionalStyles = ConditionalStyleModel.createConditionalStyleModel(mapFake.getRoot());
		conditionalStyles.setStyles(new ArrayList<ConditionalStyleModel.Item>(Arrays.asList(
			new ConditionalStyleModel.Item(true, null, OLD_ROW_STYLE, false),
			new ConditionalStyleModel.Item(true, null, CONCEPT_STYLE, false))));

		assertThat(TreeTableStyleRenaming.renameStyleReferences(mapFake.getRoot())).isTrue();

		assertThat(conditionalStyles.getStyles().get(0).getStyle()).isEqualTo(TreeTableAutoStyle.ROW.style());
		assertThat(conditionalStyles.getStyles().get(1).getStyle()).isEqualTo(CONCEPT_STYLE);
	}

	@Test
	public void reportsNothingRenamedInMapWithoutOldStyles() {
		styledChildOf(mapFake.getRoot(), CONCEPT_STYLE);

		assertThat(TreeTableStyleRenaming.renameStyleReferences(mapFake.getRoot())).isFalse();
	}
}
