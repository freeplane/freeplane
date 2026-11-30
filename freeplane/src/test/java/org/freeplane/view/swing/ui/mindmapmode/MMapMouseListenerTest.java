package org.freeplane.view.swing.ui.mindmapmode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

import javax.swing.SwingUtilities;

import org.freeplane.core.undo.IActor;
import org.freeplane.core.undo.UndoHandler;
import org.freeplane.core.util.Compat;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.NodeLinks;
import org.freeplane.features.map.NodeModel;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.link.ConnectorView;
import org.junit.Test;

public class MMapMouseListenerTest extends ConnectorMouseTestSupport {
    @Test
    public void deletingDuringADragRestoresTheOriginalConnectorWithOneUndo() throws Exception {
        NodeLinks sourceLinks = NodeLinks.createLinkExtension(source);
        sourceLinks.addArrowlink(connector);
        UndoHandler undo = new UndoHandler(map);
        doAnswer(call -> {
            IActor actor = call.getArgument(0);
            undo.addActor(actor);
            actor.act();
            return null;
        }).when(mode).execute(any(IActor.class), eq(map));
        doCallRealMethod().when(links).removeArrowLink(connector);
        doCallRealMethod().when(links).setArrowLinkEndPoints(eq(connector), nullable(Point.class), nullable(Point.class));
        selectAndPaintConnector();

        SwingUtilities.invokeAndWait(() -> {
            mouse.mousePressed(mouseEvent(MouseEvent.MOUSE_PRESSED, SOURCE_HANDLE, 0, 1));
            mouse.mouseDragged(mouseEvent(MouseEvent.MOUSE_DRAGGED, new Point(275, 125), 0, 0));
            assertThat(connector.getStartInclination()).isNotEqualTo(new Point(40, 0));

            key(KeyEvent.KEY_PRESSED, KeyEvent.VK_DELETE);
            assertThat(sourceLinks.getLinks()).isEmpty();
            undo.forceNewTransaction();
            mouse.mouseReleased(mouseEvent(MouseEvent.MOUSE_RELEASED, new Point(275, 125), 0, 1));
            undo.undo();

            assertThat(sourceLinks.getLinks()).singleElement().isSameAs(connector);
            assertThat(connector.getStartInclination()).isEqualTo(new Point(40, 0));
            assertThat(connector.getEndInclination()).isEqualTo(new Point(-40, 0));
        });
    }

    @Test
    public void draggingOneHandleLeavesTheOtherInclinationInherited() throws Exception {
        connector.setEndInclination(null);
        when(links.getEndInclination(connector)).thenReturn(new Point(-40, 0));
        selectAndPaintConnector();
        useActualInclinationEdit();
        Point newHandle = new Point(280, 120);

        SwingUtilities.invokeAndWait(() -> {
            mouse.mousePressed(mouseEvent(MouseEvent.MOUSE_PRESSED, SOURCE_HANDLE, 0, 1));
            mouse.mouseDragged(mouseEvent(MouseEvent.MOUSE_DRAGGED, newHandle, 0, 0));
            mouse.mouseReleased(mouseEvent(MouseEvent.MOUSE_RELEASED, newHandle, 0, 1));

            assertThat(connector.getStartInclination()).isEqualTo(new Point(80, 0));
            assertThat(connector.getEndInclination()).isNull();
        });
    }

    @Test
    public void ctrlDragKeepsTheInitialInheritedLengthAcrossMouseEvents() throws Exception {
        connector.setStartInclination(null);
        when(links.getStartInclination(connector)).thenReturn(new Point(40, 0));
        selectAndPaintConnector();
        useActualInclinationEdit();
        int ctrl = Compat.isMacOsX() ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;

        SwingUtilities.invokeAndWait(() -> {
            mouse.mousePressed(mouseEvent(MouseEvent.MOUSE_PRESSED, SOURCE_HANDLE, ctrl, 1));
            mouse.mouseDragged(mouseEvent(MouseEvent.MOUSE_DRAGGED, new Point(250, 198), ctrl, 0));
            assertThat(connector.getStartInclination()).isEqualTo(new Point(32, 25));

            mouse.mouseDragged(mouseEvent(MouseEvent.MOUSE_DRAGGED, new Point(280, 120), ctrl, 0));
            mouse.mouseReleased(mouseEvent(MouseEvent.MOUSE_RELEASED, new Point(280, 120), ctrl, 1));

            assertThat(connector.getStartInclination()).isEqualTo(new Point(40, 0));
        });
    }

    @Test
    public void draggingTheCurveStillAdjustsTheNearerEnd() throws Exception {
        NodeView root = mock(NodeView.class);
        when(root.getNode()).thenReturn(map.getRootNode());
        when(view.getRoot()).thenReturn(root);
        NodeView sourceView = view.getNodeView(source);
        when(sourceView.hasStandardLayoutWithRootNode(map.getRootNode())).thenReturn(true);
        when(sourceView.isTopOrLeft()).thenReturn(false);
        source.addViewer(sourceView);
        useActualInclinationEdit();
        Point dragPoint = new Point(275, 125);

        SwingUtilities.invokeAndWait(() -> {
            mouse.mousePressed(mouseEvent(MouseEvent.MOUSE_PRESSED, CURVE_POINT, 0, 1));
            mouse.mouseDragged(mouseEvent(MouseEvent.MOUSE_DRAGGED, dragPoint, 0, 0));
            mouse.mouseReleased(mouseEvent(MouseEvent.MOUSE_RELEASED, dragPoint, 0, 1));

            assertThat(connector.getStartInclination()).isEqualTo(new Point(55, 5));
            assertThat(connector.getEndInclination()).isEqualTo(new Point(-40, 0));
        });
    }

    @Test
    public void ctrlDragFromTheCurveStartsASelectionRectangle() throws Exception {
        int ctrl = Compat.isMacOsX() ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;

        SwingUtilities.invokeAndWait(() -> {
            mouse.mousePressed(mouseEvent(MouseEvent.MOUSE_PRESSED, CURVE_POINT, ctrl, 1));
            mouse.mouseDragged(mouseEvent(MouseEvent.MOUSE_DRAGGED, new Point(290, 140), ctrl, 0));
            mouse.mouseReleased(mouseEvent(MouseEvent.MOUSE_RELEASED, new Point(290, 140), ctrl, 1));

            verify(view).setSelectionRectangle(new Rectangle(260, 120, 30, 20));
            verify(links, never()).setArrowLinkEndPoints(eq(connector), nullable(Point.class), nullable(Point.class));
        });
    }

    @Test
    public void doubleClickAtACrossingFollowsTheConnectorPickedOnTheFirstPress() throws Exception {
        NodeModel crossedSource = addNode("crossedSource", new Point(260, 40));
        NodeModel crossedTarget = addNode("crossedTarget", new Point(260, 200));
        ConnectorModel crossed = new ConnectorModel(crossedSource, crossedTarget.getID());
        crossed.setStartInclination(new Point(0, 40));
        crossed.setEndInclination(new Point(0, -40));
        ConnectorView crossedView = new ConnectorView(crossed, view.getNodeView(crossedSource), view.getNodeView(crossedTarget), Color.WHITE);
        when(view.getNodeView(source).isSelected()).thenAnswer(call -> !ConnectorView.showsControlPoints(view));
        paintConnectors(crossedView, connectorView);

        SwingUtilities.invokeAndWait(() -> {
            assertThat(view.detectView(CURVE_POINT)).isSameAs(connectorView);
            clickCurve(1);
            assertThat(view.detectView(CURVE_POINT)).isSameAs(crossedView);

            clickCurve(2);

            verify(links).goToLinkedNode(target);
            verify(links, never()).goToLinkedNode(crossedSource);
            verify(links, never()).goToLinkedNode(crossedTarget);
        });
    }

    private void clickCurve(int count) {
        mouse.mousePressed(mouseEvent(MouseEvent.MOUSE_PRESSED, CURVE_POINT, 0, count));
        mouse.mouseReleased(mouseEvent(MouseEvent.MOUSE_RELEASED, CURVE_POINT, 0, count));
        mouse.mouseClicked(mouseEvent(MouseEvent.MOUSE_CLICKED, CURVE_POINT, 0, count));
    }

    private void selectAndPaintConnector() throws Exception {
        SwingUtilities.invokeAndWait(() -> clickCurve(1));
        paintConnectors(connectorView);
    }

    private void useActualInclinationEdit() {
        doCallRealMethod().when(links).setArrowLinkEndPoints(eq(connector), nullable(Point.class), nullable(Point.class));
        doAnswer(call -> {
            IActor actor = call.getArgument(0);
            actor.act();
            return null;
        }).when(mode).execute(any(IActor.class), eq(map));
    }
}
