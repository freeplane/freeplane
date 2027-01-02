package org.freeplane.features.help;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

import javax.swing.KeyStroke;
import javax.swing.tree.DefaultMutableTreeNode;

import org.freeplane.core.util.MenuUtils.MenuEntry;
import org.junit.Test;

public class HotKeyListFilterTest {
	private final DefaultMutableTreeNode root = menu("Main menu",
	    menu("File",
	        command("Save map", KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK),
	        command("Print", KeyEvent.VK_P, InputEvent.CTRL_DOWN_MASK)),
	    menu("Help",
	        command("Command search", KeyEvent.VK_F1, InputEvent.CTRL_DOWN_MASK),
	        command("Edit styles", KeyEvent.VK_F11, InputEvent.CTRL_DOWN_MASK),
	        command("Go to root", KeyEvent.VK_ESCAPE, 0)));

	@Test
	public void emptyQueryKeepsAllCommands() {
		assertThat(filteredLabels(" ")).containsExactly("Save map", "Print", "Command search", "Edit styles", "Go to root");
	}

	@Test
	public void findsCommandByPartOfItsNameIgnoringCase() {
		assertThat(filteredLabels("SEARCH")).containsExactly("Command search");
	}

	@Test
	public void requiresAllWordsOfTheCommandName() {
		assertThat(filteredLabels("map save")).containsExactly("Save map");
	}

	@Test
	public void findsCommandByKeyCombinationWrittenWithPlus() {
		assertThat(filteredLabels("ctrl+s")).containsExactly("Save map");
	}

	@Test
	public void findsCommandByKeyCombinationWrittenWithSpace() {
		assertThat(filteredLabels("ctrl f1")).containsExactly("Command search");
	}

	@Test
	public void doesNotConfuseFunctionKeysSharingTheirBeginning() {
		assertThat(filteredLabels("f1")).containsExactly("Command search");
	}

	@Test
	public void findsCommandByBeginningOfKeyName() {
		assertThat(filteredLabels("esc")).containsExactly("Go to root");
	}

	@Test
	public void removesSubmenusWithoutMatchingCommands() {
		final DefaultMutableTreeNode filtered = new HotKeyListFilter("print").filter(root);

		assertThat(filtered.getChildCount()).isEqualTo(1);
	}

	@Test
	public void keepsSourceTreeUnchanged() {
		new HotKeyListFilter("print").filter(root);

		assertThat(root.getChildCount()).isEqualTo(2);
		assertThat(root.getFirstChild().getChildCount()).isEqualTo(2);
	}

	private List<String> filteredLabels(final String query) {
		final List<String> labels = new ArrayList<>();
		final Enumeration<?> nodes = new HotKeyListFilter(query).filter(root).preorderEnumeration();
		while (nodes.hasMoreElements()) {
			final DefaultMutableTreeNode node = (DefaultMutableTreeNode) nodes.nextElement();
			if (node.isLeaf())
				labels.add(((MenuEntry) node.getUserObject()).getLabel());
		}
		return labels;
	}

	private static DefaultMutableTreeNode menu(final String label, final DefaultMutableTreeNode... children) {
		final DefaultMutableTreeNode node = new DefaultMutableTreeNode(new MenuEntry(label, null));
		for (final DefaultMutableTreeNode child : children)
			node.add(child);
		return node;
	}

	private static DefaultMutableTreeNode command(final String label, final int keyCode, final int modifiers) {
		return new DefaultMutableTreeNode(
		    new MenuEntry(label, label, null, KeyStroke.getKeyStroke(keyCode, modifiers), null));
	}
}
