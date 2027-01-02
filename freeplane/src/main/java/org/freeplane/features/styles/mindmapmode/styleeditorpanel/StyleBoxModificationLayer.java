package org.freeplane.features.styles.mindmapmode.styleeditorpanel;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.function.Supplier;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.SwingUtilities;
import javax.swing.plaf.LayerUI;

import org.freeplane.core.ui.components.UIScaler;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.mindmapmode.stylespane.StyleModificationMarker;

class StyleBoxModificationLayer extends LayerUI<JComponent> {
	private static final long serialVersionUID = 1L;
	private final int minimumArrowRoom;
	private final int arrowGap;
	private final StyleModificationMarker badge;
	private final Supplier<NodeModel> nodeSupplier;

	StyleBoxModificationLayer(Supplier<NodeModel> nodeSupplier, UIScaler scaler) {
		this.nodeSupplier = nodeSupplier;
		minimumArrowRoom = scaler.scale(22);
		arrowGap = scaler.scale(2);
		badge = new StyleModificationMarker(scaler);
	}

	static JLayer<JComponent> wrap(JComponent box, Supplier<NodeModel> nodeSupplier) {
		return new StyleBoxModificationLayer(nodeSupplier, UITools.DEFAULT_SCALER).wrap(box);
	}

	JLayer<JComponent> wrap(JComponent box) {
		final JLayer<JComponent> layer = new JLayer<>(box, this);
		layer.setLayerEventMask(AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);
		final String previousTooltip = box.getToolTipText();
		final String zeroTooltip = LocalModificationMenu.tooltipFor(0);
		final Runnable refresh = () -> {
			final NodeModel node = nodeSupplier.get();
			final boolean zero = node != null && LocalModificationTracker.countFor(node) == 0;
			box.setToolTipText(zero ? zeroTooltip : previousTooltip);
			layer.repaint();
		};
		LocalModificationTracker.addListener(() -> SwingUtilities.invokeLater(refresh));
		refresh.run();
		return layer;
	}

	Rectangle markerBounds(JLayer<?> layer) {
		final Component view = layer.getView();
		int right = layer.getWidth() - minimumArrowRoom;
		if (view instanceof JComboBox<?> && view.getComponentOrientation().isLeftToRight()) {
			final JComboBox<?> box = (JComboBox<?>) view;
			for (Component component : box.getComponents()) {
				// A button that also covers the selector text does not locate the arrow.
				if (component instanceof AbstractButton && component.isVisible() && component.getWidth() > 0
				        && component.getX() >= box.getWidth() / 2)
					right = Math.min(right, box.getX() + component.getX() - arrowGap);
			}
		}
		final int size = badge.size();
		return new Rectangle(right - size, (layer.getHeight() - size) / 2, size, size);
	}

	private int count() {
		return LocalModificationTracker.countFor(nodeSupplier.get());
	}

	@Override
	public void paint(Graphics g, JComponent c) {
		super.paint(g, c);
		final int count = count();
		if (count > 0) {
			final JLayer<?> layer = (JLayer<?>) c;
			badge.paint((Graphics2D) g, markerBounds(layer), count, c.getFont(), layer.getView());
		}
	}

	@Override
	protected void processMouseEvent(MouseEvent e, JLayer<? extends JComponent> layer) {
		if (e.getID() == MouseEvent.MOUSE_PRESSED && isOnMarker(e, layer)) {
			final Rectangle marker = markerBounds(layer);
			LocalModificationMenu.show(layer, marker.x, marker.y + marker.height, nodeSupplier.get());
			e.consume();
		}
	}

	@Override
	protected void processMouseMotionEvent(MouseEvent e, JLayer<? extends JComponent> layer) {
		layer.setCursor(isOnMarker(e, layer) ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
	}

	private boolean isOnMarker(MouseEvent e, JLayer<? extends JComponent> layer) {
		if (count() == 0)
			return false;
		final java.awt.Point point = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), layer);
		return markerBounds(layer).contains(point);
	}
}
