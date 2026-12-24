package org.freeplane.view.swing.map.attribute;

import static org.assertj.core.api.Assertions.assertThat;
import static org.freeplane.core.ui.components.html.HtmlLayoutTestSupport.TEXT;
import static org.freeplane.view.swing.map.TooltipTestSupport.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Point;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.freeplane.api.TextWritingDirection;
import org.freeplane.core.ui.ActionAcceleratorManager;
import org.freeplane.features.attribute.NodeAttributeTableModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.nodestyle.NodeStyleController;
import org.freeplane.features.styles.MapStyleModel;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.MapViewTitleTestSupport;
import org.freeplane.view.swing.map.NodeTooltipManager;
import org.freeplane.view.swing.map.TooltipTestSupport;
import org.junit.Test;

public class AttributeTooltipTest extends MapViewTitleTestSupport {
    @Test
    public void wrapsAnEscapedCellValueWithoutHorizontalScrolling() throws Exception {
        String value = "<b> & " + TEXT + TEXT;
        NodeModel node = newMap().getRootNode();
        MapView mapView = mock(MapView.class);
        when(mapView.getModeController()).thenReturn(mode);
        AttributeTableModel model = mock(AttributeTableModel.class);
        when(model.getNode()).thenReturn(node);
        when(model.getNodeAttributeModel()).thenReturn(mock(NodeAttributeTableModel.class));
        when(model.getColumnCount()).thenReturn(2);
        when(model.getRowCount()).thenReturn(1);
        when(model.getValueAt(0, 0)).thenReturn("Key");
        when(model.getValueAt(0, 1)).thenReturn(value);
        when(text.getTransformedObject(eq(node), any(), eq(value), any())).thenReturn(value);
        AttributeView view = mock(AttributeView.class);
        NodeView nodeView = mock(NodeView.class);
        when(view.getNodeView()).thenReturn(nodeView);
        when(nodeView.getMap()).thenReturn(mapView);
        when(mapView.getMap()).thenReturn(node.getMap());
        when(mapView.resolveFont(any(Font.class))).thenAnswer(call -> call.getArgument(0));
        node.getMap().addExtension(MapStyleModel.class, mock(MapStyleModel.class));
        when(view.getNode()).thenReturn(node);
        when(view.getMapView()).thenReturn(mapView);
        when(view.getCurrentAttributeTableModel()).thenReturn(model);
        NodeStyleController styles = mock(NodeStyleController.class);
        when(mode.getExtension(NodeStyleController.class)).thenReturn(styles);
        when(styles.getFont(any(), any())).thenReturn(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        when(styles.getTextWritingDirection(node)).thenReturn(TextWritingDirection.LEFT_TO_RIGHT);
        ActionAcceleratorManager keys = mock(ActionAcceleratorManager.class);
        when(resources.getAcceleratorManager()).thenReturn(keys);
        when(keys.getAccelerator(anyString())).thenReturn(KeyStroke.getKeyStroke("DELETE"));
        when(input.getNodePopupMenu()).thenReturn(new JPopupMenu());
        when(resources.getBooleanProperty("show_node_tooltips")).thenReturn(true);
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
