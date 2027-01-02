package org.freeplane.features.styles.mindmapmode.styleeditorpanel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.features.styles.PredefinedStyleTestSupport.predefinedStyleNode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.awt.Color;
import java.awt.Component;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.freeplane.core.undo.IActor;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.mindmapmode.stylespane.StyleAssignmentTestFixture;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import com.jgoodies.forms.builder.DefaultFormBuilder;
import com.jgoodies.forms.layout.FormLayout;

public class EdgeColorControlGroupTest {
    @Test
    public void revertsEdgeColorOnDefaultStyle() throws Exception {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final NodeModel style = predefinedStyleNode(MapStyleModel.DEFAULT_STYLE);
            final EdgeModel edge = EdgeModel.createEdgeModel(style);
            edge.setColor(Color.BLUE);
            fixture.select(style);

            SwingUtilities.invokeAndWait(() -> {
                final JButton revert = createControls(style);
                assertThat(revert.isVisible()).isTrue();
                assertThat(revert.isEnabled()).isTrue();

                revert.doClick(0);

                assertThat(edge.getColor()).isNull();
                assertThat(revert.isVisible()).isFalse();
                final ArgumentCaptor<IActor> colorChange = ArgumentCaptor.forClass(IActor.class);
                verify(fixture.mode).execute(colorChange.capture(), eq(style.getMap()));
                colorChange.getValue().undo();
                assertThat(edge.getColor()).isEqualTo(Color.BLUE);
            });
        }
    }

    @Test
    public void keepsUnsetEdgeColorOnDefaultStyleWhenRefreshed() throws Exception {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final NodeModel style = predefinedStyleNode(MapStyleModel.DEFAULT_STYLE);
            fixture.select(style);

            SwingUtilities.invokeAndWait(() -> {
                final JButton revert = createControls(style);

                assertThat(revert.isVisible()).isFalse();
                assertThat(EdgeModel.getModel(style)).isNull();
                verify(fixture.mode, never()).execute(any(IActor.class), eq(style.getMap()));
            });
        }
    }

    @Test
    public void preservesExistingEdgeColorRevertRulesForOtherStyles() throws Exception {
        try (StyleAssignmentTestFixture fixture = new StyleAssignmentTestFixture()) {
            final NodeModel details = predefinedStyleNode(MapStyleModel.DETAILS_STYLE);
            EdgeModel.createEdgeModel(details).setColor(Color.BLUE);
            fixture.select(details);

            SwingUtilities.invokeAndWait(() -> {
                final JButton revert = createControls(details);

                assertThat(revert.isVisible()).isTrue();
                assertThat(revert.isEnabled()).isTrue();
            });
        }
    }

    private static JButton createControls(NodeModel style) {
        final DefaultFormBuilder builder = new DefaultFormBuilder(new FormLayout("right:p, 4dlu, 40dlu, 4dlu, p", ""));
        final EdgeColorControlGroup controls = new EdgeColorControlGroup();
        controls.addControlGroup(builder);
        controls.setStyle(style, true);
        for (Component component : builder.getPanel().getComponents()) {
            if (component instanceof JButton) {
                final JButton button = (JButton) component;
                if (Boolean.TRUE.equals(button.getClientProperty(LocalModificationCounter.MARKER)))
                    return button;
            }
        }
        throw new AssertionError("Edge color Revert button not found");
    }
}
