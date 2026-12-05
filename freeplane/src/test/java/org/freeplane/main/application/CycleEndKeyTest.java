package org.freeplane.main.application;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import org.junit.Test;

public class CycleEndKeyTest {
	@Test
	public void releasingControlEndsTheCycle() {
		assertTrue(CycleEndKey.endsCycle(KeyEvent.VK_CONTROL, InputEvent.CTRL_DOWN_MASK));
		assertTrue(CycleEndKey.endsCycle(KeyEvent.VK_CONTROL, 0));
	}

	@Test
	public void releasingTabWhileControlIsHeldDoesNotEndTheCycle() {
		assertFalse(CycleEndKey.endsCycle(KeyEvent.VK_TAB, InputEvent.CTRL_DOWN_MASK));
		assertFalse(CycleEndKey.endsCycle(KeyEvent.VK_TAB, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK));
	}

	@Test
	public void releasingAKeyWithoutAnyHeldModifierEndsTheCycle() {
		assertTrue(CycleEndKey.endsCycle(KeyEvent.VK_TAB, 0));
		assertTrue(CycleEndKey.endsCycle(KeyEvent.VK_F6, InputEvent.SHIFT_DOWN_MASK));
	}

	@Test
	public void releasingShiftWhileControlIsHeldDoesNotEndTheCycle() {
		assertFalse(CycleEndKey.endsCycle(KeyEvent.VK_SHIFT, InputEvent.CTRL_DOWN_MASK));
	}
}
