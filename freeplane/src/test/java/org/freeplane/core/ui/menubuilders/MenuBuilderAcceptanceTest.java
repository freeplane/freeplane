package org.freeplane.core.ui.menubuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import javax.swing.JPopupMenu;
import javax.swing.JToolBar;

import org.freeplane.core.ui.IUserInputListenerFactory;
import org.freeplane.core.ui.components.FreeplaneMenuBar;
import org.freeplane.core.ui.menubuilders.action.EntriesForAction;
import org.freeplane.core.ui.menubuilders.action.IAcceleratorMap;
import org.freeplane.core.ui.menubuilders.generic.BuildPhaseListener;
import org.freeplane.core.ui.menubuilders.generic.Entry;
import org.freeplane.core.ui.menubuilders.generic.EntryAccessor;
import org.freeplane.core.ui.menubuilders.generic.PhaseProcessor;
import org.freeplane.core.ui.menubuilders.menu.MenuBuildProcessFactory;
import org.freeplane.core.ui.menubuilders.menu.TestMenuBarFactory;
import org.freeplane.features.mode.Controller;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class MenuBuilderAcceptanceTest {
    @Rule public TemporaryFolder userDirectory = new TemporaryFolder();

    @Test
    public void test() throws Exception {
        try (HeadlessFreeplaneRunner freeplane = new HeadlessFreeplaneRunner(userDirectory.getRoot())) {
            freeplane.start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    getClass().getResourceAsStream("/xml/mindmapmodemenu.xml"), StandardCharsets.UTF_8))) {
                Entry menuStructure = XmlEntryStructureBuilder.buildMenuStructure(reader);
                freeplane.onEventThread(() -> buildMenu(menuStructure));
            }
        }
    }

    private void buildMenu(Entry menuStructure) {
        FreeplaneMenuBar menuBar = TestMenuBarFactory.createFreeplaneMenuBar();
        IUserInputListenerFactory input = mock(IUserInputListenerFactory.class);
        when(input.getToolBar("/main_toolbar")).thenReturn(new JToolBar());
        when(input.getNodePopupMenu()).thenReturn(new JPopupMenu());
        when(input.getMapPopup()).thenReturn(new JPopupMenu());
        when(input.getMenuBar()).thenReturn(menuBar);
        PhaseProcessor uut = new MenuBuildProcessFactory(input, Controller.getCurrentModeController(),
                new FreeplaneResourceAccessor(), mock(IAcceleratorMap.class), new EntriesForAction(),
                Collections.<BuildPhaseListener>emptyList()).getBuildProcessor();
        uut.build(menuStructure);
        assertThat(new EntryAccessor().getComponent(menuStructure.findEntry("main_menu"))).isSameAs(menuBar);
        assertThat(menuBar.getMenuCount()).isPositive();
    }
}
