package org.freeplane.view.swing.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.dnd.DragSourceDragEvent;
import java.awt.dnd.DragSourceDropEvent;
import java.awt.event.InputEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class DragShiftKeyTest {
	private final DragShiftKey uut = new DragShiftKey();
	private final List<Boolean> states = new ArrayList<>();

	@Test
	public void notifiesWhenShiftChangesWithoutMovement() {
		uut.setChangeListener(() -> states.add(uut.isPressed()));
		uut.dragEnter(event(0));
		uut.dropActionChanged(event(InputEvent.SHIFT_DOWN_MASK));
		uut.dragMouseMoved(event(InputEvent.SHIFT_DOWN_MASK));
		uut.dropActionChanged(event(0));
		assertThat(states).isEqualTo(Arrays.asList(true, false));
	}

	@Test
	public void isReleasedAfterDragEnds() {
		uut.setChangeListener(() -> states.add(uut.isPressed()));
		uut.dragOver(event(InputEvent.SHIFT_DOWN_MASK));
		uut.dragDropEnd(mock(DragSourceDropEvent.class));
		assertThat(uut.isPressed()).isFalse();
		uut.dragOver(event(InputEvent.SHIFT_DOWN_MASK));
		assertThat(states).isEqualTo(Arrays.asList(true));
	}

	private DragSourceDragEvent event(int modifiers) {
		DragSourceDragEvent event = mock(DragSourceDragEvent.class);
		when(event.getGestureModifiersEx()).thenReturn(modifiers | InputEvent.BUTTON1_DOWN_MASK);
		return event;
	}
}
