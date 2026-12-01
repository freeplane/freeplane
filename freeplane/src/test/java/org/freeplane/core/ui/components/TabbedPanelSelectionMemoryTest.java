package org.freeplane.core.ui.components;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JTabbedPane;

import org.junit.Test;

public class TabbedPanelSelectionMemoryTest {
	private final List<String> saved = new ArrayList<>();
	private String stored;

	private TabbedPanelSelectionMemory memoryOn(JTabbedPane tabs, boolean saving) {
		final TabbedPanelSelectionMemory memory = new TabbedPanelSelectionMemory(tabs, () -> stored, saved::add);
		tabs.addContainerListener(memory);
		tabs.addChangeListener(e -> memory.saveSelection());
		if (saving)
			memory.enableSaving();
		return memory;
	}

	private void addTab(JTabbedPane tabs, String tooltip) {
		tabs.addTab("", null, new JLabel(tooltip), tooltip);
	}

	@Test
	public void restoresSavedTabWhenItIsAdded() {
		stored = "Styles";
		final JTabbedPane tabs = new JTabbedPane();
		memoryOn(tabs, false);
		addTab(tabs, "Format");
		assertThat(tabs.getSelectedIndex()).isEqualTo(0);
		addTab(tabs, "Styles");
		assertThat(tabs.getSelectedIndex()).isEqualTo(1);
		addTab(tabs, "Calendar");
		assertThat(tabs.getSelectedIndex()).isEqualTo(1);
	}

	@Test
	public void restoresTabAddedLateByAPlugin() {
		stored = "AI";
		final JTabbedPane tabs = new JTabbedPane();
		memoryOn(tabs, false);
		addTab(tabs, "Format");
		addTab(tabs, "Styles");
		assertThat(tabs.getSelectedIndex()).isEqualTo(0);
		addTab(tabs, "AI");
		assertThat(tabs.getSelectedIndex()).isEqualTo(2);
	}

	@Test
	public void keepsDefaultTabWhenNothingIsSaved() {
		stored = null;
		final JTabbedPane tabs = new JTabbedPane();
		memoryOn(tabs, false);
		addTab(tabs, "Format");
		addTab(tabs, "Styles");
		assertThat(tabs.getSelectedIndex()).isEqualTo(0);
		assertThat(saved).isEmpty();
	}

	@Test
	public void doesNotSaveSelectionChangesWhileStartingUp() {
		stored = "Styles";
		final JTabbedPane tabs = new JTabbedPane();
		memoryOn(tabs, false);
		addTab(tabs, "Format");
		addTab(tabs, "Styles");
		assertThat(saved).isEmpty();
	}

	@Test
	public void savesSelectedTabOnceShown() {
		stored = null;
		final JTabbedPane tabs = new JTabbedPane();
		memoryOn(tabs, true);
		addTab(tabs, "Format");
		addTab(tabs, "Styles");
		saved.clear();
		tabs.setSelectedIndex(1);
		assertThat(saved).containsExactly("Styles");
	}

	@Test
	public void ignoresSavedTabMissingFromThePanel() {
		stored = "Gone";
		final JTabbedPane tabs = new JTabbedPane();
		memoryOn(tabs, false);
		addTab(tabs, "Format");
		addTab(tabs, "Styles");
		assertThat(tabs.getSelectedIndex()).isEqualTo(0);
	}
}
