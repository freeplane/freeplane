package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;

import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.StyleString;
import org.junit.Test;

public class StyleNodeCollectorTest {
	private static final IStyle IMPORTANT = new StyleString("important");

	private static boolean usesImportantStyle(NodeModel node) {
		return IMPORTANT.equals(LogicalStyleModel.getStyle(node));
	}
	@Test
	public void collectsNodesUsingStyleIncludingNestedOnes() {
		final MapFake map = new MapFake();
		final NodeModel first = map.addNode("first");
		final NodeModel second = map.addNode("second");
		final NodeModel nested = map.createNode("nested");
		second.insert(nested);
		for (NodeModel node : new NodeModel[] {map.getRoot(), first, nested})
			LogicalStyleModel.createExtension(node).setStyle(IMPORTANT);

		assertThat(StyleNodeCollector.nodesMatching(map.getRoot(), StyleNodeCollectorTest::usesImportantStyle))
		    .containsExactly(map.getRoot(), first, nested);
	}

	@Test
	public void returnsNothingWhenStyleIsUnused() {
		final MapFake map = new MapFake();
		map.addNode("first");

		assertThat(StyleNodeCollector.nodesMatching(map.getRoot(), StyleNodeCollectorTest::usesImportantStyle)).isEmpty();
	}
}
