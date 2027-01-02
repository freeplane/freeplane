package org.freeplane.core.resources.components;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import javax.swing.KeyStroke;

import org.freeplane.core.ui.components.FreeplaneMenuBar;

public class KeystrokeAssignment {
	private static final int COMMAND_MODIFIERS = InputEvent.ALT_MASK | InputEvent.CTRL_MASK | InputEvent.META_MASK;

	private final KeyStroke defaultKeystroke;
	private final KeyStroke currentKeystroke;
	private final boolean typingStartsEditing;
	private final Function<KeyStroke, String> otherCommandFinder;

	public KeystrokeAssignment(final KeyStroke defaultKeystroke, final KeyStroke currentKeystroke,
	        final boolean typingStartsEditing, final Function<KeyStroke, String> otherCommandFinder) {
		this.defaultKeystroke = defaultKeystroke;
		this.currentKeystroke = currentKeystroke;
		this.typingStartsEditing = typingStartsEditing;
		this.otherCommandFinder = otherCommandFinder;
	}

	public KeyStroke getDefaultKeystroke() {
		return defaultKeystroke;
	}

	public KeyStroke getCurrentKeystroke() {
		return currentKeystroke;
	}

	public boolean isAssignable(final KeyStroke keystroke, final Character keyChar) {
		return keystroke == null || !typingStartsEditing || keyChar == KeyEvent.CHAR_UNDEFINED
		        || (keystroke.getModifiers() & COMMAND_MODIFIERS) != 0;
	}

	public List<String> findOverwrittenCommands(final KeyStroke keystroke, final Character keyChar) {
		final List<String> commands = new ArrayList<>();
		if (keystroke != null) {
			addOtherCommand(commands, keystroke);
			addOtherCommand(commands, FreeplaneMenuBar.derive(keystroke, keyChar));
		}
		return commands;
	}

	private void addOtherCommand(final List<String> commands, final KeyStroke keystroke) {
		final String command = otherCommandFinder.apply(keystroke);
		if (command != null && !commands.contains(command)) {
			commands.add(command);
		}
	}
}
