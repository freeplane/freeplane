package org.freeplane.core.ui.components;

import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.HierarchyListener;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.JTabbedPane;

public class TabbedPanelSelectionMemory implements ContainerListener, HierarchyListener {
	private final JTabbedPane tabs;
	private final Supplier<String> savedTabLoader;
	private final Consumer<String> selectedTabSaver;
	private boolean restored;
	private boolean saving;

	public static TabbedPanelSelectionMemory install(JTabbedPane tabs, Supplier<String> savedTabLoader, Consumer<String> selectedTabSaver) {
		final TabbedPanelSelectionMemory memory = new TabbedPanelSelectionMemory(tabs, savedTabLoader, selectedTabSaver);
		tabs.addContainerListener(memory);
		tabs.addHierarchyListener(memory);
		tabs.addChangeListener(e -> memory.saveSelection());
		memory.restoreSelection();
		return memory;
	}

	TabbedPanelSelectionMemory(JTabbedPane tabs, Supplier<String> savedTabLoader, Consumer<String> selectedTabSaver) {
		this.tabs = tabs;
		this.savedTabLoader = savedTabLoader;
		this.selectedTabSaver = selectedTabSaver;
		this.saving = tabs.isShowing();
	}

	void restoreSelection() {
		if (restored)
			return;
		final String savedTab = savedTabLoader.get();
		if (savedTab == null || savedTab.isEmpty()) {
			restored = true;
			return;
		}
		for (int i = 0; i < tabs.getTabCount(); i++) {
			if (savedTab.equals(tabs.getToolTipTextAt(i))) {
				restored = true;
				if (tabs.getSelectedIndex() != i)
					tabs.setSelectedIndex(i);
				return;
			}
		}
	}

	void saveSelection() {
		if (!saving)
			return;
		final int selectedIndex = tabs.getSelectedIndex();
		if (selectedIndex < 0)
			return;
		final String tooltip = tabs.getToolTipTextAt(selectedIndex);
		if (tooltip != null) {
			restored = true;
			selectedTabSaver.accept(tooltip);
		}
	}

	@Override
	public void componentAdded(ContainerEvent e) {
		restoreSelection();
	}

	@Override
	public void componentRemoved(ContainerEvent e) {
	}

	@Override
	public void hierarchyChanged(HierarchyEvent e) {
		if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && tabs.isShowing()) {
			enableSaving();
		}
	}

	void enableSaving() {
		restoreSelection();
		saving = true;
	}
}
