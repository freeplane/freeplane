package org.freeplane.features.map.breadcrumb;

import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Cursor;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Action;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.map.IMapSelection;
import org.freeplane.features.map.INodeSelectionListener;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.text.TextController;
import org.freeplane.features.ui.ViewController;

public class BreadcrumbStatusPresenter implements INodeSelectionListener {
	static final String SHOW_BREADCRUMB_IN_STATUS_PROPERTY = "show_breadcrumb_in_status";
	private static final String STATUS_KEY = "breadcrumb";
	private static final String COPY_STATUS_KEY = "breadcrumb_copy";
	private static final int MAXIMUM_NODE_TEXT_LENGTH = 40;
	private static final int LAYOUT_GAP = 3;

	private final ModeController modeController;
	private final JLabel label = new JLabel();
	private final JLabel copyLabel = new JLabel();
	private List<BreadcrumbFormatter.Part> parts = new ArrayList<>();
	private NodeModel[] path = new NodeModel[0];

	public static void install(ModeController modeController) {
		new BreadcrumbStatusPresenter(modeController);
	}

	private BreadcrumbStatusPresenter(ModeController modeController) {
		this.modeController = modeController;
		label.setVisible(false);
		configureCopyLabel();
		final MouseAdapter mouseHandler = new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				final NodeModel node = nodeAt(e.getX());
				if (node != null)
					selectAndScrollTo(node);
			}

			@Override
			public void mouseMoved(MouseEvent e) {
				label.setCursor(Cursor.getPredefinedCursor(nodeAt(e.getX()) != null ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
			}
		};
		label.addMouseListener(mouseHandler);
		label.addMouseMotionListener(mouseHandler);
		final ViewController viewController = Controller.getCurrentController().getViewController();
		viewController.addStatusComponent(COPY_STATUS_KEY, copyLabel);
		viewController.addStatusComponent(STATUS_KEY, label);
		viewController.getStatusBar().addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				update();
			}
		});
		modeController.getMapController().addNodeSelectionListener(this);
		ResourceController.getResourceController().addPropertyChangeListener((name, newValue, oldValue) -> {
			if (SHOW_BREADCRUMB_IN_STATUS_PROPERTY.equals(name))
				update();
		});
		update();
	}

	@Override
	public void onSelect(NodeModel node) {
		update();
	}

	@Override
	public void onSelectionSetChange(IMapSelection selection) {
		update();
	}

	private void update() {
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		if (!isEnabled() || selection == null || selection.size() == 0) {
			show("", null, new ArrayList<>(), new NodeModel[0]);
			return;
		}
		if (selection.size() > 1) {
			show(TextUtils.format("breadcrumb_nodes_selected", selection.size()), null, new ArrayList<>(), new NodeModel[0]);
			return;
		}
		final NodeModel[] nodes = selection.getSelected().getPathToRoot();
		copyLabel.setVisible(true);
		final List<String> names = namesOf(nodes);
		final List<BreadcrumbFormatter.Part> newParts = formatter().parts(names, availableWidth());
		show(BreadcrumbFormatter.join(newParts), String.join(BreadcrumbFormatter.SEPARATOR, names), newParts, nodes);
	}

	private void configureCopyLabel() {
		final AFreeplaneAction action = modeController.getAction(CopyBreadcrumbPathAction.KEY);
		copyLabel.setVisible(false);
		if (action == null)
			return;
		copyLabel.setIcon((Icon) action.getValue(Action.SMALL_ICON));
		copyLabel.setToolTipText(TextUtils.getText(CopyBreadcrumbPathAction.KEY + ".tooltip"));
		copyLabel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		copyLabel.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (action.isEnabled())
					action.actionPerformed(new ActionEvent(copyLabel, ActionEvent.ACTION_PERFORMED, CopyBreadcrumbPathAction.KEY));
			}
		});
	}

	private boolean isEnabled() {
		return ResourceController.getResourceController().getBooleanProperty(SHOW_BREADCRUMB_IN_STATUS_PROPERTY);
	}

	private BreadcrumbFormatter formatter() {
		final FontMetrics metrics = label.getFontMetrics(label.getFont());
		return new BreadcrumbFormatter(metrics::stringWidth);
	}

	private NodeModel nodeAt(int x) {
		final int index = formatter().indexAt(parts, x - label.getInsets().left);
		return index >= 0 && index < path.length ? path[index] : null;
	}

	private void selectAndScrollTo(NodeModel node) {
		modeController.getMapController().select(node);
		final IMapSelection selection = Controller.getCurrentController().getSelection();
		if (selection != null)
			selection.scrollNodeToVisible(node);
	}

	private List<String> namesOf(NodeModel[] nodes) {
		final TextController textController = TextController.getController(modeController);
		final List<String> names = new ArrayList<>();
		for (NodeModel pathNode : nodes)
			names.add(textController.getShortPlainText(pathNode, MAXIMUM_NODE_TEXT_LENGTH, "..."));
		return names;
	}

	private int availableWidth() {
		final JComponent statusBar = Controller.getCurrentController().getViewController().getStatusBar();
		if (statusBar.getWidth() <= 0)
			return Integer.MAX_VALUE;
		int used = 2 * LAYOUT_GAP;
		for (Component component : statusBar.getComponents())
			if (component != label && component.isVisible())
				used += component.getPreferredSize().width + LAYOUT_GAP;
		final Insets insets = label.getInsets();
		return Math.max(0, statusBar.getWidth() - used - insets.left - insets.right);
	}

	private void show(String text, String tooltip, List<BreadcrumbFormatter.Part> newParts, NodeModel[] newPath) {
		parts = newParts;
		path = newPath;
		label.setText(text);
		label.setToolTipText(tooltip);
		label.setVisible(!text.isEmpty());
		copyLabel.setVisible(newPath.length > 0);
		label.revalidate();
		label.repaint();
	}
}
