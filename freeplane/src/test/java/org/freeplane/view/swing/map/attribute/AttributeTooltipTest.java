package org.freeplane.view.swing.map.attribute;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.TEXT;
import static org.freeplane.view.swing.map.TooltipTestSupport.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.Font;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;

import javax.swing.Icon;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.freeplane.api.TextWritingDirection;
import org.freeplane.core.ui.ActionAcceleratorManager;
import org.freeplane.features.attribute.NodeAttributeTableModel;
import org.freeplane.features.icon.factory.IconFactory;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewTitleTestSupport;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.TooltipTestSupport;
import org.junit.Before;
import org.junit.Test;

public class AttributeTooltipTest extends MapViewTitleTestSupport {
    private static final String FIRST = "First value " + TEXT;
    private static final String SECOND = "Second value " + TEXT;
    private static final String LONG_KEY = "Long key " + TEXT;

    @Before
    public void configureAttributeRendering() throws Exception {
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

    private AttributeTable table(String[][] rows) {
        NodeModel node = newMap().getRootNode();
        MapView mapView = mock(MapView.class);
        when(mapView.getModeController()).thenReturn(mode);
        when(mapView.getZoom()).thenReturn(1f);
        NodeView nodeView = mock(NodeView.class);
        when(nodeView.getMap()).thenReturn(mapView);
        node.getMap().addExtension(MapStyleModel.class, mock(MapStyleModel.class));
        NodeStyleController styles = mock(NodeStyleController.class);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(styles);
        when(styles.getFont(any(), any())).thenReturn(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        when(styles.getTextWritingDirection(node)).thenReturn(TextWritingDirection.LEFT_TO_RIGHT);
        AttributeTable table = new AttributeTable(attributeView(nodeView, node, mapView, rows));
        table.setSize(150, rows.length * 30);
        table.setRowHeight(30);
        return table;
    }

    private String tooltipText(AttributeTable table, int row, int column) {
        Rectangle cell = table.getCellRect(row, column, true);
        return table.getToolTipText(new MouseEvent(table, MouseEvent.MOUSE_MOVED, 0, 0,
                cell.x + 10, cell.y + 10, 0, false));
    }

    @Test
    public void loadsMenuIconAtToolbarHeightAfterRenderingAttributeCell() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AttributeTable table = table(new String[][] {{"Key", FIRST}});
            table.prepareRenderer(table.getCellRenderer(0, 1), 0, 1);

            IconFactory uut = IconFactory.getInstance();
            Icon icon = uut.getIcon(getClass().getResource("/images/MoveToRootAction.svg"));

            int toolbarHeight = resources.getLengthQuantityProperty("toolbar_icon_height").toBaseUnitsRounded();
            assertThat(icon.getIconHeight()).isEqualTo(toolbarHeight);
        });
    }

    @Test
    public void offersTooltipsOnlyForClippedCells() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AttributeTable uut = table(new String[][] {{"Key", FIRST}, {LONG_KEY, SECOND}});
            assertThat(tooltipText(uut, 0, 0)).isNull();
            assertThat(tooltipText(uut, 1, 0)).contains(LONG_KEY);
            assertThat(tooltipText(uut, 0, 1)).contains(FIRST);
            assertThat(tooltipText(uut, 1, 1)).contains(SECOND);
        });
    }

    @Test
    public void wrapsAnEscapedCellValueWithoutHorizontalScrolling() throws Exception {
        String value = "<b> & " + TEXT + TEXT;
        limits(190, 80);
        SwingUtilities.invokeAndWait(() -> {
            AttributeTable table = table(new String[][] {{"Key", value}});
            TooltipTestSupport uut = render(table, tooltipText(table, 0, 1), true, null);
            assertThat(uut.text()).contains(value);
            assertThat(uut.tooltip.getWidth()).isLessThanOrEqualTo(190);
            assertThat(uut.scroll.getHorizontalScrollBar().isVisible()).isFalse();
            uut.scrollDown();
            Point last = uut.position(uut.text().length() - 1).getLocation();
            assertThat(uut.scroll.getViewport().getViewRect().contains(last)).isTrue();
        });
    }
}
