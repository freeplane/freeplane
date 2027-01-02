package org.freeplane.features.styles.mindmapmode.styleeditorpanel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;

import java.awt.Color;
import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayer;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.nodestyle.NodeStyleModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.mindmapmode.stylespane.StyleAssignmentTestFixture;
import org.freeplane.features.styles.mindmapmode.stylespane.StylesPanel;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import com.jgoodies.forms.builder.DefaultFormBuilder;
import com.jgoodies.forms.layout.FormLayout;

public class LocalModificationMenuTest {
    private static final String FONT_SIZE = "OptionPanel." + FontSizeControlGroup.NODE_FONT_SIZE;
    private static final String BOLD = "OptionPanel." + FontBoldControlGroup.NODE_FONT_BOLD;
    private StyleAssignmentTestFixture fixture;
    private NodeModel primary;
    private NodeModel secondary;
    private NodeModel withoutLocalSize;
    private NodeModel unselected;

    @Before
    public void setUp() {
        fixture = new StyleAssignmentTestFixture();
        primary = Controller.getCurrentController().getSelection().getSelected();
        secondary = newSibling();
        withoutLocalSize = newSibling();
        unselected = newSibling();
        fixture.select(primary, secondary, withoutLocalSize);
        final IStyle style = fixture.addStyle("Current style");
        LogicalStyleModel.createExtension(primary).setStyle(style);
        NodeStyleModel.createNodeStyleModel(fixture.definition(style)).setFontSize(18);
        NodeStyleModel.createNodeStyleModel(primary).setFontSize(18);
        NodeStyleModel.createNodeStyleModel(secondary).setFontSize(22);
        NodeStyleModel.createNodeStyleModel(unselected).setFontSize(28);
        EdgeModel.createEdgeModel(secondary).setColor(Color.BLUE);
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
    public void countsAndListsOnlyThePrimaryNodesLocalValues() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            publishFormatProperties();

            final JPopupMenu menu = LocalModificationMenu.createMenu(primary);

            assertThat(LocalModificationTracker.countFor(primary)).isEqualTo(1);
            assertThat(LocalModificationTracker.countFor(secondary)).isZero();
            assertThat(itemLabels(menu)).containsExactly(FONT_SIZE);
            assertThat(revertAll(menu).getToolTipText()).isEqualTo("format_panel.local_modifications_revert_all");
            assertThat(LocalModificationMenu.createMenu(secondary)).isNull();
        });
    }

    @Test
    public void revertsOneListedPropertyOnAllSelectedNodes() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            final ControlGroup[] controls = publishFormatProperties();
            final StyleBoxModificationLayer layer = new StyleBoxModificationLayer(() -> primary, UITools.DEFAULT_SCALER);
            final JLayer<JComponent> formatBadge = layer.wrap(new JComboBox<>());
            formatBadge.setSize(240, 32);
            final StylesPanel styles = fixture.openStylesPanel();
            final JList<?> rows = styleRows(styles);
            final AtomicReference<JPopupMenu> displayed = new AtomicReference<>();
            try (MockedStatic<LocalModificationMenu> menuDisplay = mockStatic(LocalModificationMenu.class, CALLS_REAL_METHODS)) {
                menuDisplay.when(() -> LocalModificationMenu.show(any(), anyInt(), anyInt(), any()))
                    .thenAnswer(call -> {
                        displayed.set(LocalModificationMenu.createMenu(call.getArgument(3)));
                        return null;
                    });
                final Rectangle formatMarker = layer.markerBounds(formatBadge);
                formatBadge.getUI().eventDispatched(press(formatBadge, formatMarker.x + 1, formatMarker.y + 1), formatBadge);
                revert(displayed.get(), FONT_SIZE).doClick(0);
                assertOnlySelectedLocalSizesWereCleared();

                NodeStyleModel.getModel(primary).setFontSize(18);
                NodeStyleModel.getModel(secondary).setFontSize(22);
                for (ControlGroup control : controls)
                    control.setStyle(primary, true);
                displayed.set(null);
                final Rectangle row = rows.getCellBounds(rows.getSelectedIndex(), rows.getSelectedIndex());
                rows.dispatchEvent(stylesBadgePress(rows, row));
                revert(displayed.get(), FONT_SIZE).doClick(0);
                assertOnlySelectedLocalSizesWereCleared();
            }
        });
    }

    @Test
    public void restoresOnlyTheRemainingListedProperties() throws Exception {
        NodeStyleModel.getModel(primary).setBold(true);
        NodeStyleModel.getModel(secondary).setBold(false);
        SwingUtilities.invokeAndWait(() -> {
            final ControlGroup[] controls = publishFormatProperties();
            final JPopupMenu menu = LocalModificationMenu.createMenu(primary);
            assertThat(itemLabels(menu)).containsExactly(FONT_SIZE, BOLD);

            revert(menu, FONT_SIZE).doClick(0);
            assertOnlySelectedLocalSizesWereCleared();
            assertThat(itemLabels(menu)).containsExactly(BOLD);
            NodeStyleModel.getModel(primary).setFontSize(18);
            NodeStyleModel.getModel(secondary).setFontSize(24);
            for (ControlGroup control : controls)
                control.setStyle(primary, true);
            revertAll(menu).doClick(0);

            assertThat(NodeStyleModel.getModel(primary).isBold()).isNull();
            assertThat(NodeStyleModel.getModel(secondary).isBold()).isNull();
            assertThat(NodeStyleModel.getFontSize(primary)).isEqualTo(18);
            assertThat(NodeStyleModel.getFontSize(secondary)).isEqualTo(24);
            assertThat(NodeStyleModel.getFontSize(withoutLocalSize)).isNull();
            assertThat(EdgeModel.getModel(secondary).getColor()).isEqualTo(Color.BLUE);
        });
    }

    private static JButton revertAll(JPopupMenu menu) {
        return (JButton) ((JPanel) menu.getComponent(0)).getComponent(1);
    }

    private ControlGroup[] publishFormatProperties() {
        final DefaultFormBuilder builder = new DefaultFormBuilder(new FormLayout("right:p, 4dlu, 40dlu, 4dlu, p", ""));
        final ControlGroup[] controls = {new FontSizeControlGroup(), new FontBoldControlGroup(), new EdgeColorControlGroup()};
        for (ControlGroup control : controls) {
            control.addControlGroup(builder);
            builder.nextLine();
            control.setStyle(primary, true);
        }
        new LocalModificationPublisher(builder.getPanel(), () -> primary).refresh();
        return controls;
    }

    private void assertOnlySelectedLocalSizesWereCleared() {
        assertThat(NodeStyleModel.getFontSize(primary)).isNull();
        assertThat(NodeStyleModel.getFontSize(secondary)).isNull();
        assertThat(NodeStyleModel.getFontSize(withoutLocalSize)).isNull();
        assertThat(NodeStyleModel.getFontSize(unselected)).isEqualTo(28);
        assertThat(EdgeModel.getModel(secondary).getColor()).isEqualTo(Color.BLUE);
    }

    private NodeModel newSibling() {
        final NodeModel sibling = new NodeModel(primary.getMap());
        sibling.setParent(primary.getParentNode());
        return sibling;
    }

    private static JList<?> styleRows(StylesPanel panel) {
        for (Component component : panel.getComponents()) {
            if (component instanceof JScrollPane) {
                final JList<?> list = (JList<?>) ((JScrollPane) component).getViewport().getView();
                list.setSize(300, 400);
                return list;
            }
        }
        throw new AssertionError("Styles list not found");
    }

    private static MouseEvent stylesBadgePress(JList<?> rows, Rectangle row) {
        final String badgeTooltip = LocalModificationMenu.hintedTooltipFor(1);
        for (int x = row.x; x < row.x + row.width; x++) {
            final MouseEvent event = press(rows, x, row.y + Math.round(6 * UITools.FONT_SCALE_FACTOR));
            if (badgeTooltip.equals(rows.getToolTipText(event)))
                return event;
        }
        throw new AssertionError("Styles tab badge not found");
    }

    private static MouseEvent press(Component component, int x, int y) {
        return new MouseEvent(component, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK,
            x, y, 1, false, MouseEvent.BUTTON1);
    }

    private static List<String> itemLabels(JPopupMenu menu) {
        final List<String> labels = new ArrayList<>();
        for (int i = 2; i < menu.getComponentCount(); i++)
            labels.add(((JLabel) ((JPanel) menu.getComponent(i)).getComponent(0)).getText());
        return labels;
    }

    private static JButton revert(JPopupMenu menu, String property) {
        assertThat(menu).as("badge popup").isNotNull();
        for (int i = 2; i < menu.getComponentCount(); i++) {
            final JPanel row = (JPanel) menu.getComponent(i);
            if (property.equals(((JLabel) row.getComponent(0)).getText()))
                return (JButton) row.getComponent(1);
        }
        throw new AssertionError("No Revert action for " + property);
    }
}
