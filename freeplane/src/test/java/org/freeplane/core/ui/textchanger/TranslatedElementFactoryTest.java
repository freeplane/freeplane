package org.freeplane.core.ui.textchanger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.paint;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.solidIcon;
import static org.freeplane.core.ui.svgicons.DisabledButtonIconTest.withLookAndFeel;
import static org.mockito.Mockito.mockStatic;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.event.ActionEvent;

import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JMenuItem;

import org.freeplane.core.ui.svgicons.DisabledButtonIconTest.RecordingLookAndFeel;
import org.freeplane.core.util.TextUtils;
import org.junit.Test;
import org.mockito.MockedStatic;

public class TranslatedElementFactoryTest {
    @Test
    public void paintsIconsAssignedBeforeAndAfterCreatingTranslatedControls() throws Exception {
        RecordingLookAndFeel style = new RecordingLookAndFeel(Color.RED);
        withLookAndFeel(style, () -> {
            try (MockedStatic<TextUtils> text = mockStatic(TextUtils.class)) {
                text.when(() -> TextUtils.getRawText("label")).thenReturn("Label");
                Icon initialIcon = solidIcon(16, 16, Color.BLUE);
                AbstractAction action = new AbstractAction("Action", initialIcon) {
                    @Override
                    public void actionPerformed(ActionEvent event) {
                    }
                };
                JButton button = TranslatedElementFactory.createButton(action, "label");
                JMenuItem item = TranslatedElementFactory.createMenuItem("label");
                item.setIcon(solidIcon(12, 12, Color.BLUE));

                for (AbstractButton control : new AbstractButton[] {button, item}) {
                    control.setEnabled(false);
                    paint(control, 1.25);
                }

                assertThat(style.inputSizes).containsExactly(new Dimension(20, 20), new Dimension(15, 15));
            }
        });
    }
}
