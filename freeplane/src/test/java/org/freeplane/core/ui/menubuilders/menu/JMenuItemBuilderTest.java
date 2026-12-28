package org.freeplane.core.ui.menubuilders.menu;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.paint;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.solidIcon;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.assertDisabledIconRendersAt125Percent;

import java.awt.Color;
import java.util.Collections;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.Action;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.AFreeplaneAction;
import org.freeplane.core.ui.AccelerateableAction;
import org.freeplane.core.ui.components.FreeplaneMenuBar;
import org.freeplane.core.ui.components.JAutoCheckBoxMenuItem;
import org.freeplane.core.ui.menubuilders.action.AcceleratebleActionProvider;
import org.freeplane.core.ui.menubuilders.action.IAcceleratorMap;
import org.freeplane.core.ui.menubuilders.generic.Entry;
import org.freeplane.core.ui.menubuilders.generic.EntryAccessor;
import org.freeplane.core.ui.menubuilders.generic.EntryPopupListener;
import org.freeplane.core.ui.menubuilders.generic.ResourceAccessor;
import org.freeplane.core.ui.svgicons.DisabledButtonIconTest.RecordingIcon;
import org.freeplane.core.ui.svgicons.SVGIconTestSupport;
import org.freeplane.core.util.Compat;
import org.freeplane.features.mode.Controller;
import org.hamcrest.CoreMatchers;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mockito;

public class JMenuItemBuilderTest {
	private Controller previousController;

	private Entry actionEntry;
	private AFreeplaneAction action;
	private Entry menuEntry;
	private JMenu menu;
	private JMenuItemBuilder menuActionGroupBuilder;
	private EntryPopupListener popupListener;
	private Entry groupEntry;
	private ResourceAccessor resourceAccessorMock;
	private IAcceleratorMap accelerators;
	private AcceleratebleActionProvider acceleratebleActionProvider;

	private JMenuItem getFirstSubMenuItem(Entry entry) {
		JMenu menu = (JMenu) new EntryAccessor().getComponent(entry);
		final JMenuItem menuItem = (JMenuItem) menu.getPopupMenu().getComponent(0);
		return menuItem;
	}

	@Before
	public void setup() {
		previousController = Controller.getCurrentController();
		Controller controller = mock(Controller.class);
		ResourceController resources = mock(ResourceController.class);
		SVGIconTestSupport.configureIconProperties(resources);
		when(controller.getResourceController()).thenReturn(resources);
		Controller.setCurrentController(controller);
		actionEntry = new Entry();
		action = Mockito.mock(AFreeplaneAction.class);
		actionEntry.setName("action");
		when(action.getKey()).thenReturn("action");
		when(action.getRawText()).thenReturn("action");
		new EntryAccessor().setAction(actionEntry, action);

		menuEntry = new Entry();
		menuEntry.setName("menu");
		groupEntry = new Entry();
		menu = new JMenu();
		popupListener = mock(EntryPopupListener.class);
		resourceAccessorMock = mock(ResourceAccessor.class);
		when(resourceAccessorMock.getRawText(anyString())).thenReturn("");
		when(resourceAccessorMock.getRawText("menu")).thenReturn("menu");
		accelerators = mock(IAcceleratorMap.class);
		acceleratebleActionProvider = new AcceleratebleActionProvider();
		menuActionGroupBuilder = new JMenuItemBuilder(popupListener, accelerators, acceleratebleActionProvider,
		    resourceAccessorMock);
	}

	@After
	public void restoreController() {
		Controller.setCurrentController(previousController);
	}

	@Test
	public void paintsDisabledIconsAcrossMenuBuilders() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			Icon source = solidIcon(16, 16, Color.BLUE);
			when(action.getValue(Action.SMALL_ICON)).thenReturn(source);
			when(resourceAccessorMock.getBooleanProperty(EntryAccessor.SHOW_MENU_ICONS_PROPERTY, true)).thenReturn(true);
			EntryAccessor accessor = new EntryAccessor(resourceAccessorMock);
			accessor.setComponent(menuEntry, menu);
			menuEntry.addChild(actionEntry);
			menuActionGroupBuilder.visit(actionEntry);
			JMenuItem actionItem = (JMenuItem) accessor.getComponent(actionEntry);

			when(action.isSelectable()).thenReturn(true);
			MenuActionComponentProvider regularMenus = new MenuActionComponentProvider(accelerators,
					acceleratebleActionProvider, resourceAccessorMock);
			JMenuItem checkBox = (JMenuItem) regularMenus.createComponent(actionEntry);
			MenuRadioActionComponentProvider radioMenus = new MenuRadioActionComponentProvider(accelerators,
					acceleratebleActionProvider, resourceAccessorMock, new ButtonGroup());
			JMenuItem radio = (JMenuItem) radioMenus.createComponent(actionEntry);

			Entry submenuEntry = new Entry();
			submenuEntry.setName("menu");
			accessor.setIcon(submenuEntry, source);
			menuEntry.addChild(submenuEntry);
			menuActionGroupBuilder.visit(submenuEntry);
			JMenuItem submenu = (JMenuItem) accessor.getComponent(submenuEntry);
			for (JMenuItem item : new JMenuItem[] {actionItem, checkBox, radio, submenu})
				assertDisabledIconRendersAt125Percent(item, 16);

			RecordingIcon hidden = new RecordingIcon(16);
			when(action.getValue(Action.SMALL_ICON)).thenReturn(hidden);
			when(resourceAccessorMock.getBooleanProperty(EntryAccessor.SHOW_MENU_ICONS_PROPERTY, true)).thenReturn(false);
			JMenuItem itemWithHiddenIcon = (JMenuItem) regularMenus.createComponent(actionEntry);
			itemWithHiddenIcon.setEnabled(false);
			paint(itemWithHiddenIcon, 1.25);
			org.assertj.core.api.Assertions.assertThat(itemWithHiddenIcon.getIcon()).isNull();
			hidden.assertNotPainted();
		});
	}

	@Test
	public void createsMenuButtonWithAction() {
		new EntryAccessor().setComponent(menuEntry, menu);
		menuEntry.addChild(actionEntry);
		menuActionGroupBuilder.visit(actionEntry);

		JMenuItem item = (JMenuItem)new EntryAccessor().getComponent(actionEntry);

		assertThatMenuItemHasCorrectAction(item);
		assertThat(item.getParent(), CoreMatchers.equalTo(menu.getPopupMenu()));
	}

	@Test
	public void createsMenuButtonWithAcceleratedAction() {
		final EntryAccessor entryAccessor = new EntryAccessor();
		entryAccessor.setComponent(menuEntry, menu);
		menuEntry.addChild(actionEntry);
		final KeyStroke keyStroke = KeyStroke.getKeyStroke('A');
		when(accelerators.getAccelerator(action)).thenReturn(keyStroke);
		menuActionGroupBuilder.visit(actionEntry);
		JMenuItem item = (JMenuItem) new EntryAccessor().getComponent(actionEntry);
		assertThat(item.getAccelerator(), equalTo(keyStroke));
	}

	@Test
	public void createsMenuItemWithSelectableAction() {
		menuEntry.addChild(actionEntry);
		when(action.isSelectable()).thenReturn(true);
		new EntryAccessor().setComponent(menuEntry, menu);
		menuActionGroupBuilder.visit(actionEntry);

		JAutoCheckBoxMenuItem item = (JAutoCheckBoxMenuItem)new EntryAccessor().getComponent(actionEntry);

		final AccelerateableAction itemAction = (AccelerateableAction) item.getAction();
		assertThat(itemAction.getOriginalAction(), CoreMatchers.<Action> equalTo(action));
		assertThat(item.getParent(), CoreMatchers.equalTo(menu.getPopupMenu()));
	}

	@Test
	public void createsMenuSeparator() {
		new EntryAccessor().setComponent(menuEntry, menu);
		Entry separatorEntry = new Entry();
		separatorEntry.setBuilders(Collections.singletonList("separator"));
		menuEntry.addChild(separatorEntry);

		menuActionGroupBuilder.visit(separatorEntry);

		JPopupMenu.Separator separator = (JPopupMenu.Separator)new EntryAccessor().getComponent(separatorEntry);

		assertThat(separator.getParent(), CoreMatchers.equalTo(menu.getPopupMenu()));
	}

	@Test
	public void createsSubmenuWithoutAction() {
		Entry parentMenuEntry = new Entry();
		final JMenu parentMenu = new JMenu();
		new EntryAccessor().setComponent(parentMenuEntry, parentMenu);
		parentMenuEntry.addChild(menuEntry);
		menuEntry.addChild(actionEntry);

		menuActionGroupBuilder.visit(menuEntry);

		JMenu item = (JMenu)new EntryAccessor().getComponent(menuEntry);
		assertThat(item.getParent(), CoreMatchers.equalTo(parentMenu.getPopupMenu()));
	}

	@Test
	public void createsMainMenuWithoutAction() {
		Entry parentMenuEntry = new Entry();
		final FreeplaneMenuBar parentMenu = TestMenuBarFactory.createFreeplaneMenuBar();
		new EntryAccessor().setComponent(parentMenuEntry, parentMenu);
		parentMenuEntry.addChild(menuEntry);
		menuEntry.addChild(actionEntry);

		menuActionGroupBuilder.visit(menuEntry);

		JMenu item = (JMenu)new EntryAccessor().getComponent(menuEntry);
		assertThat(item.getParent(), CoreMatchers.equalTo(parentMenu));
	}

	@Test
	public void createsSubmenuWithAction() {

		Entry parentMenuEntry = new Entry();
		final JMenu parentMenu = new JMenu();
		new EntryAccessor().setComponent(parentMenuEntry, parentMenu);
		parentMenuEntry.addChild(menuEntry);
		menuEntry.addChild(actionEntry);
		new EntryAccessor().setAction(menuEntry, action);

		menuActionGroupBuilder.visit(menuEntry);

		final JMenuItem menuItem = getFirstSubMenuItem(menuEntry);
		assertThatMenuItemHasCorrectAction(menuItem);
	}

	@Test
	public void createsGroupWithAction() {
		Entry parentMenuEntry = new Entry();
		final JMenu parentMenu = new JMenu();
		new EntryAccessor().setComponent(parentMenuEntry, parentMenu);
		parentMenuEntry.addChild(groupEntry);
		groupEntry.addChild(actionEntry);
		new EntryAccessor().setAction(groupEntry, action);
		menuActionGroupBuilder.visit(groupEntry);
		final JMenuItem menuItem = getFirstSubMenuItem(groupEntry);
		assertThatMenuItemHasCorrectAction(menuItem);
	}

	private void assertThatMenuItemHasCorrectAction(final JMenuItem menuItem) {
	    final AccelerateableAction itemAction = (AccelerateableAction) menuItem.getAction();
		assertThat(itemAction.getOriginalAction(), CoreMatchers.<Action> equalTo(action));
    }

	@Test
	public void whenPopupMenuBecomesVisible_itsOwnPopupListenerIsCalled() {
		if(Compat.isMacOsX())
			return;
		menuEntry.addChild(actionEntry);

		menuActionGroupBuilder.visit(menuEntry);

		JMenu item = (JMenu)new EntryAccessor().getComponent(menuEntry);
		item.getPopupMenu().setVisible(true);
		verify(popupListener).childEntriesWillBecomeVisible(menuEntry);
	}


	@Test
	public void whenPopupMenuBecomesVisible_itsChildActionPopupListenerIsCalled() {
		if(Compat.isMacOsX())
			return;
		menuEntry.addChild(actionEntry);
		menuActionGroupBuilder.visit(menuEntry);
		JMenu item = (JMenu) new EntryAccessor().getComponent(menuEntry);
		item.getPopupMenu().setVisible(true);
		verify(popupListener).childEntriesWillBecomeVisible(actionEntry);
	}

	@Test
	public void whenNoPopupMenuBecomesVisible_PopupListenerIsNotCalled() {
		menuActionGroupBuilder.visit(menuEntry);
		verify(popupListener, never()).childEntriesWillBecomeVisible(Mockito.any());
	}

	@Test
	public void whenPopupMenuBecomesVisible_itsChildGroupPopupListenerIsCalled() {
		if(Compat.isMacOsX())
			return;
		menuEntry.addChild(groupEntry);
		menuActionGroupBuilder.visit(menuEntry);
		JMenu menu = (JMenu) new EntryAccessor().getComponent(menuEntry);
		menu.getPopupMenu().setVisible(true);
		verify(popupListener).childEntriesWillBecomeVisible(groupEntry);
	}

	@Test
	public void whenPopupMenuBecomesInvisible_popupListenerIsCalled() throws Exception {
		if(Compat.isMacOsX())
			return;
		Entry parentMenuEntry = new Entry();
		final JMenu parentMenu = new JMenu();
		new EntryAccessor().setComponent(parentMenuEntry, parentMenu);
		parentMenuEntry.addChild(menuEntry);
		menuEntry.addChild(actionEntry);

		menuActionGroupBuilder.visit(menuEntry);

		JMenu item = (JMenu)new EntryAccessor().getComponent(menuEntry);
		item.getPopupMenu().setVisible(true);
		item.getPopupMenu().setVisible(false);
		Thread.sleep(100);
		SwingUtilities.invokeAndWait(new Runnable() {
			@Override
			public void run() {
			}
		});

		verify(popupListener).childEntriesHidden(menuEntry);
	}
}
