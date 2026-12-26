package org.freeplane.view.swing.map;


import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;
import java.lang.ref.WeakReference;

import javax.swing.BorderFactory;
import javax.swing.FocusManager;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToolTip;
import javax.swing.MenuElement;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.text.JTextComponent;

import org.freeplane.core.extension.IExtension;
import org.freeplane.core.resources.IFreeplanePropertyListener;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.MouseInsideListener;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.map.IMapChangeListener;
import org.freeplane.features.map.INodeSelectionListener;
import org.freeplane.features.map.MapController;
import org.freeplane.features.map.NodeDeletionEvent;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.map.NodeMoveEvent;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;

public class NodeTooltipManager implements IExtension{
	public static final String TOOLTIP_LOCATION_ABOVE = "above";
	public static final String TOOLTIP_LOCATION_PROPERTY = "tooltipLocation";
	private static final String TOOL_TIP_MANAGER = "toolTipManager.";
	private static final String TOOL_TIP_MANAGER_INITIAL_DELAY = "toolTipManager.initialDelay";
	private static final String RESOURCES_SHOW_NODE_TOOLTIPS = "show_node_tooltips";
	private static final NodeTooltipManager INSTANCE;
	static {
	    INSTANCE = new NodeTooltipManager();
        setTooltipDelays(INSTANCE);
        UIManager.put("PopupMenu.consumeEventOnClose", Boolean.FALSE);
        ResourceController.getResourceController().addPropertyChangeListener(new IFreeplanePropertyListener() {
            @Override
            public void propertyChanged(final String propertyName, final String newValue, final String oldValue) {
                if (propertyName.startsWith(TOOL_TIP_MANAGER)) {
                    setTooltipDelays(INSTANCE);
                }
            }
        });
	}

	private final Timer enterTimer;
	private final Timer exitTimer;
    private Hover displayed;
    private Hover pending;
    private JPopupMenu tipPopup;
	private JToolTip tip;
	final private ComponentMouseListener componentMouseListener;
	private WeakReference<Component> focusOwnerRef;
	private MouseInsideListener mouseInsideContentListener;
	private MouseInsideListener mouseInsideTooltipListener;

    private static final class Hover {
        final JComponent component;
        final Point location;
        MouseEvent event;
        int row;
        int column;

        Hover(MouseEvent event) {
            component = (JComponent) event.getComponent();
            location = component.getToolTipLocation(event);
            update(event);
        }

        void update(MouseEvent event) {
            this.event = event;
            if (component instanceof JTable) {
                JTable table = (JTable) component;
                row = table.rowAtPoint(event.getPoint());
                column = table.columnAtPoint(event.getPoint());
            }
        }

        boolean isSameTarget(MouseEvent event) {
            return component == event.getComponent() && isSameCell(event.getPoint());
        }

        boolean isUnderPointer() {
            Point point = event.getLocationOnScreen();
            SwingUtilities.convertPointFromScreen(point, component);
            return component.getVisibleRect().contains(point) && isSameCell(point);
        }

        private boolean isSameCell(Point point) {
            if (!(component instanceof JTable))
                return true;
            JTable table = (JTable) component;
            return row == table.rowAtPoint(point) && column == table.columnAtPoint(point);
        }
    }

    public static NodeTooltipManager getSharedInstance(){
        return INSTANCE;
    }

	public static NodeTooltipManager getSharedInstance(ModeController modeController){
		{
			final NodeTooltipManager instance = modeController.getExtension(NodeTooltipManager.class);
			if(instance != null){
				return instance;
			}
		}
		IMapChangeListener mapChangeListener = new IMapChangeListener() {

			@Override
            public void onNodeDeleted(NodeDeletionEvent nodeDeletionEvent) {
				INSTANCE.hideTipWindow();
            }

			@Override
            public void onNodeInserted(NodeModel parent, NodeModel child, int newIndex) {
				INSTANCE.hideTipWindow();
            }

			@Override
            public void onNodeMoved(NodeMoveEvent nodeMoveEvent) {
				INSTANCE.hideTipWindow();
            }

		};
		MapController mapController = modeController.getMapController();
		mapController.addUIMapChangeListener(mapChangeListener);
		INodeSelectionListener nodeSelectionListener = new INodeSelectionListener() {

			@Override
			public void onSelect(NodeModel node) {
                Hover source = INSTANCE.displayed != null ? INSTANCE.displayed : INSTANCE.pending;
                NodeView view = source == null ? null : (NodeView) SwingUtilities.getAncestorOfClass(NodeView.class, source.component);
				if(view != null && node.equals(view.getNode()))
					return;
				INSTANCE.hideTipWindow();
			}

			@Override
			public void onDeselect(NodeModel node) {
			}
		};
		mapController.addNodeSelectionListener(nodeSelectionListener);
		modeController.addExtension(NodeTooltipManager.class, INSTANCE);
		return INSTANCE;
	}
	private static void setTooltipDelays(NodeTooltipManager instance) {
		final int initialDelay = ResourceController.getResourceController().getIntProperty(
		    TOOL_TIP_MANAGER_INITIAL_DELAY, 0);
		instance.setInitialDelay(initialDelay);
    }
	private NodeTooltipManager() {
		enterTimer = new Timer(750, new InsideTimerAction());
		enterTimer.setRepeats(false);
		exitTimer = new Timer(150, new ExitTimerAction());
		exitTimer.setRepeats(false);
		componentMouseListener = new ComponentMouseListener();
	}

	/**
	* Specifies the initial delay value.
	*
	* @param milliseconds  the number of milliseconds to delay
	*        (after the cursor has paused) before displaying the
	*        tooltip
	* @see #getInitialDelay
	*/
	public void setInitialDelay(int milliseconds) {
		enterTimer.setInitialDelay(milliseconds);
	}

	/**
	 * Returns the initial delay value.
	 *
	 * @return an integer representing the initial delay value,
	 *		in milliseconds
	 * @see #setInitialDelay
	 */
	public int getInitialDelay() {
		return enterTimer.getInitialDelay();
	}


    private void showTipWindow(Hover target, String text) {
        JComponent component = target.component;
        KeyboardFocusManager focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        Component focusOwner = focusManager.getFocusOwner();
        if (!component.isShowing() || (component instanceof JComboBox && ((JComboBox<?>) component).isPopupVisible())
                || focusManager.getFocusedWindow() != SwingUtilities.windowForComponent(component) || focusOwner == null)
            return;
        JToolTip newTip = component.createToolTip();
        newTip.setTipText(text);
        boolean textTooltip = newTip instanceof FreeplaneTooltip && newTip.getComponent(0) instanceof JScrollPane;
        JPopupMenu popup = textTooltip ? new TextPopup() : new JPopupMenu();
        popup.setBorder(BorderFactory.createEmptyBorder());
        popup.setLayout(new GridLayout(1, 1));
        popup.add(newTip);
        final Rectangle desktopBounds = UITools.getAvailableScreenBounds(component);
        final Dimension popupPreferredSize = popup.getPreferredSize();

        Point desiredLocation;
        int popupAllowedHeight;

        if (target.location != null) {
            desiredLocation = new Point(target.location);
            final Point onScreenLocation = new Point(desiredLocation);
            SwingUtilities.convertPointToScreen(onScreenLocation, component);
            if (component instanceof MainView) {
                int rightmost = desktopBounds.x + desktopBounds.width - popupPreferredSize.width;
                int x = Math.max(desktopBounds.x, Math.min(onScreenLocation.x, rightmost));
                desiredLocation.translate(x - onScreenLocation.x, 0);
            }
            popupAllowedHeight = desktopBounds.y + desktopBounds.height - onScreenLocation.y;
        } else {
            // Check if tooltip should be shown above based on client property
            Object tooltipLocationProperty = component.getClientProperty(TOOLTIP_LOCATION_PROPERTY);
            boolean showAbove = TOOLTIP_LOCATION_ABOVE.equals(tooltipLocationProperty);

            if (showAbove) {
                desiredLocation = new Point(0, -popupPreferredSize.height);
                final Point onScreenLocation = new Point(desiredLocation);
                SwingUtilities.convertPointToScreen(onScreenLocation, component);
                popupAllowedHeight = onScreenLocation.y - desktopBounds.y;
            } else {
                desiredLocation = new Point(0, component.getHeight() - 1);
                final Point onScreenLocation = new Point(desiredLocation);
                SwingUtilities.convertPointToScreen(onScreenLocation, component);
                popupAllowedHeight = desktopBounds.y + desktopBounds.height - onScreenLocation.y;
            }
        }

        if (popupAllowedHeight <= 0 || target != pending)
            return;
        popup.setPreferredSize(new Dimension(popupPreferredSize.width, Math.min(popupAllowedHeight, popupPreferredSize.height)));
        hideTipWindow();
        displayed = target;
        tip = newTip;
        tipPopup = popup;
        focusOwnerRef = new WeakReference<>(focusOwner);
        JComponent content = nodeContent(component);
        trackMouse(content != null ? content : component, target.event);
        mouseInsideTooltipListener = new MouseInsideListener(popup) {
            @Override
            public void mouseEntered(MouseEvent event) {
                super.mouseEntered(event);
                cancelPendingTooltip();
                enableTextPopupFocus(event);
            }

            @Override
            public void mouseMoved(MouseEvent event) {
                super.mouseMoved(event);
                enableTextPopupFocus(event);
            }

            @Override
            public void mousePressed(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event) && event.getComponent() instanceof JTextComponent)
                    enableTextPopupFocus(event);
            }

            private void enableTextPopupFocus(MouseEvent event) {
                if (popup instanceof TextPopup)
                    ((TextPopup) popup).enableWindowFocus(event);
            }
        };
        popup.show(component, desiredLocation.x, desiredLocation.y);
        SwingUtilities.invokeLater(() -> {
            if (popup != tipPopup)
                return;
            if (!textTooltip)
                focusOwner.requestFocus();
            exitTimer.start();
        });
    }

    private static class TextPopup extends JPopupMenu {
        private Window popupWindow;
        private boolean autoRequestFocus;
        private boolean focusableWindow;

        TextPopup() {
            setFocusable(false);
        }

        @Override
        public void addNotify() {
            super.addNotify();
            Window window = SwingUtilities.windowForComponent(this);
            if (window != null && window != SwingUtilities.windowForComponent(getInvoker())) {
                popupWindow = window;
                autoRequestFocus = window.isAutoRequestFocus();
                focusableWindow = window.getFocusableWindowState();
                window.setAutoRequestFocus(false);
                window.setFocusableWindowState(false);
            }
        }

        void enableWindowFocus(MouseEvent event) {
            if (popupWindow == null || popupWindow.getFocusableWindowState())
                return;
            popupWindow.setFocusableWindowState(true);
            if (event.getID() == MouseEvent.MOUSE_PRESSED)
                event.getComponent().requestFocus();
        }

        @Override
        public void removeNotify() {
            if (popupWindow != null) {
                popupWindow.setFocusableWindowState(focusableWindow);
                popupWindow.setAutoRequestFocus(autoRequestFocus);
                popupWindow = null;
            }
            super.removeNotify();
        }
    }

    private void cancelPendingTooltip() {
        enterTimer.stop();
        pending = null;
    }

    public void hideTipWindow() {
        cancelPendingTooltip();
        exitTimer.stop();
        displayed = null;
        if (mouseInsideContentListener != null) {
            mouseInsideContentListener.disconnect();
            mouseInsideContentListener = null;
        }
        if (tipPopup != null) {
			final Component component;
			final Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
			if(focusOwner != null && SwingUtilities.isDescendingFrom(focusOwner, tip)){
				component = focusOwnerRef.get();
			}
			else
				component = null;
			tipPopup.setVisible(false);
			if(component != null)
				component.requestFocusInWindow();
			tipPopup = null;
			mouseInsideTooltipListener.disconnect();
            mouseInsideTooltipListener = null;
			tip = null;
			focusOwnerRef = null;
		}
	}

	/**
	 * Registers a component for tooltip management.
	 * <p>
	 * This will register key bindings to show and hide the tooltip text
	 * only if <code>component</code> has focus bindings. This is done
	 * so that components that are not normally focus traversable, such
	 * as <code>JLabel</code>, are not made focus traversable as a result
	 * of invoking this method.
	 *
	 * @param component  a <code>JComponent</code> object to add
	 * @see JComponent#isFocusTraversable
	 */
	public void registerComponent(JComponent component) {
		component.removeMouseListener(componentMouseListener);
		component.removeMouseMotionListener(componentMouseListener);
		component.addMouseListener(componentMouseListener);
		component.addMouseMotionListener(componentMouseListener);
	}

	/**
	 * Removes a component from tooltip control.
	 *
	 * @param component  a <code>JComponent</code> object to remove
	 */
	public void unregisterComponent(JComponent component) {
		component.removeMouseListener(componentMouseListener);
		component.removeMouseMotionListener(componentMouseListener);
	}

	public void ignoreGlobalShowTooltipOption(JComponent component) {
		component.putClientProperty(RESOURCES_SHOW_NODE_TOOLTIPS, Boolean.TRUE);
	}

	private class ComponentMouseListener extends MouseAdapter implements MouseMotionListener{

		@Override
        public void mouseEntered(MouseEvent event) {
			initiateToolTip(event);
		}
		@Override
        public void mouseMoved(MouseEvent event) {
			initiateToolTip(event);
		}
		@Override
        public void mouseExited(MouseEvent event) {
            if (displayed != null && pending != null && pending.component == event.getComponent())
                cancelPendingTooltip();
        }

		@Override
        public void mouseDragged(MouseEvent e) {
        }
		@Override
        public void mousePressed(MouseEvent e) {
	        hideTipWindow();
        }
	}

	private void initiateToolTip(MouseEvent event) {
		JComponent component = (JComponent) event.getSource();
		Window focusedWindow = FocusManager.getCurrentManager().getFocusedWindow();
		if (focusedWindow == null) {
			return;
		}
        final ModeController mc = Controller.getCurrentController().getModeController();
        final JPopupMenu popupmenu = mc.getUserInputListenerFactory().getNodePopupMenu();
        if(popupmenu.isShowing()){
            return;
        }
        if(event.getX() < 0 || event.getY() < 0 || event.getX() >= component.getWidth() || event.getY() >= component.getHeight())
        	return;
        if (displayed != null && tipPopup.isShowing()) {
            if (displayed.isSameTarget(event)) {
                cancelPendingTooltip();
                return;
            }
            if (sharesNodeContent(component)) {
                scheduleReplacement(event);
                return;
            }
            if (displayed.component == component)
                return;
        }
        else if (displayed == null && pending != null && pending.component == component) {
            pending.update(event);
            return;
        }
        hideTipWindow();
        if (isEnabledFor(component)) {
            trackMouse(component instanceof MainView ? ((MainView) component).getNodeView().getContent() : component, event);
            pending = new Hover(event);
            enterTimer.restart();
        }
    }

    private boolean isEnabledFor(JComponent component) {
        return ResourceController.getResourceController().getBooleanProperty(RESOURCES_SHOW_NODE_TOOLTIPS)
                || Boolean.TRUE.equals(component.getClientProperty(RESOURCES_SHOW_NODE_TOOLTIPS));
    }

    private void trackMouse(JComponent content, MouseEvent event) {
        mouseInsideContentListener = new MouseInsideListener(content);
        mouseInsideContentListener.mouseEntered(event);
    }

    private static JComponent nodeContent(JComponent component) {
        NodeView view = (NodeView) SwingUtilities.getAncestorOfClass(NodeView.class, component);
        if (view == null)
            return null;
        JComponent content = view.getContent();
        return content != null && SwingUtilities.isDescendingFrom(component, content) ? content : null;
    }

    private boolean sharesNodeContent(JComponent component) {
        JComponent content = nodeContent(displayed.component);
        return content != null && content == nodeContent(component);
    }

    private void scheduleReplacement(MouseEvent event) {
        if (pending != null && pending.isSameTarget(event)) {
            pending.event = event;
            return;
        }
        cancelPendingTooltip();
        Hover next = new Hover(event);
        if (next.row < 0 || next.column < 0)
            return;
        pending = next;
        enterTimer.restart();
    }

    protected boolean isMouseOverComponent() {
        return mouseInsideContentListener != null && mouseInsideContentListener.isMouseInside();
    }

    private class InsideTimerAction implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            Hover target = pending;
            if (target == null)
                return;
            if (isMouseOverComponent() && target.component.isShowing() && isEnabledFor(target.component)
                    && !editorActive() && !isPopupMenuOpen() && (displayed == null || canReplaceTooltip(target))) {
                String text = target.component.getToolTipText(target.event);
                if (text != null && pending == target)
                    showTipWindow(target, text);
            }
            if (displayed == null && pending == target)
                hideTipWindow();
        }

        private boolean canReplaceTooltip(Hover target) {
            return tipPopup.isShowing() && !isMouseOverTip() && sharesNodeContent(target.component)
                    && target.isUnderPointer();
        }

        private boolean isPopupMenuOpen() {
            MenuElement[] path = MenuSelectionManager.defaultManager().getSelectedPath();
            return path.length != 0 && !(path.length == 1 && path[0] == tipPopup);
        }

		private boolean editorActive() {
			Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            return focusOwner instanceof JTextComponent && SwingUtilities.getAncestorOfClass(NodeView.class, focusOwner) != null;
		}
	}

	private class ExitTimerAction implements ActionListener {
		@Override
		public void actionPerformed(ActionEvent e) {
            if (displayed == null)
                return;
            if (!tipPopup.isShowing()) {
                hideTipWindow();
                return;
            }
            final KeyboardFocusManager currentKeyboardFocusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager();
            final Window activeWindow = currentKeyboardFocusManager.getActiveWindow();
            if(activeWindow instanceof JDialog && ((JDialog) activeWindow).isModal()
            		&& ! isCurrentMapWindowActive(activeWindow)){
                hideTipWindow();
                return;
            }

			if(isMouseOverTip() || isMouseOverComponent()){
				exitTimer.restart();
				return;
			}
            final Component focusOwner = currentKeyboardFocusManager.getFocusOwner();
			if(focusOwner != null){
				if(SwingUtilities.isDescendingFrom(focusOwner, tip)){
					exitTimer.restart();
					return;
				}
			}
			hideTipWindow();
		}

		private boolean isCurrentMapWindowActive(final Window activeWindow) {
			final JComponent mapViewComponent = Controller.getCurrentController().getMapViewManager().getMapViewComponent();
			return mapViewComponent != null && SwingUtilities.isDescendingFrom(mapViewComponent, activeWindow);
		}
    }

    private boolean isMouseOverTip() {
        return mouseInsideTooltipListener.isMouseInside();
    }

}
