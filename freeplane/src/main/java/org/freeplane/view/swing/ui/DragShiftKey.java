package org.freeplane.view.swing.ui;

import java.awt.GraphicsEnvironment;
import java.awt.dnd.DragSource;
import java.awt.dnd.DragSourceAdapter;
import java.awt.dnd.DragSourceDragEvent;
import java.awt.dnd.DragSourceDropEvent;
import java.awt.event.InputEvent;

public class DragShiftKey extends DragSourceAdapter {
	private static final Runnable NO_LISTENER = () -> {/**/};

	public static final DragShiftKey INSTANCE = new DragShiftKey();
	static {
		if (!GraphicsEnvironment.isHeadless()) {
			DragSource dragSource = DragSource.getDefaultDragSource();
			dragSource.addDragSourceListener(INSTANCE);
			dragSource.addDragSourceMotionListener(INSTANCE);
		}
	}

	private boolean isPressed = false;
	private Runnable changeListener = NO_LISTENER;

	DragShiftKey() {
	}

	public boolean isPressed() {
		return isPressed;
	}

	public void setChangeListener(Runnable changeListener) {
		this.changeListener = changeListener;
	}

	public void removeChangeListener() {
		this.changeListener = NO_LISTENER;
	}

	@Override
	public void dragEnter(DragSourceDragEvent event) {
		update(event);
	}

	@Override
	public void dragOver(DragSourceDragEvent event) {
		update(event);
	}

	@Override
	public void dragMouseMoved(DragSourceDragEvent event) {
		update(event);
	}

	@Override
	public void dropActionChanged(DragSourceDragEvent event) {
		update(event);
	}

	@Override
	public void dragDropEnd(DragSourceDropEvent event) {
		removeChangeListener();
		isPressed = false;
	}

	private void update(DragSourceDragEvent event) {
		boolean wasPressed = isPressed;
		isPressed = (event.getGestureModifiersEx() & InputEvent.SHIFT_DOWN_MASK) != 0;
		if (wasPressed != isPressed)
			changeListener.run();
	}
}
