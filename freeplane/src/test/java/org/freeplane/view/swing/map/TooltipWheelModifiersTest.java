package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.event.InputEvent;

import org.junit.Test;

public class TooltipWheelModifiersTest {

	@Test
	public void altAloneScrollsHorizontally() {
		assertThat(TooltipWheelModifiers.scrollsHorizontallyWithAlt(InputEvent.ALT_DOWN_MASK)).isTrue();
	}

	@Test
	public void noModifierDoesNotScrollHorizontally() {
		assertThat(TooltipWheelModifiers.scrollsHorizontallyWithAlt(0)).isFalse();
	}

	@Test
	public void shiftIsLeftToTheScrollPane() {
		assertThat(TooltipWheelModifiers.scrollsHorizontallyWithAlt(InputEvent.SHIFT_DOWN_MASK)).isFalse();
		assertThat(TooltipWheelModifiers.scrollsHorizontallyWithAlt(
				InputEvent.ALT_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK)).isFalse();
	}

	@Test
	public void controlWithAltDoesNotScrollHorizontally() {
		assertThat(TooltipWheelModifiers.scrollsHorizontallyWithAlt(
				InputEvent.ALT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK)).isFalse();
	}

	@Test
	public void altIsReplacedByShift() {
		assertThat(TooltipWheelModifiers.shiftInsteadOfAlt(InputEvent.ALT_DOWN_MASK))
			.isEqualTo(InputEvent.SHIFT_DOWN_MASK);
	}
}
