package org.freeplane.view.swing.map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Point;
import java.awt.event.MouseEvent;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.freeplane.core.ui.DoubleClickTimer;
import org.freeplane.features.map.IMapSelection;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.view.swing.ui.mindmapmode.MNodeMotionListener;
import org.junit.Before;
import org.junit.Test;

public class MNodeMotionListenerTest extends MapViewTitleTestSupport {
    private static final Point ABOVE_FOLDING_MARK = new Point(225, 4);
    private static final Point INSIDE_NODE = new Point(50, 15);
    private MNodeMotionListener mouse;
    private MainView main;
    private NodeModel node;

    @Before
    public void prepareSelectedNode() throws Exception {
        MapModel map = newMap();
        node = new NodeModel("Core Principles", map);
        map.getRootNode().insert(node);
        node.insert(new NodeModel("Quantization of Energy", map));
        node.setFolded(true);
        IMapSelection selection = mock(IMapSelection.class);
        when(controller.getSelection()).thenReturn(selection);
        when(selection.size()).thenReturn(1);
        when(selection.isSelected(node)).thenReturn(true);
        when(mode.canEdit(map)).thenReturn(true);
        when(resources.getBooleanProperty("edit_on_double_click")).thenReturn(true);
        when(resources.getBooleanProperty("fold_on_click_inside")).thenReturn(true);
        when(resources.getProperty("mouse_over_folding")).thenReturn("disabled");

        MapView mapView = mock(MapView.class);
        when(mapView.getMap()).thenReturn(map);
        when(mapView.getModeController()).thenReturn(mode);
        when(mapView.isSelected()).thenReturn(true);
        when(mapView.getZoom()).thenReturn(1f);
        NodeView view = mock(NodeView.class);
        when(view.getNode()).thenReturn(node);
        when(view.getParent()).thenReturn(mapView);
        when(view.getMap()).thenReturn(mapView);
        when(view.isSelected()).thenReturn(true);
        when(view.getZoomedFoldingSwitchMinWidth()).thenReturn(32);
        SwingUtilities.invokeAndWait(() -> {
            mouse = new MNodeMotionListener();
            main = spy(new MainView());
            doReturn(view).when(main).getParent();
            when(view.getMainView()).thenReturn(main);
            main.setPainter(new ForkPainter(main));
            main.setSize(210, 30);
        });
    }

    @Test
    public void foldingPressDoesNotToggleAgainWhenTheClickFallsInsideTheNode() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertThat(main.isInFoldingRegion(ABOVE_FOLDING_MARK)).isTrue();
            assertThat(main.getFoldingControlBounds().contains(ABOVE_FOLDING_MARK)).isFalse();
            mouse.mousePressed(event(MouseEvent.MOUSE_PRESSED, ABOVE_FOLDING_MARK));
            verify(mapController).toggleFoldedAndScroll(node);

            main.setSize(268, 30);
            assertThat(main.isInFoldingRegion(ABOVE_FOLDING_MARK)).isFalse();
            assertThat(main.contains(ABOVE_FOLDING_MARK)).isTrue();
            mouse.mouseReleased(event(MouseEvent.MOUSE_RELEASED, ABOVE_FOLDING_MARK));
            mouse.mouseClicked(event(MouseEvent.MOUSE_CLICKED, ABOVE_FOLDING_MARK));
        });
        awaitDoubleClickInterval();
        verify(mapController).toggleFoldedAndScroll(node);
    }

    @Test
    public void nextClickInsideTheSelectedNodeStillTogglesFolding() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            click(ABOVE_FOLDING_MARK);
            verify(mapController).toggleFoldedAndScroll(node);
            click(INSIDE_NODE);
            verify(mapController).toggleFoldedAndScroll(node);
        });
        awaitDoubleClickInterval();
        verify(mapController, times(2)).toggleFoldedAndScroll(node);
    }

    @Test
    public void foldingPressWithoutAClickDoesNotSuppressTheNextClick() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            mouse.mousePressed(event(MouseEvent.MOUSE_PRESSED, ABOVE_FOLDING_MARK));
            mouse.mouseReleased(event(MouseEvent.MOUSE_RELEASED, ABOVE_FOLDING_MARK));
            verify(mapController).toggleFoldedAndScroll(node);
            click(INSIDE_NODE);
        });
        awaitDoubleClickInterval();
        verify(mapController, times(2)).toggleFoldedAndScroll(node);
    }

    private void click(Point point) {
        mouse.mousePressed(event(MouseEvent.MOUSE_PRESSED, point));
        mouse.mouseReleased(event(MouseEvent.MOUSE_RELEASED, point));
        mouse.mouseClicked(event(MouseEvent.MOUSE_CLICKED, point));
    }

    private MouseEvent event(int id, Point point) {
        return new MouseEvent(main, id, System.currentTimeMillis(), 0, point.x, point.y,
                point.x, point.y, 1, false, MouseEvent.BUTTON1);
    }

    private void awaitDoubleClickInterval() throws InterruptedException {
        CountDownLatch elapsed = new CountDownLatch(1);
        Timer timer = new Timer(DoubleClickTimer.MAX_TIME_BETWEEN_CLICKS, e -> elapsed.countDown());
        timer.setRepeats(false);
        timer.start();
        assertThat(elapsed.await(5, TimeUnit.SECONDS)).isTrue();
    }
}
