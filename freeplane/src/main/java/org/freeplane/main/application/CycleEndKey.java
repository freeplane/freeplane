package org.freeplane.main.application;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

class CycleEndKey {
	private static final int HELD_MODIFIERS = InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK
	        | InputEvent.META_DOWN_MASK;

	static boolean endsCycle(int keyCode, int modifiersEx) {
		return keyCode == KeyEvent.VK_CONTROL || keyCode == KeyEvent.VK_ALT || keyCode == KeyEvent.VK_META
		        || (modifiersEx & HELD_MODIFIERS) == 0;
	}
}
