package org.freeplane.view.swing.ui.mindmapmode;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.DefaultKeyboardFocusManager;
import java.awt.Graphics2D;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.Vector;

import javax.swing.JPanel;
import javax.swing.KeyStroke;

import org.freeplane.core.ui.ActionAcceleratorManager;
import org.freeplane.features.link.ConnectorArrows;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.ConnectorShape;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.link.mindmapmode.MLinkController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.mindmapmode.DeleteAction;
import org.freeplane.features.styles.MapViewLayout;
import org.freeplane.view.swing.map.MainView;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewTitleTestSupport;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.link.ConnectorView;
import org.freeplane.view.swing.map.link.ILinkView;
import org.junit.After;
import org.junit.Before;

public abstract class ConnectorMouseTestSupport extends MapViewTitleTestSupport {
    protected static final Point CURVE_POINT = new Point(260, 120);
    protected static final Point SOURCE_HANDLE = new Point(240, 120);
    protected MapModel map;
    protected MapView view;
    protected NodeModel source;
    protected NodeModel target;
    protected ConnectorModel connector;
    protected ConnectorView connectorView;
    protected MLinkController links;
    protected ActionAcceleratorManager accelerators;
    protected MMapMouseListener mouse;
    private KeyboardFocusManager previousKeyboardFocusManager;
    private final ConnectorKeyboardFocusManager keyboard = new ConnectorKeyboardFocusManager();

    @Before
    public void prepareMapAndConnector() throws Exception {
        previousKeyboardFocusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        KeyboardFocusManager.setCurrentKeyboardFocusManager(keyboard);
        map = newMap();
        view = mock(MapView.class);
        JPanel clientProperties = new JPanel();
        when(view.getClientProperty(any())).thenAnswer(call -> clientProperties.getClientProperty(call.getArgument(0)));
        doAnswer(call -> {
            clientProperties.putClientProperty(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(view).putClientProperty(any(), nullable(Object.class));
        Window window = mock(Window.class);
        when(window.isFocused()).thenReturn(true);
        when(view.getParent()).thenReturn(window);
        when(view.isValid()).thenReturn(true);
        when(view.getModeController()).thenReturn(mode);
        when(view.getLayoutType()).thenReturn(MapViewLayout.MAP);
        when(view.getZoom()).thenReturn(1f);
        when(view.getZoomed(anyInt())).thenAnswer(call -> call.getArgument(0));
        when(view.showsConnectorLines(anyBoolean())).thenReturn(true);
        doCallRealMethod().when(view).detectView(any(Point.class));
        doCallRealMethod().when(view).detectSelectedConnector(any(Point.class));
        doCallRealMethod().when(view).detectConnectorControlPoint(any(Point.class));

        links = mock(MLinkController.class);
        when(mode.getExtension(LinkController.class)).thenReturn(links);
        when(links.getShape(any(ConnectorModel.class))).thenReturn(ConnectorShape.CUBIC_CURVE);
        when(links.getColor(any(ConnectorModel.class))).thenReturn(Color.BLUE);
        when(links.getOpacity(any(ConnectorModel.class))).thenReturn(255);
        when(links.getWidth(any(ConnectorModel.class))).thenReturn(1);
        ConnectorArrows arrows = ConnectorArrows.BOTH;
        when(links.getArrows(any(ConnectorModel.class))).thenReturn(arrows);
        accelerators = mock(ActionAcceleratorManager.class);
        when(resources.getAcceleratorManager()).thenReturn(accelerators);
        when(accelerators.getAccelerator(DeleteAction.NAME)).thenReturn(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0));
        mouse = new MMapMouseListener();

        source = addNode("source", new Point(200, 120));
        target = addNode("target", new Point(400, 120));
        connector = new ConnectorModel(source, target.getID());
        connector.setStartInclination(new Point(40, 0));
        connector.setEndInclination(new Point(-40, 0));
        connectorView = new ConnectorView(connector, view.getNodeView(source), view.getNodeView(target), Color.WHITE);
        paintConnectors(connectorView);
    }

    @After
    public void restoreKeyboardFocusManager() {
        try {
            if (view != null) {
                key(KeyEvent.KEY_RELEASED, KeyEvent.VK_DELETE);
                key(KeyEvent.KEY_RELEASED, KeyEvent.VK_BACK_SPACE);
                key(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE);
            }
        }
        finally {
            KeyboardFocusManager.setCurrentKeyboardFocusManager(previousKeyboardFocusManager);
        }
    }

    protected NodeModel addNode(String id, Point linkPoint) {
        NodeModel node = new NodeModel(id, map);
        map.getRootNode().insert(node);
        node.setID(id);
        NodeView nodeView = mock(NodeView.class);
        when(nodeView.getMap()).thenReturn(view);
        when(nodeView.getNode()).thenReturn(node);
        when(nodeView.getParent()).thenReturn(view);
        when(nodeView.isContentVisible()).thenReturn(true);
        when(nodeView.getLinkPoint(nullable(Point.class))).thenAnswer(call -> new Point(linkPoint));
        when(nodeView.getZoomedFoldingMarkHalfSize()).thenReturn(4);
        MainView mainView = mock(MainView.class);
        when(mainView.getHeight()).thenReturn(40);
        when(nodeView.getMainView()).thenReturn(mainView);
        JPanel content = new JPanel();
        content.setBounds(linkPoint.x - 100, linkPoint.y - 20, 100, 40);
        when(nodeView.getContent()).thenReturn(content);
        when(view.getNodeView(node)).thenReturn(nodeView);
        return node;
    }

    protected void paintConnectors(ConnectorView... connectors) throws Exception {
        Graphics2D graphics = new BufferedImage(500, 250, BufferedImage.TYPE_INT_ARGB).createGraphics();
        try {
            for (ConnectorView painted : connectors)
                painted.paint(graphics);
        }
        finally {
            graphics.dispose();
        }
        field(view, "arrowLinkViews", new Vector<ILinkView>(Arrays.asList(connectors)));
    }

    protected MouseEvent mouseEvent(int id, Point point, int modifiers, int clicks) {
        final int button = id == MouseEvent.MOUSE_DRAGGED ? MouseEvent.NOBUTTON : MouseEvent.BUTTON1;
        return new MouseEvent(view, id, 0, modifiers, point.x, point.y, 0, 0, clicks, false, button);
    }

    protected KeyEvent key(int id, int code) {
        KeyEvent event = new KeyEvent(view, id, 0, 0, code, KeyEvent.CHAR_UNDEFINED);
        keyboard.dispatchToListeners(event);
        return event;
    }

    private static class ConnectorKeyboardFocusManager extends DefaultKeyboardFocusManager {
        void dispatchToListeners(KeyEvent event) {
            List<KeyEventDispatcher> dispatchers = getKeyEventDispatchers();
            if (dispatchers != null)
                for (KeyEventDispatcher dispatcher : dispatchers)
                    if (dispatcher.dispatchKeyEvent(event))
                        break;
        }
    }
}
