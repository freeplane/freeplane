package org.freeplane.view.swing.map;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Stroke;

import org.freeplane.api.Dash;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.edge.EdgeController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController.StyleOption;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.treetable.TreeTableGridStyles;

class TreeTableLineStyle {
	private final Color color;
	private final int paintedWidth;
	private final Dash dash;

	static TreeTableLineStyle ofLineBelow(final NodeView view) {
		return ofStyle(TreeTableGridStyles.styleOfLineBelow(view.getNode()), view);
	}

	static TreeTableLineStyle ofStyle(final IStyle style, final NodeView fallbackView) {
		final NodeModel styleNode = MapStyleModel.getExtension(fallbackView.getNode().getMap()).getStyleNode(style);
		return styleNode == null ? ofBorder(fallbackView) : ofStyleNodeBorder(styleNode, fallbackView.getMap());
	}

	private static TreeTableLineStyle ofStyleNodeBorder(final NodeModel styleNode, final MapView mapView) {
		final ModeController modeController = mapView.getModeController();
		final NodeStyleController nodeStyleController = NodeStyleController.getController(modeController);
		final EdgeController edgeController = EdgeController.getController(modeController);
		final StyleOption option = StyleOption.FOR_UNSELECTED_NODE;
		final Color color = nodeStyleController.getBorderColorMatchesEdgeColor(styleNode, option)
				? edgeController.getColor(styleNode, option)
				: nodeStyleController.getBorderColor(styleNode, option);
		final float unzoomedWidth = nodeStyleController.getBorderWidthMatchesEdgeWidth(styleNode, option)
				? edgeWidthOf(edgeController, styleNode, option)
				: (float) nodeStyleController.getBorderWidth(styleNode, option).toBaseUnits();
		final Dash dash = nodeStyleController.getBorderDashMatchesEdgeDash(styleNode, option)
				? edgeDashOf(edgeController, styleNode, option)
				: nodeStyleController.getBorderDash(styleNode, option);
		final int paintedWidth = (int) Math.max(mapView.getZoom() * unzoomedWidth, 1);
		return new TreeTableLineStyle(color, paintedWidth, dash);
	}

	private static float edgeWidthOf(final EdgeController edgeController, final NodeModel styleNode,
			final StyleOption option) {
		final Integer width = edgeController.getWidth(styleNode, option, false);
		return width == null ? 1 : width;
	}

	private static Dash edgeDashOf(final EdgeController edgeController, final NodeModel styleNode,
			final StyleOption option) {
		final Dash dash = edgeController.getDash(styleNode, option, false);
		return dash == null ? Dash.SOLID : dash;
	}

	private static TreeTableLineStyle ofBorder(final NodeView view) {
		final MainView mainView = view.getMainView();
		return new TreeTableLineStyle(mainView.getBorderColor(), mainView.getPaintedBorderWidth(), mainView.getDash());
	}

	TreeTableLineStyle(final Color color, final int paintedWidth, final Dash dash) {
		this.color = color;
		this.paintedWidth = paintedWidth;
		this.dash = dash;
	}

	Color getColor() {
		return color;
	}

	Stroke stroke() {
		return UITools.createStroke(paintedWidth, dash.pattern, BasicStroke.JOIN_MITER);
	}
}
