package org.freeplane.core.resources.components;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.event.KeyEvent;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import javax.swing.KeyStroke;

import org.junit.Test;

public class KeystrokeAssignmentTest {
	private static final KeyStroke CONTROL_V = KeyStroke.getKeyStroke("control V");
	private static final KeyStroke LETTER_V = KeyStroke.getKeyStroke("V");
	private static final KeyStroke SHIFT_EQUALS = KeyStroke.getKeyStroke("shift EQUALS");
	private static final KeyStroke PLUS = KeyStroke.getKeyStroke("PLUS");

	private final Map<KeyStroke, String> otherCommands = new HashMap<>();

	private KeystrokeAssignment assignment(final boolean typingStartsEditing) {
		return new KeystrokeAssignment(null, null, typingStartsEditing, otherCommands::get);
	}

	@Test
	public void findsCommandUsingTheSameKeystroke() {
		otherCommands.put(CONTROL_V, "Paste");

		assertThat(assignment(true).findOverwrittenCommands(CONTROL_V, 'V')).containsExactly("Paste");
	}

	@Test
	public void findsCommandUsingTheTypedCharacter() {
		otherCommands.put(PLUS, "Zoom in");

		assertThat(assignment(true).findOverwrittenCommands(SHIFT_EQUALS, '+')).containsExactly("Zoom in");
	}

	@Test
	public void listsEachOverwrittenCommandOnce() {
		otherCommands.put(SHIFT_EQUALS, "First");
		otherCommands.put(PLUS, "Second");
		assertThat(assignment(true).findOverwrittenCommands(SHIFT_EQUALS, '+')).containsExactly("First", "Second");

		otherCommands.put(PLUS, "First");
		assertThat(assignment(true).findOverwrittenCommands(SHIFT_EQUALS, '+')).containsExactly("First");
	}

	@Test
	public void overwritesNothingWithFreeOrClearedKeystroke() {
		assertThat(assignment(true).findOverwrittenCommands(CONTROL_V, 'V')).isEqualTo(Collections.emptyList());
		assertThat(assignment(true).findOverwrittenCommands(null, KeyEvent.CHAR_UNDEFINED)).isEmpty();
	}

	@Test
	public void rejectsPlainCharactersOnlyWhenTypingStartsEditing() {
		assertThat(assignment(true).isAssignable(LETTER_V, 'V')).isFalse();
		assertThat(assignment(false).isAssignable(LETTER_V, 'V')).isTrue();
	}

	@Test
	public void acceptsCommandModifiersFunctionKeysAndClearedKeystroke() {
		assertThat(assignment(true).isAssignable(CONTROL_V, 'V')).isTrue();
		assertThat(assignment(true).isAssignable(KeyStroke.getKeyStroke("F2"), KeyEvent.CHAR_UNDEFINED)).isTrue();
		assertThat(assignment(true).isAssignable(null, KeyEvent.CHAR_UNDEFINED)).isTrue();
	}
}
