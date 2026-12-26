package org.freeplane.view.swing.map.attribute;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.TEXT;
import static org.freeplane.view.swing.map.TooltipTestSupport.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.function.Consumer;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.freeplane.api.TextWritingDirection;
import org.freeplane.core.ui.ActionAcceleratorManager;
import org.freeplane.core.ui.svgicons.SVGIconTestSupport;
import org.freeplane.features.attribute.NodeAttributeTableModel;
import org.freeplane.features.icon.factory.IconFactory;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.note.NoteModel;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.NodeTooltipManager;
import org.freeplane.view.swing.map.NodeTooltipTestSupport;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.TooltipTestSupport;
import org.junit.Before;
import org.junit.Test;

public class AttributeTooltipTest extends NodeTooltipTestSupport {
    private static final int DELAY = 350;
    private static final String NODE_NOTE = "Node note " + TEXT + TEXT;
    private static final String FIRST = "First value " + TEXT;
    private static final String SECOND = "Second value " + TEXT;
    private static final String LONG_KEY = "Long key " + TEXT;

    @Before
    public void configureAttributeRendering() throws Exception {
        SVGIconTestSupport.configureIconProperties(resources);
        when(text.getTransformedObject(any(), any(), any(), any())).thenAnswer(call -> call.getArgument(2));
    }

    private AttributeView attributeView(NodeView nodeView, NodeModel node, MapView mapView, String[][] rows) {
        AttributeTableModel model = mock(AttributeTableModel.class);
        when(model.getNode()).thenReturn(node);
        when(model.getNodeAttributeModel()).thenReturn(mock(NodeAttributeTableModel.class));
        when(model.getColumnCount()).thenReturn(2);
        when(model.getRowCount()).thenReturn(rows.length);
        for (int i = 0; i < rows.length; i++) {
            when(model.getValueAt(i, 0)).thenReturn(rows[i][0]);
            when(model.getValueAt(i, 1)).thenReturn(rows[i][1]);
        }
        AttributeView view = mock(AttributeView.class);
        when(view.getNodeView()).thenReturn(nodeView);
        when(mapView.getMap()).thenReturn(node.getMap());
        when(mapView.resolveFont(any(Font.class))).thenAnswer(call -> call.getArgument(0));
        when(view.getNode()).thenReturn(node);
        when(view.getMapView()).thenReturn(mapView);
        when(view.getCurrentAttributeTableModel()).thenReturn(model);
        ActionAcceleratorManager keys = mock(ActionAcceleratorManager.class);
        when(resources.getAcceleratorManager()).thenReturn(keys);
        when(keys.getAccelerator(anyString())).thenReturn(KeyStroke.getKeyStroke("DELETE"));
        when(input.getNodePopupMenu()).thenReturn(new JPopupMenu());
        when(resources.getBooleanProperty("show_node_tooltips")).thenReturn(true);
        return view;
    }

    private void withTableBelowNodeText(Consumer<AttributeTable> check) throws Exception {
        installProviders();
        limits(210, 100);
        NoteModel.createNote(node).setText(NODE_NOTE);
        withNodePopup(frame -> {
            NodeTooltipManager.getSharedInstance().setInitialDelay(DELAY);
            AttributeView view = attributeView(main.getNodeView(), node, mapView,
                    new String[][] {{"Key", FIRST}, {LONG_KEY, SECOND}});
            AttributeTable table = new AttributeTable(view);
            table.setRowHeight(30);
            addBelowNodeText(table);
            check.accept(table);
        });
    }

    private Point cell(AttributeTable table, int row, int column) {
        Rectangle r = table.getCellRect(row, column, true);
        return new Point(r.x + 10, r.y + 10);
    }

    @Test
    public void loadsMenuIconAtToolbarHeightAfterRenderingAttributeCell() throws Exception {
        withTableBelowNodeText(table -> {
            table.prepareRenderer(table.getCellRenderer(0, 1), 0, 1);

            Icon icon = IconFactory.getInstance().getIcon(getClass().getResource("/images/MoveToRootAction.svg"));

            int toolbarHeight = resources.getLengthQuantityProperty("toolbar_icon_height").toBaseUnitsRounded();
            assertThat(icon.getIconHeight()).isEqualTo(toolbarHeight);
        });
    }

    @Test
    public void keepsTheNodeTooltipWhileCrossingCellsToReachIt() throws Exception {
        withTableBelowNodeText(table -> {
            TooltipTestSupport original = hover(main, HOVER);
            assertThat(original.tooltip.getLocationOnScreen().y)
                    .isEqualTo(table.getLocationOnScreen().y + table.getHeight() - 1);
            exit(main);
            enter(table, cell(table, 0, 1));
            processEvents(210);
            assertThat(currentTooltip()).isSameAs(original.tooltip);
            move(table, cell(table, 1, 1));
            processEvents(210);
            exit(table);
            enter(original.editor, HOVER);
            processEvents(DELAY + 100);
            assertThat(currentTooltip()).isSameAs(original.tooltip);
            original.scrollDown();
            assertThat(original.scroll.getViewport().getViewPosition().y).isPositive();
        });
    }

    @Test
    public void replacesTheNodeTooltipAfterOneFullDelayInTheSameCell() throws Exception {
        withTableBelowNodeText(table -> {
            TooltipTestSupport original = hover(main, HOVER);
            exit(main);
            enter(table, cell(table, 0, 1));
            processEvents(215);
            move(table, cell(table, 1, 1));
            processEvents(215);
            assertThat(currentTooltip()).isSameAs(original.tooltip);
            Point key = cell(table, 1, 0);
            move(table, key);
            processEvents(215);
            assertThat(currentTooltip()).isSameAs(original.tooltip);
            key.translate(3, 0);
            move(table, key);
            processEvents(220);
            assertThat(currentTooltip()).isNotNull().isNotSameAs(original.tooltip);
            TooltipTestSupport replacement = waitForReplacement(original.tooltip);
            assertThat(replacement.text()).contains(LONG_KEY);
            Point origin = table.getLocationOnScreen();
            assertThat(replacement.tooltip.getLocationOnScreen())
                    .isEqualTo(new Point(origin.x, origin.y + table.getHeight() - 1));
        });
    }

    @Test
    public void keepsTheNodeTooltipWhenTheCellHasNoTooltip() throws Exception {
        withTableBelowNodeText(table -> {
            TooltipTestSupport original = hover(main, HOVER);
            original.scrollDown();
            Point scrolled = original.scroll.getViewport().getViewPosition();
            assertThat(scrolled.y).isPositive();
            exit(main);
            enter(table, cell(table, 0, 0));
            processEvents(DELAY + 100);
            assertThat(currentTooltip()).isSameAs(original.tooltip);
            assertThat(original.scroll.getViewport().getViewPosition()).isEqualTo(scrolled);
            exit(table);
            enter(original.editor, HOVER);
            processEvents(DELAY + 100);
            assertThat(currentTooltip()).isSameAs(original.tooltip);
            assertThat(original.scroll.getViewport().getViewPosition()).isEqualTo(scrolled);
        });
    }

    @Test
    public void replacesAVisibleCellTooltipOnlyAfterStayingInAnotherCell() throws Exception {
        withTableBelowNodeText(table -> {
            table.setRowHeight(20);
            TooltipTestSupport original = hover(table, cell(table, 0, 1));
            assertThat(original.text()).contains(FIRST);
            Point next = cell(table, 1, 1);
            move(table, next);
            processEvents(210);
            Point belowRows = new Point(next.x, table.getHeight() - 5);
            assertThat(table.rowAtPoint(belowRows)).isNegative();
            move(table, belowRows);
            processEvents(DELAY + 100);
            assertThat(currentTooltip()).isSameAs(original.tooltip);

            move(table, next);
            processEvents(210);
            assertThat(currentTooltip()).isSameAs(original.tooltip);
            assertThat(waitForReplacement(original.tooltip).text()).contains(SECOND);
        });
    }

    @Test
    public void keepsTheNodeTooltipWhenTheCellMovesAwayFromThePointer() throws Exception {
        withTableBelowNodeText(table -> {
            TooltipTestSupport original = hover(main, HOVER);
            exit(main);
            enter(table, cell(table, 1, 1));
            table.setLocation(table.getX(), table.getY() + table.getRowHeight());
            processEvents(DELAY + 100);
            assertThat(currentTooltip()).isSameAs(original.tooltip);
        });
    }

    @Test
    public void delaysReplacementWhenReturningFromTheTableToNodeText() throws Exception {
        withTableBelowNodeText(table -> {
            TooltipTestSupport original = hover(table, cell(table, 0, 1));
            assertThat(original.text()).contains(FIRST);
            exit(table);
            enter(main, HOVER);
            processEvents(210);
            assertThat(currentTooltip()).isSameAs(original.tooltip);
            assertThat(waitForReplacement(original.tooltip).text()).contains(NODE_NOTE);
        });
    }

    @Test
    public void wrapsAnEscapedCellValueWithoutHorizontalScrolling() throws Exception {
        String value = "<b> & " + TEXT + TEXT;
        NodeModel node = newMap().getRootNode();
        MapView mapView = mock(MapView.class);
        when(mapView.getModeController()).thenReturn(mode);
        NodeView nodeView = mock(NodeView.class);
        when(nodeView.getMap()).thenReturn(mapView);
        node.getMap().addExtension(MapStyleModel.class, mock(MapStyleModel.class));
        NodeStyleController styles = mock(NodeStyleController.class);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(styles);
        when(styles.getFont(any(), any())).thenReturn(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        when(styles.getTextWritingDirection(node)).thenReturn(TextWritingDirection.LEFT_TO_RIGHT);
        AttributeView view = attributeView(nodeView, node, mapView, new String[][] {{"Key", value}});
        limits(190, 80);
        SwingUtilities.invokeAndWait(() -> {
            JFrame frame = new JFrame();
            try {
                AttributeTable table = new AttributeTable(view);
                frame.setUndecorated(true);
                JButton focus = new JButton();
                frame.add(focus, BorderLayout.NORTH);
                frame.add(table);
                frame.setBounds(100, 100, 150, 75);
                show(frame, focus);
                TooltipTestSupport tip = hover(table, new Point(100, 8));
                Point origin = table.getLocationOnScreen();
                assertThat(tip.tooltip.getLocationOnScreen()).isEqualTo(new Point(origin.x, origin.y + table.getHeight() - 1));
                assertThat(tip.text()).contains(value);
                assertThat(tip.tooltip.getWidth()).isLessThanOrEqualTo(190);
                assertThat(tip.scroll.getHorizontalScrollBar().isVisible()).isFalse();
                tip.scrollDown();
                Point last = tip.position(tip.text().length() - 1).getLocation();
                assertThat(tip.scroll.getViewport().getViewRect().contains(last)).isTrue();
            }
            finally {
                NodeTooltipManager.getSharedInstance().hideTipWindow();
                frame.dispose();
            }
        });
    }
}
