package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.freeplane.api.Dash;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodelocation.LocationModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.main.mindmapmode.stylemode.EditStylesAction;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class StylesPanelAssignmentTest {
    private static final String ASSIGN = "styles_panel.assign";
    private static final String ASSIGN_AND_REMOVE = "styles_panel.assign_and_remove_overriding_local_formatting";
    private StyleAssignmentTestFixture fixture;

    @Before
    public void setUp() {
        fixture = new StyleAssignmentTestFixture();
    }

    @After
    public void closeFixture() throws Exception {
        try {
            SwingUtilities.invokeAndWait(() -> {});
        }
        finally {
            if (fixture != null)
                fixture.close();
        }
    }

    @Test
    public void choosingAStyleDoesNotApplyIt() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle choice = fixture.addStyle("Choice");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        EdgeModel.createEdgeModel(fixture.selected).setColor(Color.RED);
        EdgeModel.createEdgeModel(fixture.definition(choice)).setColor(Color.BLUE);
        final EditStylesAction edit = mock(EditStylesAction.class);
        when(fixture.mode.getAction("EditStylesAction")).thenReturn(edit);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JList<StyleListItem> list = styleList(panel);
            final int row = rowFor(list, choice);
            final Rectangle cell = list.getCellBounds(row, row);
            click(list, cell.x + cell.width - StyleRowLayout.ROW_INSET - 2 * StyleRowLayout.MENU_SIZE,
                cell.y + cell.height / 2);

            assertThat(list.getSelectedValue().style).isEqualTo(choice);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);
            assertThat(EdgeModel.getModel(fixture.selected).getColor()).isEqualTo(Color.RED);
            menuItem(panel, choice, "styles_panel.edit_style").doClick(0);
            verify(edit).edit(choice);
        });
    }

    @Test
    public void followsPrimaryNodeAndDisablesButtonsWithNoSelection() throws Exception {
        final IStyle first = fixture.addStyle("First");
        final IStyle second = fixture.addStyle("Second");
        final NodeModel secondary = new NodeModel(fixture.map);
        secondary.setParent(fixture.root);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(first);
        LogicalStyleModel.createExtension(secondary).setStyle(second);

        final StylesPanel[] visible = new StylesPanel[1];
        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            visible[0] = panel;
            final JList<StyleListItem> list = styleList(panel);
            assertThat(list.getSelectedValue().style).isEqualTo(first);

            fixture.select(secondary, fixture.selected);
            panel.onSelect(secondary);

            assertThat(list.getSelectedValue().style).isEqualTo(second);
            assertThat(button(panel, ASSIGN).isEnabled()).isTrue();
            assertThat(button(panel, ASSIGN_AND_REMOVE).isEnabled()).isTrue();

            fixture.select();
            panel.onDeselect(secondary);
        });
        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = visible[0];
            assertThat(styleList(panel).getSelectedValue()).isNull();
            assertThat(button(panel, ASSIGN).isEnabled()).isFalse();
            assertThat(button(panel, ASSIGN_AND_REMOVE).isEnabled()).isFalse();
        });
    }

    @Test
    public void assignKeepsEverySelectedNodesLocalFormatting() throws Exception {
        final IStyle previous = fixture.addStyle("Previous");
        final IStyle chosen = fixture.addStyle("Choice");
        EdgeModel.createEdgeModel(fixture.definition(previous)).setColor(Color.MAGENTA);
        EdgeModel.createEdgeModel(fixture.definition(chosen)).setColor(Color.BLUE);
        final NodeModel first = fixture.selected;
        final NodeModel second = addSelectedNode();
        LogicalStyleModel.createExtension(first).setStyle(previous);
        first.setText("First node contents");
        second.setText("Second node contents");
        EdgeModel.createEdgeModel(first).setColor(Color.RED);
        EdgeModel.createEdgeModel(second).setColor(Color.GREEN);
        EdgeModel.getModel(second).setDash(Dash.CLOSE_DOTS);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            choose(panel, chosen);
            button(panel, ASSIGN).doClick(0);

            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(chosen);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(chosen);
            fixture.undo.undo();
            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(previous);
            assertThat(LogicalStyleModel.getStyle(second)).isNull();
            fixture.undo.redo();
            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(chosen);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(chosen);
            assertThat(EdgeModel.getModel(first).getColor()).isEqualTo(Color.RED);
            assertThat(EdgeModel.getModel(second).getColor()).isEqualTo(Color.GREEN);
            assertThat(EdgeModel.getModel(second).getDash()).isEqualTo(Dash.CLOSE_DOTS);
            assertThat(first.getText()).isEqualTo("First node contents");
            assertThat(second.getText()).isEqualTo("Second node contents");
        });
    }

    @Test
    public void assignAndRemoveClearsOnlyValuesDefinedByTheChosenStyle() throws Exception {
        final IStyle fallback = fixture.addStyle("Fallback");
        EdgeModel.createEdgeModel(fixture.definition(fallback)).setDash(Dash.DASHES);
        fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(), true, null, fallback, false);
        final IStyle chosen = styleDefiningEdgeColorAndHorizontalGap();
        final NodeModel first = fixture.selected;
        final NodeModel second = addSelectedNode();
        localFormatting(first, Color.BLUE, Dash.CLOSE_DOTS, 30, 40);
        localFormatting(second, Color.GREEN, Dash.SOLID, 35, 45);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            choose(panel, chosen);
            button(panel, ASSIGN_AND_REMOVE).doClick(0);

            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(chosen);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(chosen);
            assertOverridingValuesRemoved(first, Dash.CLOSE_DOTS, 40);
            assertOverridingValuesRemoved(second, Dash.SOLID, 45);

            fixture.undo.undo();
            assertThat(LogicalStyleModel.getStyle(first)).isNull();
            assertThat(LogicalStyleModel.getStyle(second)).isNull();
            assertThat(EdgeModel.getModel(first).getColor()).isEqualTo(Color.BLUE);
            assertThat(EdgeModel.getModel(second).getColor()).isEqualTo(Color.GREEN);
            assertThat(LocationModel.getModel(first).getBaseHGap()).isEqualTo(pt(30));
            assertThat(LocationModel.getModel(second).getBaseHGap()).isEqualTo(pt(35));
        });
    }

    @Test
    public void showsPrimaryNodeBecomingExplicitWithoutMovingCurrentMarker() throws Exception {
        final IStyle conditional = fixture.addStyle("Conditional");
        final IStyle other = fixture.addStyle("Other");
        fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(), true, null, conditional, false);
        final NodeModel second = addSelectedNode();
        LogicalStyleModel.createExtension(second).setStyle(other);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JList<StyleListItem> list = styleList(panel);
            final int row = rowFor(list, conditional);
            final int otherRow = rowFor(list, other);
            final Component before = renderer(list, row);
            assertThat(before.getAccessibleContext().getAccessibleName()).contains("styles_panel.current_style_conditional");
            final int markerColor = pixelAt(before, list.getCellBounds(row, row), 2, 8);
            final Component notCurrent = renderer(list, otherRow);
            assertThat(pixelAt(notCurrent, list.getCellBounds(otherRow, otherRow), 2, 8)).isNotEqualTo(markerColor);

            button(panel, ASSIGN).doClick(0);

            final Rectangle afterBounds = list.getCellBounds(row, row);
            final Component after = renderer(list, row);
            assertThat(after.getAccessibleContext().getAccessibleName()).contains("styles_panel.current_style_explicit");
            assertThat(pixelAt(after, afterBounds, 2, 8)).isEqualTo(markerColor);
            assertThat(list.getSelectedIndex()).isEqualTo(row);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(conditional);
        });
    }

    @Test
    public void applyStyleClearsTheSameLocalValuesAsTheAssignmentButton() throws Exception {
        final IStyle chosen = styleDefiningEdgeColorAndHorizontalGap();
        final NodeModel fromButton = fixture.selected;
        final NodeModel fromMenu = new NodeModel(fixture.map);
        fromMenu.setParent(fixture.root);
        localFormatting(fromButton, Color.GREEN, Dash.CLOSE_DOTS, 30, 40);
        localFormatting(fromMenu, Color.GREEN, Dash.CLOSE_DOTS, 30, 40);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            choose(panel, chosen);
            button(panel, ASSIGN_AND_REMOVE).doClick(0);
            fixture.select(fromMenu);
            panel.onSelect(fromMenu);
            menuItem(panel, chosen, "styles_panel.apply_style_named").doClick(0);

            assertOverridingValuesRemoved(fromButton, Dash.CLOSE_DOTS, 40);
            assertOverridingValuesRemoved(fromMenu, Dash.CLOSE_DOTS, 40);
        });
    }

    private IStyle styleDefiningEdgeColorAndHorizontalGap() {
        final IStyle style = fixture.addStyle("Edge color and horizontal gap");
        final NodeModel definition = fixture.definition(style);
        EdgeModel.createEdgeModel(definition).setColor(Color.BLUE);
        LocationModel.createLocationModel(definition).setBaseHGap(pt(20));
        return style;
    }

    private NodeModel addSelectedNode() {
        final NodeModel node = new NodeModel(fixture.map);
        node.setParent(fixture.root);
        fixture.select(fixture.selected, node);
        return node;
    }

    private static void localFormatting(NodeModel node, Color color, Dash dash, int horizontal, int vertical) {
        final EdgeModel edge = EdgeModel.createEdgeModel(node);
        edge.setColor(color);
        edge.setDash(dash);
        final LocationModel gaps = LocationModel.createLocationModel(node);
        gaps.setBaseHGap(pt(horizontal));
        gaps.setVGap(pt(vertical));
    }

    private static void assertOverridingValuesRemoved(NodeModel node, Dash dash, int verticalGap) {
        final EdgeModel edge = EdgeModel.getModel(node);
        assertThat(edge.getColor()).isNull();
        assertThat(edge.getDash()).isEqualTo(dash);
        final LocationModel gaps = LocationModel.getModel(node);
        assertThat(gaps.getBaseHGap()).isSameAs(LocationModel.DEFAULT_HGAP);
        assertThat(gaps.getVGap()).isEqualTo(pt(verticalGap));
    }

    private static Quantity<LengthUnit> pt(int value) {
        return new Quantity<>(value, LengthUnit.pt);
    }

    private static Component renderer(JList<StyleListItem> list, int row) {
        return list.getCellRenderer().getListCellRendererComponent(list, list.getModel().getElementAt(row),
            row, list.isSelectedIndex(row), false);
    }

    private static int pixelAt(Component component, Rectangle size, int x, int y) {
        component.setSize(size.width, size.height);
        final BufferedImage image = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D graphics = image.createGraphics();
        try {
            component.paint(graphics);
        }
        finally {
            graphics.dispose();
        }
        return image.getRGB(x, y);
    }

    private static void choose(StylesPanel panel, IStyle style) {
        final JList<StyleListItem> list = styleList(panel);
        final int index = rowFor(list, style);
        final Rectangle cell = list.getCellBounds(index, index);
        click(list, cell.x + 30, cell.y + cell.height / 2);
    }

    private static void click(JList<?> list, int x, int y) {
        list.dispatchEvent(new MouseEvent(list, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK,
            x, y, 1, false, MouseEvent.BUTTON1));
    }

    private static int rowFor(JList<StyleListItem> list, IStyle style) {
        for (int i = 0; i < list.getModel().getSize(); i++) {
            if (style.equals(list.getModel().getElementAt(i).style))
                return i;
        }
        throw new AssertionError("Style row not found: " + style);
    }

    @SuppressWarnings("unchecked")
    private static JList<StyleListItem> styleList(StylesPanel panel) {
        for (Component component : panel.getComponents()) {
            if (component instanceof JScrollPane) {
                final JList<StyleListItem> list = (JList<StyleListItem>) ((JScrollPane) component).getViewport().getView();
                list.setSize(300, 400);
                return list;
            }
        }
        throw new AssertionError("Styles list not found");
    }

    private static JButton button(Container container, String label) {
        final JButton button = findButton(container, label);
        assertThat(button).as(label).isNotNull();
        return button;
    }

    private static JButton findButton(Container container, String label) {
        for (Component component : container.getComponents()) {
            if (component instanceof JButton) {
                final JButton button = (JButton) component;
                if (button.getText().equals(label) || button.getText().contains(">" + label + "<"))
                    return button;
            }
            else if (component instanceof Container) {
                final JButton nested = findButton((Container) component, label);
                if (nested != null)
                    return nested;
            }
        }
        return null;
    }

    private static JMenuItem menuItem(StylesPanel panel, IStyle style, String label) {
        for (Component component : panel.createStyleMenu(style).getComponents()) {
            if (component instanceof JMenuItem && label.equals(((JMenuItem) component).getText()))
                return (JMenuItem) component;
        }
        throw new AssertionError("Style menu item not found: " + label);
    }
}
