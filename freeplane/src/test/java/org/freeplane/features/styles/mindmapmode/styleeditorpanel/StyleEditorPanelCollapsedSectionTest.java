package org.freeplane.features.styles.mindmapmode.styleeditorpanel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.freeplane.api.Dash;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.resources.components.CollapsibleSections;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.map.INodeSelectionListener;
import org.freeplane.features.map.MapController;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.styles.mindmapmode.styleeditorpanel.StyleEditorPanel.StyleEditorPanelSize;
import org.freeplane.features.styles.mindmapmode.stylespane.StyleAssignmentTestFixture;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

public class StyleEditorPanelCollapsedSectionTest {
    private static final String EDGE_SECTION = "OptionPanel.separator.EdgeControls";
    private StyleAssignmentTestFixture fixture;
    private NodeModel primary;

    @Before
    public void setUp() {
        fixture = new StyleAssignmentTestFixture();
        final Controller controller = Controller.getCurrentController();
        primary = controller.getSelection().getSelected();
        when(fixture.mode.getController()).thenReturn(controller);
        when(fixture.mode.canEdit(primary.getMap())).thenReturn(true);
        when(controller.getSelection().size()).thenReturn(1);
        when(ResourceController.getResourceController().getEnumProperty("styleEditorPanelSize", StyleEditorPanelSize.MEDIUM))
            .thenReturn(StyleEditorPanelSize.MEDIUM);
        EdgeModel.createEdgeModel(primary).setDash(Dash.DASHES);
    }

    @After
    public void closeFixture() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> LocalModificationTracker.publish(null, 0, Collections.emptyList()));
            SwingUtilities.invokeAndWait(() -> {});
        }
        finally {
            if (fixture != null)
                fixture.close();
        }
    }

    @Test
    public void reopeningUsesLocalValuesOfTheNewlySelectedNode() throws Exception {
        final NodeModel second = new NodeModel(primary.getMap());
        second.setParent(primary.getParentNode());
        EdgeModel.createEdgeModel(second).setColor(Color.BLUE);

        SwingUtilities.invokeAndWait(() -> {
            try (FormatSection edge = openEdgeSection()) {
                assertThat(edge.revertDash.isVisible()).isTrue();
                assertThat(edge.revertColor.isVisible()).isFalse();
                click(edge.header);
                assertThat(edge.revertDash.isVisible()).isFalse();
                fixture.select(second);
                edge.listener.onSelect(second);

                click(edge.header);

                assertThat(edge.revertDash.isVisible()).isFalse();
                assertThat(edge.revertColor.isVisible()).isTrue();
            }
        });
    }

    @Test
    public void reopeningReflectsAChangeToTheSameNode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (FormatSection edge = openEdgeSection()) {
                click(edge.header);
                EdgeModel.getModel(primary).setDash(null);
                fixture.mode.getMapController().nodeChanged(primary, EdgeModel.class, Dash.DASHES, null);

                CollapsibleSections.expandSectionContaining(edge.revertDash);

                assertThat(edge.revertDash.isVisible()).isFalse();
                assertThat(LocalModificationTracker.countFor(primary)).isZero();
            }
        });
    }

    @Test
    public void reopeningWithNoSelectedNodeKeepsControlsDisabled() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try (FormatSection edge = openEdgeSection()) {
                click(edge.header);
                fixture.select();

                click(edge.header);

                assertThat(edge.revertDash.isEnabled()).isFalse();
                assertThat(edge.revertColor.isEnabled()).isFalse();
            }
        });
    }

    private FormatSection openEdgeSection() {
        final StyleEditorPanel panel = new StyleEditorPanel(fixture.mode, null, false);
        panel.controlGroups = new ControlGroup[] {new GroupSeparator(EDGE_SECTION),
            new EdgeDashControlGroup(), new EdgeColorControlGroup()};
        final MapController maps = fixture.mode.getMapController();
        clearInvocations(maps);
        panel.addNotify();
        final ArgumentCaptor<INodeSelectionListener> listener = ArgumentCaptor.forClass(INodeSelectionListener.class);
        verify(maps).addNodeSelectionListener(listener.capture());
        listener.getValue().onSelect(primary);
        final Container form = (Container) panel.getComponent(0);
        final JLabel header = findLabel(form);
        final List<JButton> reverts = new ArrayList<>();
        for (Component component : form.getComponents()) {
            if (component instanceof JButton && Boolean.TRUE.equals(((JButton) component).getClientProperty(LocalModificationCounter.MARKER)))
                reverts.add((JButton) component);
        }
        assertThat(reverts).hasSize(2);
        return new FormatSection(panel, header, reverts.get(0), reverts.get(1), listener.getValue());
    }

    private static JLabel findLabel(Container form) {
        for (Component component : form.getComponents()) {
            if (component instanceof Container) {
                for (Component child : ((Container) component).getComponents()) {
                    if (child instanceof JLabel && EDGE_SECTION.equals(((JLabel) child).getText()))
                        return (JLabel) child;
                }
            }
        }
        throw new AssertionError("Edge section header not found");
    }

    private static void click(Component component) {
        component.dispatchEvent(new MouseEvent(component, MouseEvent.MOUSE_CLICKED, 0, 0,
            4, 4, 4, 4, 1, false, MouseEvent.BUTTON1));
    }

    private static class FormatSection implements AutoCloseable {
        final StyleEditorPanel panel;
        final JLabel header;
        final JButton revertDash;
        final JButton revertColor;
        final INodeSelectionListener listener;

        FormatSection(StyleEditorPanel panel, JLabel header, JButton revertDash, JButton revertColor,
                      INodeSelectionListener listener) {
            this.panel = panel;
            this.header = header;
            this.revertDash = revertDash;
            this.revertColor = revertColor;
            this.listener = listener;
        }

        @Override
        public void close() {
            CollapsibleSections.expandSectionContaining(revertDash);
            panel.removeNotify();
        }
    }
}
