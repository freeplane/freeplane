package org.freeplane.features.styles.mindmapmode.styleeditorpanel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Component;
import java.awt.Container;
import java.util.Arrays;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.border.TitledBorder;

import org.freeplane.core.util.TextUtils;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.mindmapmode.MLogicalStyleController;
import org.freeplane.features.styles.mindmapmode.MUIFactory;
import org.freeplane.features.styles.mindmapmode.stylespane.StylePreviewTestFixture;
import org.junit.Test;

import com.jgoodies.forms.builder.DefaultFormBuilder;
import com.jgoodies.forms.layout.FormLayout;

public class StyleControlGroupTest {

    @Test
    public void styleDropdownFillsRemainingRowWidth() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (StylePreviewTestFixture fixture = new StylePreviewTestFixture()) {
                final MUIFactory uiFactory = mock(MUIFactory.class);
                final JComboBox<String> styleBox = new JComboBox<>(new String[] {"A style with a long user-defined name"});
                when(uiFactory.createStyleBox()).thenReturn(styleBox);
                final MLogicalStyleController styleController = mock(MLogicalStyleController.class);
                when(fixture.mode.getExtension(LogicalStyleController.class)).thenReturn(styleController);
                final DefaultFormBuilder form = new DefaultFormBuilder(
                    new FormLayout("right:max(20dlu;p), 4dlu, 40dlu:grow, 4dlu, max(10dlu;p)"));
                new StyleControlGroup(true, uiFactory, fixture.mode, 12).addControlGroup(form);
                final JComponent styleRow = (JComponent) styleBox.getParent().getParent();
                final JButton reset = findResetButton(styleRow);

                assertThat(styleRow.getBorder()).isInstanceOfSatisfying(TitledBorder.class, border ->
                    assertThat(border.getTitle()).isEqualTo(TextUtils.getText("style")));

                layoutForm(form.getPanel(), 420);
                final int narrowWidth = styleBox.getWidth();
                layoutForm(form.getPanel(), 600);
                final int wideWidth = styleBox.getWidth();
                final int resetWidth = reset.getWidth();

                assertThat(wideWidth).isEqualTo(narrowWidth + 180);
                assertThat(resetWidth).isPositive();

                reset.doClick(0);
                layoutForm(form.getPanel(), 600);

                verify(styleController).setStyle(null);
                assertThat(reset.isVisible()).isFalse();
                assertThat(styleBox.getWidth()).isGreaterThanOrEqualTo(wideWidth + resetWidth);
            }
        });
    }

    private JButton findResetButton(Container row) {
        final String resetTooltip = TextUtils.getText("reset_property_text");
        return Arrays.stream(row.getComponents())
            .filter(JButton.class::isInstance)
            .map(JButton.class::cast)
            .filter(button -> resetTooltip.equals(button.getToolTipText()))
            .findFirst()
            .orElseThrow(() -> new AssertionError("Style reset button was not found"));
    }

    private void layoutForm(Container form, int width) {
        form.setSize(width, form.getPreferredSize().height);
        layoutComponents(form);
    }

    private void layoutComponents(Container container) {
        container.doLayout();
        for (Component component : container.getComponents()) {
            if (component instanceof Container)
                layoutComponents((Container) component);
        }
    }
}
