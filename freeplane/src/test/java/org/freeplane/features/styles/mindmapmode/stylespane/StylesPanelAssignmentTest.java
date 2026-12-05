package org.freeplane.features.styles.mindmapmode.stylespane;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.click;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.clickAssignAndRemove;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.clickPreview;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.menuItem;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.paintRow;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.renderer;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.rowFor;
import static org.freeplane.features.styles.mindmapmode.stylespane.StylesPanelTestSupport.styleList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.freeplane.api.Dash;
import org.freeplane.api.LengthUnit;
import org.freeplane.api.Quantity;
import org.freeplane.features.edge.EdgeModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodelocation.LocationModel;
import org.freeplane.features.styles.IStyle;
import org.freeplane.features.styles.LogicalStyleController;
import org.freeplane.features.styles.LogicalStyleModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.features.styles.mindmapmode.MLogicalStyleController;
import org.freeplane.main.mindmapmode.stylemode.EditStylesAction;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class StylesPanelAssignmentTest {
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
    public void editStylesOpensTheCurrentStyleAndEditOpensTheMenuRowsStyle() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle other = fixture.addStyle("Other");
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        final EditStylesAction edit = mock(EditStylesAction.class);
        when(fixture.mode.getAction("EditStylesAction")).thenReturn(edit);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            final JButton editStyles = findButton(panel, "EditStylesAction.text");
            assertThat(editStyles).isNotNull();
            editStyles.doClick(0);
            menuItem(panel, other, "styles_panel.edit_style").doClick(0);

            verify(edit).edit(current);
            verify(edit).edit(other);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);
            assertThat(styleList(panel).getSelectedValue().style).isEqualTo(current);

            fixture.select();
            editStyles.doClick(0);
            verify(edit).actionPerformed(null);
        });
    }

    @Test
    public void followsThePrimaryNodesCurrentStyle() throws Exception {
        final IStyle first = fixture.addStyle("First");
        final IStyle second = fixture.addStyle("Second");
        final IStyle third = fixture.addStyle("Third");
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

            final MLogicalStyleController styles = (MLogicalStyleController) fixture.mode
                .getExtension(LogicalStyleController.class);
            styles.setStyle(secondary, third);
            assertThat(list.getSelectedValue().style).isEqualTo(third);
            assertThat(findButton(panel, "styles_panel.assign")).isNull();
            assertThat(findButton(panel, ASSIGN_AND_REMOVE)).isNull();

            fixture.select();
            panel.onDeselect(secondary);
        });
        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(visible[0]);
            assertThat(list.getSelectedValue()).isNull();

            clickPreview(list, second);
            clickAssignAndRemove(list, second);
            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_ENTER, 0);
            press(list, KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK);

            assertThat(list.getSelectedValue()).isNull();
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(first);
            assertThat(LogicalStyleModel.getStyle(secondary)).isEqualTo(third);
        });
    }

    @Test
    public void clickingPreviewAssignsTheRowsStyleAndKeepsLocalFormatting() throws Exception {
        final IStyle previous = fixture.addStyle("Previous");
        final IStyle assigned = fixture.addStyle("Assigned");
        EdgeModel.createEdgeModel(fixture.definition(previous)).setColor(Color.MAGENTA);
        EdgeModel.createEdgeModel(fixture.definition(assigned)).setColor(Color.BLUE);
        final NodeModel first = fixture.selected;
        final NodeModel second = addSelectedNode();
        LogicalStyleModel.createExtension(first).setStyle(previous);
        first.setText("First node contents");
        second.setText("Second node contents");
        EdgeModel.createEdgeModel(first).setColor(Color.RED);
        EdgeModel.createEdgeModel(second).setColor(Color.GREEN);
        EdgeModel.getModel(second).setDash(Dash.CLOSE_DOTS);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            clickPreview(list, assigned);

            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(assigned);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(assigned);
            assertThat(list.getSelectedValue().style).isEqualTo(assigned);
            assertLocalEdgeFormatting(first, second);

            fixture.undo.undo();
            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(previous);
            assertThat(LogicalStyleModel.getStyle(second)).isNull();
            assertThat(list.getSelectedValue().style).isEqualTo(previous);
            assertLocalEdgeFormatting(first, second);

            fixture.undo.redo();
            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(assigned);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(assigned);
            assertThat(list.getSelectedValue().style).isEqualTo(assigned);
            assertLocalEdgeFormatting(first, second);
            assertThat(first.getText()).isEqualTo("First node contents");
            assertThat(second.getText()).isEqualTo("Second node contents");
        });
    }

    @Test
    public void assignAndRemoveClearsOnlyValuesDefinedByTheRowsStyle() throws Exception {
        final IStyle fallback = fixture.addStyle("Fallback");
        EdgeModel.createEdgeModel(fixture.definition(fallback)).setDash(Dash.DASHES);
        fixture.logicalStyles.addConditionalStyle(fixture.mapStyles.getConditionalStyleModel(), true, null, fallback, false);
        final IStyle assigned = styleDefiningEdgeColorAndHorizontalGap();
        final NodeModel first = fixture.selected;
        final NodeModel second = addSelectedNode();
        localFormatting(first, Color.BLUE, Dash.CLOSE_DOTS, 30, 40);
        localFormatting(second, Color.GREEN, Dash.SOLID, 35, 45);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int index = rowFor(list, assigned);
            final Rectangle cell = list.getCellBounds(index, index);
            final int buttonX = cell.x + cell.width - StyleRowLayout.ROW_INSET - 3 * StyleRowLayout.MENU_SIZE / 2;
            final MouseEvent hover = new MouseEvent(list, MouseEvent.MOUSE_MOVED, 0, 0,
                buttonX, cell.y + cell.height / 2, 0, false);
            assertThat(list.getToolTipText(hover)).isEqualTo(ASSIGN_AND_REMOVE);

            clickAssignAndRemove(list, assigned);

            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(assigned);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(assigned);
            assertOverridingValuesRemoved(first, Dash.CLOSE_DOTS, 40);
            assertOverridingValuesRemoved(second, Dash.SOLID, 45);

            fixture.undo.undo();
            assertThat(LogicalStyleModel.getStyle(first)).isNull();
            assertThat(LogicalStyleModel.getStyle(second)).isNull();
            assertThat(EdgeModel.getModel(first).getColor()).isEqualTo(Color.BLUE);
            assertThat(EdgeModel.getModel(second).getColor()).isEqualTo(Color.GREEN);
            assertThat(LocationModel.getModel(first).getBaseHGap()).isEqualTo(pt(30));
            assertThat(LocationModel.getModel(second).getBaseHGap()).isEqualTo(pt(35));

            fixture.undo.redo();
            assertThat(LogicalStyleModel.getStyle(first)).isEqualTo(assigned);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(assigned);
            assertOverridingValuesRemoved(first, Dash.CLOSE_DOTS, 40);
            assertOverridingValuesRemoved(second, Dash.SOLID, 45);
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
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int row = rowFor(list, conditional);
            final int otherRow = rowFor(list, other);
            final Component before = renderer(list, row);
            assertThat(before.getAccessibleContext().getAccessibleName()).contains("styles_panel.current_style_conditional");
            final int inset = StyleRowLayout.scaled(2);
            final int y = StyleRowLayout.ROW_INSET;
            final int markerColor = paintRow(before, list.getCellBounds(row, row)).getRGB(inset, y);
            final Component notCurrent = renderer(list, otherRow);
            assertThat(paintRow(notCurrent, list.getCellBounds(otherRow, otherRow)).getRGB(inset, y)).isNotEqualTo(markerColor);

            clickPreview(list, conditional);

            final Rectangle afterBounds = list.getCellBounds(row, row);
            final Component after = renderer(list, row);
            assertThat(after.getAccessibleContext().getAccessibleName()).contains("styles_panel.current_style_explicit");
            assertThat(paintRow(after, afterBounds).getRGB(inset, y)).isEqualTo(markerColor);
            assertThat(list.getSelectedIndex()).isEqualTo(row);
            assertThat(LogicalStyleModel.getStyle(second)).isEqualTo(conditional);
        });
    }

    @Test
    public void applyStyleClearsTheSameLocalValuesAsTheAssignmentButton() throws Exception {
        final IStyle assigned = styleDefiningEdgeColorAndHorizontalGap();
        final NodeModel fromButton = fixture.selected;
        final NodeModel fromMenu = new NodeModel(fixture.map);
        fromMenu.setParent(fixture.root);
        localFormatting(fromButton, Color.GREEN, Dash.CLOSE_DOTS, 30, 40);
        localFormatting(fromMenu, Color.GREEN, Dash.CLOSE_DOTS, 30, 40);

        SwingUtilities.invokeAndWait(() -> {
            final StylesPanel panel = fixture.openStylesPanel();
            clickAssignAndRemove(styleList(panel), assigned);
            fixture.select(fromMenu);
            panel.onSelect(fromMenu);
            menuItem(panel, assigned, "styles_panel.apply_style_named").doClick(0);

            assertOverridingValuesRemoved(fromButton, Dash.CLOSE_DOTS, 40);
            assertOverridingValuesRemoved(fromMenu, Dash.CLOSE_DOTS, 40);
        });
    }

    @Test
    public void movesKeyboardFocusWithoutSelectingAndAssignsOnEnter() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle level = fixture.addStyle("Level");
        final NodeModel levels = new NodeModel(fixture.map);
        levels.insert(new NodeModel(fixture.map));
        when(fixture.mapStyles.getStyleNodeGroup(fixture.map, MapStyleModel.STYLES_AUTOMATIC_LAYOUT)).thenReturn(levels);
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        EdgeModel.createEdgeModel(fixture.definition(level)).setColor(Color.BLUE);
        EdgeModel.createEdgeModel(fixture.selected).setColor(Color.RED);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final int currentRow = rowFor(list, current);
            final int levelRow = rowFor(list, level);
            assertThat(levelRow - currentRow).isGreaterThan(1);
            final Rectangle levelBounds = list.getCellBounds(levelRow, levelRow);
            final int inset = StyleRowLayout.scaled(5);
            final int withoutFocus = paintRow(renderer(list, levelRow), levelBounds).getRGB(inset, inset);

            for (int row = currentRow + 1; row < levelRow; row++) {
                final Rectangle bounds = list.getCellBounds(row, row);
                click(list, bounds.x + StyleRowLayout.ROW_INSET + StyleRowLayout.EDGE_WIDTH + StyleRowLayout.PADDING,
                    bounds.y + bounds.height / 2);
            }
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);

            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);

            assertThat(list.getSelectedIndex()).isEqualTo(currentRow);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);
            assertThat(paintRow(renderer(list, levelRow), levelBounds).getRGB(inset, inset)).isNotEqualTo(withoutFocus);

            press(list, KeyEvent.VK_UP, 0);
            assertThat(paintRow(renderer(list, levelRow), levelBounds).getRGB(inset, inset)).isEqualTo(withoutFocus);
            press(list, KeyEvent.VK_DOWN, 0);
            focus(list, FocusEvent.FOCUS_LOST);
            assertThat(paintRow(renderer(list, levelRow), levelBounds).getRGB(inset, inset)).isEqualTo(withoutFocus);
            press(list, KeyEvent.VK_ENTER, 0);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(current);

            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);
            press(list, KeyEvent.VK_ENTER, 0);

            assertThat(list.getSelectedIndex()).isEqualTo(levelRow);
            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(level);
            assertThat(EdgeModel.getModel(fixture.selected).getColor()).isEqualTo(Color.RED);
        });
    }

    @Test
    public void shiftEnterAssignsAndRemovesOverridingLocalFormatting() throws Exception {
        final IStyle current = fixture.addStyle("Current");
        final IStyle next = styleDefiningEdgeColorAndHorizontalGap();
        LogicalStyleModel.createExtension(fixture.selected).setStyle(current);
        localFormatting(fixture.selected, Color.GREEN, Dash.CLOSE_DOTS, 30, 40);

        SwingUtilities.invokeAndWait(() -> {
            final JList<StyleListItem> list = styleList(fixture.openStylesPanel());
            final KeyStroke shiftEnter = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK);
            assertThat(list.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(shiftEnter)).isNull();
            assertThat(list.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(shiftEnter)).isNull();

            focus(list, FocusEvent.FOCUS_GAINED);
            press(list, KeyEvent.VK_DOWN, 0);
            assertThat(list.getSelectedValue().style).isEqualTo(current);
            press(list, KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK);

            assertThat(LogicalStyleModel.getStyle(fixture.selected)).isEqualTo(next);
            assertThat(list.getSelectedValue().style).isEqualTo(next);
            assertOverridingValuesRemoved(fixture.selected, Dash.CLOSE_DOTS, 40);
        });
    }

    private static void focus(JList<?> list, int eventId) {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(list, new FocusEvent(list, eventId));
    }

    private static void press(JList<?> list, int key, int modifiers) {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(list,
            new KeyEvent(list, KeyEvent.KEY_PRESSED, 0, modifiers, key, KeyEvent.CHAR_UNDEFINED));
    }

    private static void assertLocalEdgeFormatting(NodeModel first, NodeModel second) {
        assertThat(EdgeModel.getModel(first).getColor()).isEqualTo(Color.RED);
        assertThat(EdgeModel.getModel(second).getColor()).isEqualTo(Color.GREEN);
        assertThat(EdgeModel.getModel(second).getDash()).isEqualTo(Dash.CLOSE_DOTS);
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

    private static JButton findButton(Container container, String label) {
        for (Component component : container.getComponents()) {
            if (component instanceof JButton) {
                final JButton button = (JButton) component;
                if (button.getText().equals(label))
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
}
