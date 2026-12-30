package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.awt.Rectangle;

import javax.swing.SwingUtilities;

import org.freeplane.features.map.NodeModel;
import org.junit.Before;
import org.junit.Test;

public class MainViewPainterFoldedCountTest extends MapViewTitleTestSupport {
    private static final Rectangle MARK = new Rectangle(99, 11, 6, 8);
    private static final Rectangle FOLDING_CONTROL = new Rectangle(99, 5, 20, 20);

    private NodeView nodeView;
    private MainViewPainter painter;

    @Before
    public void prepareFoldedNode() throws Exception {
        NodeModel node = new NodeModel("node", null);
        node.insert(new NodeModel("child", null));
        MapView mapView = mock(MapView.class);
        when(mapView.getZoomed(anyDouble())).thenReturn(3);
        nodeView = mock(NodeView.class);
        when(nodeView.getNode()).thenReturn(node);
        when(nodeView.getMap()).thenReturn(mapView);
        when(nodeView.isFolded()).thenReturn(true);
        when(nodeView.getZoomedFoldingMarkHalfSize()).thenReturn(4);
        when(nodeView.getZoomedFoldingSwitchMinWidth()).thenReturn(20);
        SwingUtilities.invokeAndWait(() -> {
            MainView mainView = spy(new MainView());
            doReturn(nodeView).when(mainView).getParent();
            when(nodeView.getMainView()).thenReturn(mainView);
            painter = new RectanglePainter(mainView, null);
            mainView.setPainter(painter);
            mainView.setSize(100, 30);
        });
    }

    @Test
    public void keepsMarkBoundsIfPreferenceIsOff() {
        assertThat(painter.getFoldingRectangleBounds(nodeView, false)).isEqualTo(MARK);
        assertThat(painter.getFoldingRectangleBounds(nodeView, true)).isEqualTo(FOLDING_CONTROL);
    }

    @Test
    public void usesFoldingControlBoundsForFoldedNode() {
        when(resources.getBooleanProperty(FoldedNodeCount.SHOW_PROPERTY)).thenReturn(true);

        assertThat(painter.getFoldingRectangleBounds(nodeView, false)).isEqualTo(FOLDING_CONTROL);
        assertThat(painter.getFoldingRectangleBounds(nodeView, true)).isEqualTo(FOLDING_CONTROL);
    }

    @Test
    public void keepsMarkBoundsOfUnfoldedNode() {
        when(resources.getBooleanProperty(FoldedNodeCount.SHOW_PROPERTY)).thenReturn(true);
        when(nodeView.isFolded()).thenReturn(false);

        assertThat(painter.getFoldingRectangleBounds(nodeView, false).isEmpty()).isTrue();
    }
}
