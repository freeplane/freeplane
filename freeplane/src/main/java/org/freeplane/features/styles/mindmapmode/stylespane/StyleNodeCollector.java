package org.freeplane.features.styles.mindmapmode.stylespane;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.freeplane.features.map.NodeModel;

class StyleNodeCollector {
	static List<NodeModel> nodesMatching(NodeModel root, Predicate<NodeModel> matches) {
		final List<NodeModel> nodes = new ArrayList<>();
		collect(root, matches, nodes);
		return nodes;
	}

	private static void collect(NodeModel node, Predicate<NodeModel> matches, List<NodeModel> nodes) {
		if (matches.test(node))
			nodes.add(node);
		for (final NodeModel child : node.getChildren())
			collect(child, matches, nodes);
	}
}
