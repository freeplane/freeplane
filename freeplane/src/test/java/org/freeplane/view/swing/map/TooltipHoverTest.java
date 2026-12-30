package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.freeplane.features.map.NodeModel;
import org.freeplane.view.swing.map.TooltipHover.Target;
import org.junit.Before;
import org.junit.Test;

public class TooltipHoverTest extends NodeTooltipTestSupport {
    private final TooltipHover uut = new TooltipHover();
    private final Rectangle bounds = new Rectangle(0, 30, 120, 40);
    private final Point first = new Point(90, 8);
    private final Point second = new Point(90, 24);
    private JTable table;

    @Before
    public void arrangeNodeContent() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            map = newMap();
            node = map.getRootNode();
            NodeView view = createView();
            main.setToolTipText("Note");
            table = new JTable(2, 2) {
                @Override
                public String getToolTipText(MouseEvent event) {
                    int row = rowAtPoint(event.getPoint());
                    int column = columnAtPoint(event.getPoint());
                    return row == 0 && column == 0 ? null : row + ":" + column;
                }
            };
            table.setRowHeight(16);
            view.addContent(table, NodeView.DETAIL_VIEWER_POSITION);
            view.getContent().setBounds(0, 0, 150, 100);
            main.setBounds(0, 0, 150, 30);
            table.setBounds(0, 30, 150, 60);
        });
    }

    private void move(JComponent component, Point point) {
        MouseEvent event = new MouseEvent(component, MouseEvent.MOUSE_MOVED, 0, 0, point.x, point.y,
                point.x, point.y, 0, false, MouseEvent.NOBUTTON);
        uut.move(event, uut.displayed() != null, true);
    }

    private Target display(JComponent component, Point point) {
        move(component, point);
        assertThat(uut.afterDelay(false, point)).isNotNull();
        assertThat(uut.show(uut.pending(), bounds)).isTrue();
        return uut.displayed();
    }

    @Test
    public void waitsSeparatelyForEachRegisteredComponentOfOneNode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Target original = display(main, first);
            move(table, first);
            Target previous = uut.pending();
            uut.leave(table);
            assertThat(uut.pending()).isNull();
            move(table, first);
            assertThat(uut.pending()).isNotNull().isNotSameAs(previous);
            move(main, first);
            assertThat(uut.pending()).isNull();
            assertThat(uut.displayed()).isSameAs(original);
        });
    }

    @Test
    public void doesNotReopenADismissedTooltipAfterTheDelay() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            display(main, first);
            move(table, first);
            Target candidate = uut.pending();
            uut.dismiss();
            assertThat(uut.afterDelay(false, first)).isNull();
            assertThat(uut.show(candidate, bounds)).isFalse();
            assertThat(uut.displayed()).isNull();
        });
    }

    @Test
    public void dismissesTheTooltipOutsideTheSameNode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            NodeModel child = new NodeModel("child", map);
            node.insert(child);
            NodeView parent = main.getNodeView();
            MainView childText = otherView(child);
            parent.add(childText.getNodeView());
            for (JComponent other : new JComponent[] {childText, otherView(node), new JLabel()}) {
                display(main, first);
                move(other, first);
                assertThat(uut.displayed()).isNull();
                assertThat(uut.pending().component).isSameAs(other);
                uut.dismiss();
            }
        });
    }

    private MainView otherView(NodeModel model) {
        NodeView view = new NodeView(model, mapView);
        MainView label = new MainView();
        view.setMainView(label);
        return label;
    }

    @Test
    public void keepsTheNodeTooltipWhileCrossingCellsToReachIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Target original = display(main, first);
            move(table, first);
            move(table, second);
            uut.cancel();
            assertThat(uut.afterDelay(false, second)).isNull();
            assertThat(uut.displayed()).isSameAs(original);
        });
    }

    @Test
    public void replacesTheNodeTooltipAfterOneFullDelayInTheSameCell() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Target original = display(main, first);
            move(table, first);
            Target firstCell = uut.pending();
            move(table, second);
            Target secondCell = uut.pending();
            assertThat(secondCell).isNotSameAs(firstCell);
            move(table, new Point(10, 24));
            Target key = uut.pending();
            assertThat(key).isNotSameAs(secondCell);
            Point withinKey = new Point(13, 24);
            move(table, withinKey);
            assertThat(uut.pending()).isSameAs(key);
            assertThat(uut.displayed()).isSameAs(original);
            assertThat(uut.afterDelay(false, withinKey)).isEqualTo("1:0");
            assertThat(uut.show(key, bounds)).isTrue();
            assertThat(uut.displayed()).isSameAs(key);
        });
    }

    @Test
    public void replacesAVisibleCellTooltipOnlyAfterStayingInAnotherCell() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Target original = display(table, first);
            move(table, second);
            move(table, new Point(90, 50));
            assertThat(uut.pending()).isNull();
            assertThat(uut.displayed()).isSameAs(original);
            move(table, second);
            assertThat(uut.afterDelay(false, second)).isEqualTo("1:1");
            assertThat(uut.show(uut.pending(), bounds)).isTrue();
            assertThat(uut.displayed()).isNotSameAs(original);
        });
    }

    @Test
    public void keepsTheNodeTooltipWhenTheCellMovesAwayFromThePointer() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Target original = display(main, first);
            move(table, second);
            table.setRowHeight(30);
            assertThat(uut.afterDelay(false, second)).isNull();
            assertThat(uut.displayed()).isSameAs(original);
        });
    }

    @Test
    public void delaysReplacementWhenReturningFromTheTableToNodeText() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Target original = display(table, first);
            move(main, first);
            assertThat(uut.displayed()).isSameAs(original);
            assertThat(uut.afterDelay(false, first)).isEqualTo("Note");
            assertThat(uut.show(uut.pending(), bounds)).isTrue();
            assertThat(uut.displayed().component).isSameAs(main);
        });
    }

    @Test
    public void keepsTheNodeTooltipWhenTheCellHasNoTooltip() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Target original = display(main, first);
            Point key = new Point(10, 8);
            move(table, key);
            assertThat(uut.afterDelay(false, key)).isNull();
            assertThat(uut.displayed()).isSameAs(original);
        });
    }

    @Test
    public void keepsTheNodeTooltipWhenTheReplacementHasNoAvailableHeight() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Target original = display(main, first);
            move(table, first);
            Rectangle placement = TooltipPlacement.bounds(table, null, new Point(0, 41),
                    bounds.getSize(), new Rectangle(150, 100));
            assertThat(uut.show(uut.pending(), placement)).isFalse();
            assertThat(uut.displayed()).isSameAs(original);
        });
    }

    @Test
    public void doesNotShowTooltipsWhileAMenuIsOpen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            move(main, first);
            assertThat(uut.afterDelay(true, first)).isNull();
            assertThat(uut.displayed()).isNull();

            uut.dismiss();
            move(main, first);
            assertThat(uut.afterDelay(false, first)).isEqualTo("Note");
        });
    }

    @Test
    public void showsTheTooltipOfASelectedNodeWithoutTheMouse() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            uut.select(main);
            Target selected = uut.pending();
            assertThat(selected.isSelected()).isTrue();
            assertThat(selected.location).isEqualTo(main.getToolTipLocation(null));
            assertThat(uut.afterDelay(false, null)).isEqualTo("Note");
            assertThat(uut.show(selected, bounds)).isTrue();
            assertThat(uut.displayed()).isSameAs(selected);
        });
    }

    @Test
    public void ignoresTheRestingPointerAfterSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            uut.select(main);
            Target selected = uut.pending();
            JLabel other = new JLabel();
            move(other, first);
            move(other, first);
            assertThat(uut.pending()).isSameAs(selected);
            assertThat(uut.show(selected, bounds)).isTrue();
            move(other, first);
            assertThat(uut.displayed()).isSameAs(selected);
            assertThat(uut.pending()).isNull();
        });
    }

    @Test
    public void followsTheMouseWhenItMovesAfterSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JLabel other = new JLabel();
            for (boolean isDisplayed : new boolean[] {false, true}) {
                uut.select(main);
                if (isDisplayed)
                    assertThat(uut.show(uut.pending(), bounds)).isTrue();
                move(other, first);
                move(other, second);
                assertThat(uut.displayed()).isNull();
                assertThat(uut.pending().component).isSameAs(other);
                assertThat(uut.pending().isSelected()).isFalse();
            }
        });
    }

    @Test
    public void hoversTheSelectedNodeWhenTheMouseMovesInsideIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            uut.select(main);
            move(main, first);
            move(main, second);
            assertThat(uut.pending().component).isSameAs(main);
            assertThat(uut.pending().isSelected()).isFalse();
        });
    }

    @Test
    public void replacesThePreviousSelection() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            uut.select(main);
            Target previous = uut.pending();
            MainView next = otherView(node);
            uut.select(next);
            assertThat(uut.show(previous, bounds)).isFalse();
            assertThat(uut.show(uut.pending(), bounds)).isTrue();
            uut.select(main);
            assertThat(uut.displayed()).isNull();
            assertThat(uut.pending().component).isSameAs(main);
        });
    }

    @Test
    public void doesNotShowTheTooltipOfASelectedNodeWhileAMenuIsOpen() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            uut.select(main);
            assertThat(uut.afterDelay(true, null)).isNull();
        });
    }
}
