package org.freeplane.view.swing.map;

import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;

import javax.swing.JScrollPane;

class TooltipAltWheelScroll implements MouseWheelListener {
	private final JScrollPane scrollPane;

	TooltipAltWheelScroll(JScrollPane scrollPane) {
		this.scrollPane = scrollPane;
	}

	@Override
	public void mouseWheelMoved(MouseWheelEvent e) {
		if (!TooltipWheelModifiers.scrollsHorizontallyWithAlt(e.getModifiersEx()))
			return;
		final int modifiersEx = TooltipWheelModifiers.shiftInsteadOfAlt(e.getModifiersEx());
		final MouseWheelEvent shiftEvent = new MouseWheelEvent(scrollPane, e.getID(), e.getWhen(),
				modifiersEx, e.getX(), e.getY(), e.getXOnScreen(), e.getYOnScreen(),
				e.getClickCount(), e.isPopupTrigger(), e.getScrollType(),
				e.getScrollAmount(), e.getWheelRotation(), e.getPreciseWheelRotation());
		for (final MouseWheelListener listener : scrollPane.getMouseWheelListeners())
			if (listener != this)
				listener.mouseWheelMoved(shiftEvent);
		e.consume();
	}
}
