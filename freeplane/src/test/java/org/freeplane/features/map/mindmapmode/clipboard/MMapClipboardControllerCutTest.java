package org.freeplane.features.map.mindmapmode.clipboard;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collections;

import javax.swing.JOptionPane;

import org.freeplane.core.ui.components.OptionalDontShowMeAgainDialog;
import org.freeplane.features.filter.FilterController;
import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.mindmapmode.MMapController;
import org.freeplane.features.mode.Controller;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class MMapClipboardControllerCutTest {
    private final MMapController mapController = mock(MMapController.class);
    private Controller previousController;

    @Before
    public void setUp() {
        previousController = Controller.getCurrentController();
        final MapFake map = new MapFake();
        final Controller controller = mock(Controller.class, RETURNS_DEEP_STUBS);
        when(controller.getModeController().getMapController()).thenReturn(mapController);
        when(controller.getMap().getRootNode()).thenReturn(map.getRoot());
        when(controller.getSelection().getSortedSelection(true))
            .thenReturn(Collections.singletonList(map.addNode("branch")));
        when(controller.getResourceController().getProperty("protection_filter")).thenReturn("");
        doReturn(mock(FilterController.class)).when(controller).getExtension(FilterController.class);
        Controller.setCurrentController(controller);
    }

    @After
    public void tearDown() {
        Controller.setCurrentController(previousController);
    }

    @Test
    public void keepsNodesAndClipboardWhenNotConfirmed() {
        final MMapClipboardController clipboardController = mock(MMapClipboardController.class, CALLS_REAL_METHODS);
        try (MockedStatic<OptionalDontShowMeAgainDialog> dialog = mockStatic(OptionalDontShowMeAgainDialog.class)) {
            dialog.when(() -> OptionalDontShowMeAgainDialog.show(any(), any(), any()))
                .thenReturn(JOptionPane.CANCEL_OPTION);
            clipboardController.cut();
        }

        verify(mapController, never()).deleteNodes(any());
        verify(clipboardController, never()).setClipboardContents(any());
    }
}
