package org.freeplane.features.treetable;

import java.util.LinkedHashMap;
import java.util.Map;

import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.ConditionalStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.StyleFactory;

public class TreeTableStyleRenaming {
	private static final Map<IStyle, IStyle> NEW_STYLES_BY_OLD_STYLE = new LinkedHashMap<IStyle, IStyle>();

	static {
		NEW_STYLES_BY_OLD_STYLE.put(StyleFactory.create("TreeNode"), TreeTableAutoStyle.ROW.style());
		NEW_STYLES_BY_OLD_STYLE.put(StyleFactory.create("TreeHeader"), TreeTableHeader.style());
	}

	public static boolean renameIn(final MapStyleModel styleModel, final NodeModel rootNode) {
		boolean renamed = renameStyleNodes(styleModel);
		renamed |= renameConditionalStyles(styleModel.getConditionalStyleModel());
		if (styleModel.getStyleMap() != null)
			renamed |= renameStyleReferences(styleModel.getStyleMap().getRootNode());
		renamed |= renameStyleReferences(rootNode);
		return renamed;
	}

	public static boolean renameStyleNodes(final MapStyleModel styleModel) {
		boolean renamed = false;
		for (final Map.Entry<IStyle, IStyle> renaming : NEW_STYLES_BY_OLD_STYLE.entrySet()) {
			final NodeModel styleNode = styleModel.getStyleNode(renaming.getKey());
			if (styleNode == null || styleModel.getStyleNode(renaming.getValue()) != null)
				continue;
			styleModel.removeStyleNode(styleNode);
			styleNode.setUserObject(renaming.getValue());
			styleModel.addStyleNode(styleNode);
			renamed = true;
		}
		return renamed;
	}

	public static boolean renameStyleReferences(final NodeModel node) {
		boolean renamed = false;
		final LogicalStyleModel logicalStyle = node.getExtension(LogicalStyleModel.class);
		if (logicalStyle != null) {
			final IStyle newStyle = NEW_STYLES_BY_OLD_STYLE.get(logicalStyle.getStyle());
			if (newStyle != null) {
				logicalStyle.setStyle(newStyle);
				renamed = true;
			}
		}
		final ConditionalStyleModel conditionalStyles = node.getExtension(ConditionalStyleModel.class);
		if (conditionalStyles != null)
			renamed |= renameConditionalStyles(conditionalStyles);
		for (final NodeModel child : node.getChildren())
			renamed |= renameStyleReferences(child);
		return renamed;
	}

	private static boolean renameConditionalStyles(final ConditionalStyleModel conditionalStyles) {
		boolean renamed = false;
		for (final ConditionalStyleModel.Item item : conditionalStyles) {
			final IStyle newStyle = NEW_STYLES_BY_OLD_STYLE.get(item.getStyle());
			if (newStyle != null) {
				item.setStyle(newStyle);
				renamed = true;
			}
		}
		return renamed;
	}

	private TreeTableStyleRenaming() {
	}
}
