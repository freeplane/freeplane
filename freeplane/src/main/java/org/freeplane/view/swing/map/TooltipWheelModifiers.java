package org.freeplane.view.swing.map;

import java.awt.event.InputEvent;

class TooltipWheelModifiers {
	static boolean scrollsHorizontallyWithAlt(int modifiersEx) {
		return (modifiersEx & InputEvent.ALT_DOWN_MASK) != 0
				&& (modifiersEx & InputEvent.SHIFT_DOWN_MASK) == 0
				&& (modifiersEx & InputEvent.CTRL_DOWN_MASK) == 0;
	}

	static int shiftInsteadOfAlt(int modifiersEx) {
		return (modifiersEx & ~InputEvent.ALT_DOWN_MASK) | InputEvent.SHIFT_DOWN_MASK;
	}
}
