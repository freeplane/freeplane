package org.freeplane.core.ui.textchanger;

import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.assertDisabledIconRendersAt125Percent;
import static org.mockito.Mockito.mockStatic;

import java.awt.event.ActionEvent;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.freeplane.core.ui.svgicons.DisabledButtonIconTest.RecordingIcon;
import org.freeplane.core.util.TextUtils;
import org.junit.Test;
import org.mockito.MockedStatic;

public class TranslatedElementFactoryTest {
    @Test
    public void paintsIconsAssignedBeforeAndAfterCreatingTranslatedControls() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (MockedStatic<TextUtils> text = mockStatic(TextUtils.class)) {
                text.when(() -> TextUtils.getRawText("label")).thenReturn("Label");
                RecordingIcon initialIcon = new RecordingIcon(16);
                AbstractAction action = new AbstractAction("Action", initialIcon) {
                    @Override
                    public void actionPerformed(ActionEvent event) {
                    }
                };
                JButton button = TranslatedElementFactory.createButton(action, "label");
                JMenuItem item = TranslatedElementFactory.createMenuItem("label");
                RecordingIcon laterIcon = new RecordingIcon(12);
                item.setIcon(laterIcon);

                assertDisabledIconRendersAt125Percent(button, 16);
                assertDisabledIconRendersAt125Percent(item, 12);
            }
        });
    }
}
