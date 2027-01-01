package org.freeplane.main.application;

import java.awt.KeyEventDispatcher;
import java.awt.event.KeyEvent;

class MapViewCycleEndListener implements KeyEventDispatcher {
	private final Runnable endCycle;

	MapViewCycleEndListener(Runnable endCycle) {
		this.endCycle = endCycle;
	}

	@Override
	public boolean dispatchKeyEvent(KeyEvent event) {
		if (event.getID() == KeyEvent.KEY_RELEASED && CycleEndKey.endsCycle(event.getKeyCode(), event.getModifiersEx()))
			endCycle.run();
		return false;
	}
}
