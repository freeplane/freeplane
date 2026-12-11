package org.freeplane.features.styles.mindmapmode.stylespane;

import java.awt.Color;
import java.awt.Font;
import java.util.ArrayDeque;
import java.util.Deque;

import org.freeplane.api.Dash;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.ColorUtils;
import org.freeplane.features.cloud.CloudController;
import org.freeplane.features.cloud.CloudModel;
import org.freeplane.features.edge.EdgeController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.LogicalStyleController.StyleOption;
import org.freeplane.features.styles.MapStyle;
import org.freeplane.features.styles.MapStyleModel;

public class StyleLookReader {
	public StyleLook readPreview(MapModel map, IStyle style, NodeModel node) {
		final NodeModel styleNode = styleNode(map, style);
		if (styleNode == null)
			return null;
		final ModeController modeController = Controller.getCurrentModeController();
		final Color mapBackground = MapStyle.getController(modeController).getBackground(map);
		final StyleOption option = StyleOption.FOR_PREVIEW;
		if (node == null) {
			final CloudModel cloud = CloudModel.getModel(styleNode);
			final Color cloudBackground = over(cloud == null ? null : cloud.getColor(), mapBackground);
			return read(modeController, styleNode, over(NodeStyleModel.getBackgroundColor(styleNode), cloudBackground),
			        cloud, cloudBackground);
		}
		final CloudController clouds = CloudController.getController(modeController);
		final Color ancestorBackground = ancestorBackground(clouds, node, mapBackground);
		return LogicalStyleController.getController(modeController).withStylesForPreview(node, style, () -> {
			final CloudModel cloud = clouds.getCloud(node, option);
			final Color cloudBackground = over(cloud == null ? null : cloud.getColor(), ancestorBackground);
			final NodeStyleController nodeStyles = NodeStyleController.getController(modeController);
			return read(modeController, node, over(nodeStyles.getBackgroundColor(node, option), cloudBackground),
			        cloud, cloudBackground);
		});
	}

	private NodeModel styleNode(MapModel map, IStyle style) {
		final MapStyleModel mapStyles = map == null ? null : MapStyleModel.getExtension(map);
		return mapStyles == null ? null : mapStyles.getStyleNodeSafe(style);
	}

	private Color ancestorBackground(CloudController clouds, NodeModel node, Color mapBackground) {
		final Deque<Color> colors = new ArrayDeque<>();
		for (NodeModel ancestor = node.getParentNode(); ancestor != null; ancestor = ancestor.getParentNode()) {
			final Color color = clouds.getColor(ancestor, StyleOption.FOR_UNSELECTED_NODE);
			if (color != null)
				colors.push(color);
		}
		Color background = mapBackground;
		for (Color color : colors)
			background = over(color, background);
		return background;
	}

	private Color over(Color color, Color background) {
		if (color == null)
			return background;
		return color.getAlpha() == 255 ? color : ColorUtils.blendColors(color, background);
	}

	private StyleLook read(ModeController modeController, NodeModel node, Color background, CloudModel cloud,
	                       Color cloudBackground) {
		final StyleOption option = StyleOption.FOR_PREVIEW;
		final NodeStyleController nodeStyles = NodeStyleController.getController(modeController);
		final Font font = nodeStyles.getFont(node, option);
		final EdgeController edges = EdgeController.getController(modeController);
		final StyleEdge edge = new StyleEdge(edges.getColor(node, option), edges.getWidth(node, option),
		        edges.getDash(node, option), edges.getStyle(node, option));
		final Color border = nodeStyles.getBorderColorMatchesEdgeColor(node, option)
		        ? edge.color : nodeStyles.getBorderColor(node, option);
		final Dash borderDash = nodeStyles.getBorderDashMatchesEdgeDash(node, option)
		        ? edge.dash : nodeStyles.getBorderDash(node, option);
		NodeStyleShape shape = nodeStyles.getShape(node, option);
		if (shape == NodeStyleShape.as_parent || shape == NodeStyleShape.combined)
			shape = NodeStyleShape.bubble;
		final float borderWidth = nodeStyles.getBorderWidthMatchesEdgeWidth(node, option)
		        ? edge.width * UITools.FONT_SCALE_FACTOR
		        : (float) nodeStyles.getBorderWidth(node, option).toBaseUnits();
		return new StyleLook(background, nodeStyles.getColor(node, option), border, font, shape, edge, borderWidth,
		        borderDash, cloud == null ? null : cloudBackground, cloud == null ? null : cloud.getShape());
	}
}
