package org.freeplane.core.ui.menubuilders.menu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.paint;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.solidIcon;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.withLookAndFeel;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Dimension;

import javax.swing.Action;
import javax.swing.JMenuItem;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.ActionAcceleratorManager;
import org.freeplane.core.ui.menubuilders.generic.Entry;
import org.freeplane.core.ui.menubuilders.generic.EntryAccessor;
import org.freeplane.core.ui.svgicons.DisabledButtonIconTest.RecordingLookAndFeel;
import org.junit.Test;
import org.mockito.MockedStatic;

public class EntryPopupMenuFactoryTest {
	@Test
	public void paintsDisabledPopupIconsAtTheCurrentScale() throws Exception {
		RecordingLookAndFeel style = new RecordingLookAndFeel(Color.RED);
		withLookAndFeel(style, () -> {
			ResourceController resources = mock(ResourceController.class);
			when(resources.getAcceleratorManager()).thenReturn(mock(ActionAcceleratorManager.class));
			try (MockedStatic<ResourceController> resourceController = mockStatic(ResourceController.class)) {
				resourceController.when(ResourceController::getResourceController).thenReturn(resources);
				AFreeplaneAction action = mock(AFreeplaneAction.class);
				when(action.getValue(Action.SMALL_ICON)).thenReturn(solidIcon(16, 16, Color.BLUE));
				Entry child = entry("action");
				new EntryAccessor().setAction(child, action);
				Entry root = entry("popup", child);

				JMenuItem item = (JMenuItem) new EntryPopupMenuFactory().createPopupMenu(root).getComponent(0);
				item.setEnabled(false);
				paint(item, 1.25);

				assertThat(style.inputSizes).containsExactly(new Dimension(20, 20));
			}
		});
	}

	private static Entry entry(String name, Entry... children) {
		final Entry entry = new Entry();
		entry.setName(name);
		for (final Entry child : children)
			entry.addChild(child);
		return entry;
	}

	@Test
	public void findsEntryByNameAnywhereInTheTree() {
		final Entry target = entry("menu_manageStyles", entry("a"), entry("b"));
		final Entry root = entry("main_menu", entry("file"), entry("format", entry("x"), target));

		assertThat(EntryPopupMenuFactory.findByName(root, "menu_manageStyles")).isSameAs(target);
	}

	@Test
	public void findsTheRootItselfWhenNamesMatch() {
		final Entry root = entry("main_menu");

		assertThat(EntryPopupMenuFactory.findByName(root, "main_menu")).isSameAs(root);
	}

	@Test
	public void returnsNullWhenNoEntryHasTheName() {
		assertThat(EntryPopupMenuFactory.findByName(entry("main_menu", entry("file")), "missing")).isNull();
	}
}
