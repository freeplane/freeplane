package org.freeplane.view.swing.ui.mindmapmode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.event.KeyEvent;

import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.freeplane.core.util.Compat;
import org.freeplane.features.map.mindmapmode.DeleteAction;
import org.freeplane.view.swing.map.link.ConnectorView;
import org.junit.Test;
import org.mockito.MockedStatic;

public class SelectedConnectorListenerTest extends ConnectorMouseTestSupport {
    @Test
    public void macDeleteRemovesTheConnectorInsteadOfPassingBackspaceToTheNode() throws Exception {
        when(accelerators.getAccelerator(DeleteAction.NAME)).thenReturn(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0));

        SwingUtilities.invokeAndWait(() -> {
            connectorView.enableControlPoints();
            SelectedConnectorListener.install(view, () -> {});
            try (MockedStatic<Compat> platform = mockStatic(Compat.class, CALLS_REAL_METHODS)) {
                platform.when(Compat::isMacOsX).thenReturn(true);

                KeyEvent delete = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_BACK_SPACE);

                assertThat(delete.isConsumed()).isTrue();
                verify(links).removeArrowLink(connector);
            }
        });
    }

    @Test
    public void heldDeleteDoesNotPassThroughToThePreviousNodeSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            connectorView.enableControlPoints();
            SelectedConnectorListener.install(view, () -> {});

            KeyEvent firstPress = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_DELETE);
            KeyEvent repeat = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_DELETE);
            KeyEvent release = key(KeyEvent.KEY_RELEASED, KeyEvent.VK_DELETE);
            KeyEvent nextPress = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_DELETE);

            assertThat(firstPress.isConsumed()).isTrue();
            assertThat(repeat.isConsumed()).isTrue();
            assertThat(release.isConsumed()).isTrue();
            assertThat(nextPress.isConsumed()).isFalse();
            assertThat(ConnectorView.selectedConnector(view)).isNull();
            verify(links).removeArrowLink(connector);
        });
    }

    @Test
    public void deleteDoesNotRemoveTheConnectorWhenDeleteActionHasNoHotKey() throws Exception {
        when(accelerators.getAccelerator(DeleteAction.NAME)).thenReturn(null);

        SwingUtilities.invokeAndWait(() -> {
            connectorView.enableControlPoints();
            SelectedConnectorListener.install(view, () -> {});

            KeyEvent delete = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_DELETE);

            assertThat(delete.isConsumed()).isFalse();
            assertThat(ConnectorView.selectedConnector(view)).isNull();
            verify(links, never()).removeArrowLink(connector);
        });
    }
}
