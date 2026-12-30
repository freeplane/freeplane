package org.freeplane.features.map.mindmapmode;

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
import java.util.List;

import javax.swing.JOptionPane;

import org.freeplane.core.ui.components.OptionalDontShowMeAgainDialog;
import org.freeplane.features.filter.FilterController;
import org.freeplane.features.map.MapFake;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

public class DeleteActionTest {
    private final MMapController mapController = mock(MMapController.class);
    private final List<NodeModel> branches = Collections.singletonList(new MapFake().addNode("branch"));
    private Controller previousController;

    @Before
    public void setUp() {
        previousController = Controller.getCurrentController();
        final Controller controller = mock(Controller.class, RETURNS_DEEP_STUBS);
        when(controller.getModeController().getMapController()).thenReturn(mapController);
        when(controller.getSelection().getSortedSelection(true)).thenReturn(branches);
        when(controller.getResourceController().getProperty("protection_filter")).thenReturn("");
        doReturn(mock(FilterController.class)).when(controller).getExtension(FilterController.class);
        Controller.setCurrentController(controller);
    }

    @After
    public void tearDown() {
        Controller.setCurrentController(previousController);
    }

    @Test
    public void deletesNothingWhenNotConfirmed() {
        deleteWithAnswer(JOptionPane.CANCEL_OPTION);

        verify(mapController, never()).deleteNodes(any());
    }

    @Test
    public void deletesSelectedBranchesWhenConfirmed() {
        deleteWithAnswer(JOptionPane.OK_OPTION);

        verify(mapController).deleteNodes(branches);
    }

    private void deleteWithAnswer(int answer) {
        try (MockedStatic<OptionalDontShowMeAgainDialog> dialog = mockStatic(OptionalDontShowMeAgainDialog.class)) {
            dialog.when(() -> OptionalDontShowMeAgainDialog.show(any(), any(), any())).thenReturn(answer);
            mock(DeleteAction.class, CALLS_REAL_METHODS).actionPerformed(null);
        }
    }
}
