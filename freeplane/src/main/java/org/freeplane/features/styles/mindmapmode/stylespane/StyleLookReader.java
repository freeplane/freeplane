package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.freeplane.features.styles.LogicalStyleController.StyleOption.FOR_UNSELECTED_NODE;

import java.awt.Color;
import java.awt.Font;
import java.util.ArrayDeque;
import java.util.Deque;

import org.freeplane.api.Dash;
import org.freeplane.core.util.ColorUtils;
import org.freeplane.features.cloud.CloudController;
import org.freeplane.features.cloud.CloudModel;
import org.freeplane.features.edge.EdgeController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.nodestyle.NodeGeometryModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.features.styles.MapStyle;

public class StyleLookReader {
	private final StyleRowMetrics metrics;

	StyleLookReader(StyleRowMetrics metrics) {
		this.metrics = metrics;
	}

	public StyleLook readPreview(NodeModel styleNode) {
		if (styleNode == null)
			return null;
		final ModeController modeController = Controller.getCurrentModeController();
		final NodeStyleController nodeStyles = NodeStyleController.getController(modeController);
		final Color mapBackground = MapStyle.getController(modeController).getBackground(styleNode.getMap());
		final CloudController clouds = CloudController.getController(modeController);
		final Color ancestorBackground = ancestorBackground(clouds, styleNode, mapBackground);
		final CloudModel cloud = clouds.getCloud(styleNode, FOR_UNSELECTED_NODE);
		final Color cloudBackground = over(cloud == null ? null : cloud.getColor(), ancestorBackground);
		final Color background = over(nodeStyles.getBackgroundColor(styleNode, FOR_UNSELECTED_NODE), cloudBackground);
		final Font font = nodeStyles.getFont(styleNode, FOR_UNSELECTED_NODE);
		final StyleEdge edge = readEdge(EdgeController.getController(modeController), styleNode);
		final Color border = nodeStyles.getBorderColorMatchesEdgeColor(styleNode, FOR_UNSELECTED_NODE)
		        ? edge.color : nodeStyles.getBorderColor(styleNode, FOR_UNSELECTED_NODE);
		final Dash borderDash = nodeStyles.getBorderDashMatchesEdgeDash(styleNode, FOR_UNSELECTED_NODE)
		        ? edge.dash : nodeStyles.getBorderDash(styleNode, FOR_UNSELECTED_NODE);
		final float borderWidth = nodeStyles.getBorderWidthMatchesEdgeWidth(styleNode, FOR_UNSELECTED_NODE)
		        ? metrics.scaler.scale((float) edge.width)
		        : metrics.pixels(nodeStyles.getBorderWidth(styleNode, FOR_UNSELECTED_NODE));
		final NodeStyleShape shape = shapeConfiguration(nodeStyles, styleNode).getShape();
		return new StyleLook(background, nodeStyles.getColor(styleNode, FOR_UNSELECTED_NODE), border, font, shape,
		        edge, borderWidth, borderDash, cloud == null ? null : cloudBackground, cloud == null ? null : cloud.getShape());
	}

	private StyleEdge readEdge(EdgeController edges, NodeModel node) {
		return new StyleEdge(edges.getColor(node, FOR_UNSELECTED_NODE), edges.getWidth(node, FOR_UNSELECTED_NODE),
		        edges.getDash(node, FOR_UNSELECTED_NODE), edges.getStyle(node, FOR_UNSELECTED_NODE));
	}

	private NodeGeometryModel shapeConfiguration(NodeStyleController nodeStyles, NodeModel node) {
		return nodeStyles.getShapeConfiguration(node, FOR_UNSELECTED_NODE).resolveShape(node.isFolded(), () -> {
			final NodeModel parent = node.getParentNode();
			return parent == null ? null : shapeConfiguration(nodeStyles, parent);
		});
	}

	private Color ancestorBackground(CloudController clouds, NodeModel node, Color mapBackground) {
		final Deque<Color> colors = new ArrayDeque<>();
		for (NodeModel ancestor = node.getParentNode(); ancestor != null; ancestor = ancestor.getParentNode()) {
			final Color color = clouds.getColor(ancestor, FOR_UNSELECTED_NODE);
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
}
