package org.freeplane.features.help;

import java.util.Arrays;
import java.util.Enumeration;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.tree.DefaultMutableTreeNode;

import org.freeplane.core.util.MenuUtils;
import org.freeplane.core.util.MenuUtils.MenuEntry;

class HotKeyListFilter {
	private final List<String> terms;

	HotKeyListFilter(final String query) {
		terms = split(query);
	}

	DefaultMutableTreeNode filter(final DefaultMutableTreeNode source) {
		final DefaultMutableTreeNode result = new DefaultMutableTreeNode(source.getUserObject());
		final Enumeration<?> children = source.children();
		while (children.hasMoreElements()) {
			final DefaultMutableTreeNode child = (DefaultMutableTreeNode) children.nextElement();
			if (child.isLeaf()) {
				if (matches((MenuEntry) child.getUserObject()))
					result.add(new DefaultMutableTreeNode(child.getUserObject()));
			}
			else {
				final DefaultMutableTreeNode filteredChild = filter(child);
				if (!filteredChild.isLeaf())
					result.add(filteredChild);
			}
		}
		return result;
	}

	private boolean matches(final MenuEntry entry) {
		return labelMatches(entry) || keyStrokeMatches(entry);
	}

	private boolean labelMatches(final MenuEntry entry) {
		final String label = entry.getLabel().toLowerCase();
		return terms.stream().allMatch(label::contains);
	}

	private boolean keyStrokeMatches(final MenuEntry entry) {
		if (entry.getKeyStroke() == null)
			return false;
		final List<String> keys = split(MenuUtils.formatKeyStroke(entry.getKeyStroke()));
		return terms.stream().allMatch(term -> keys.stream().anyMatch(key -> keyMatches(key, term)));
	}

	private static boolean keyMatches(final String key, final String term) {
		return requiresWholeKeyName(term) ? key.equals(term) : key.startsWith(term);
	}

	private static boolean requiresWholeKeyName(final String term) {
		return term.length() == 1 || term.chars().anyMatch(Character::isDigit);
	}

	private static List<String> split(final String text) {
		return Arrays.stream(text.toLowerCase().split("[\\s+]+"))
		    .filter(term -> !term.isEmpty())
		    .collect(Collectors.toList());
	}
}
