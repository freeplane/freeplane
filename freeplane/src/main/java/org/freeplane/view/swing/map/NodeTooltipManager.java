package org.freeplane.view.swing.map;


import java.awt.Component;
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
import org.freeplane.view.swing.map.TooltipHover.Target;
import org.freeplane.view.swing.ui.MouseEventActor;

public class NodeTooltipManager implements IExtension{
	public static final String TOOLTIP_LOCATION_ABOVE = "above";
	public static final String TOOLTIP_LOCATION_PROPERTY = "tooltipLocation";
	private static final String TOOL_TIP_MANAGER = "toolTipManager.";
	private static final String TOOL_TIP_MANAGER_INITIAL_DELAY = "toolTipManager.initialDelay";
	private static final String RESOURCES_SHOW_NODE_TOOLTIPS = "show_node_tooltips";
	private static final String SHOW_TOOLTIPS_ON_SELECTION = "show_tooltips_on_selection";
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
    private final TooltipHover hover = new TooltipHover();
    private JPopupMenu tipPopup;
	private JToolTip tip;
	final private ComponentMouseListener componentMouseListener;
	private WeakReference<Component> focusOwnerRef;
	private Point displayedComponentLocation;
	private MouseInsideListener mouseInsideContentListener;
	private MouseInsideListener mouseInsideTooltipListener;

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
                TooltipHover hover = INSTANCE.hover;
                Target source = hover.displayed() != null ? hover.displayed() : hover.pending();
                NodeView view = source == null ? null : (NodeView) SwingUtilities.getAncestorOfClass(NodeView.class, source.component);
				if(view != null && node.equals(view.getNode()))
					return;
				INSTANCE.hideTipWindow();
				INSTANCE.showAfterSelection(node);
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


    private void showAfterSelection(NodeModel node) {
        if (MouseEventActor.INSTANCE.isActive()
                || !ResourceController.getResourceController().getBooleanProperty(SHOW_TOOLTIPS_ON_SELECTION))
            return;
        Component mapView = Controller.getCurrentController().getMapViewManager().getMapViewComponent();
        NodeView selected = mapView instanceof MapView ? ((MapView) mapView).getSelected() : null;
        if (selected != null && node.equals(selected.getNode()) && isEnabledFor(selected.getMainView()))
            showAfterDelay(selected.getMainView());
    }

    private void showAfterDelay(JComponent selectedComponent) {
        hover.select(selectedComponent);
        enterTimer.restart();
    }

    private void showTipWindow(Target target, String text) {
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
        Point origin = new Point();
        SwingUtilities.convertPointToScreen(origin, component);
        Rectangle bounds = TooltipPlacement.bounds(component, target.location, origin, popup.getPreferredSize(),
                UITools.getAvailableScreenBounds(component));
        if (!hover.show(target, bounds))
            return;
        popup.setPreferredSize(bounds.getSize());
        clearPopup();
        tip = newTip;
        tipPopup = popup;
        focusOwnerRef = new WeakReference<>(focusOwner);
        displayedComponentLocation = origin;
        JComponent content = TooltipHover.nodeContent(component);
        trackMouse(content != null ? content : component, target.event);
        mouseInsideTooltipListener = new MouseInsideListener(popup) {
            @Override
            public void mouseEntered(MouseEvent event) {
                super.mouseEntered(event);
                hover.cancel();
                enterTimer.stop();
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
        popup.show(component, bounds.x, bounds.y);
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

    public void hideTipWindow() {
        hover.dismiss();
        clearPopup();
    }

    private void clearPopup() {
        enterTimer.stop();
        exitTimer.stop();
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
            hover.leave(event.getComponent());
            if (hover.pending() == null)
                enterTimer.stop();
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
        Target previous = hover.pending();
        hover.move(event, tipPopup != null && tipPopup.isShowing(), isEnabledFor(component));
        if (hover.displayed() == null && (previous != hover.pending() || tipPopup != null)) {
            clearPopup();
            if (hover.pending() != null)
                trackMouse(component instanceof MainView ? ((MainView) component).getNodeView().getContent() : component, event);
        }
        if (previous != hover.pending()) {
            if (hover.pending() == null)
                enterTimer.stop();
            else
                enterTimer.restart();
        }
    }

    private boolean isEnabledFor(JComponent component) {
        return ResourceController.getResourceController().getBooleanProperty(RESOURCES_SHOW_NODE_TOOLTIPS)
                || Boolean.TRUE.equals(component.getClientProperty(RESOURCES_SHOW_NODE_TOOLTIPS));
    }

    private void trackMouse(JComponent content, MouseEvent event) {
        mouseInsideContentListener = new MouseInsideListener(content);
        if (event != null)
            mouseInsideContentListener.mouseEntered(event);
    }

    protected boolean isMouseOverComponent() {
        return mouseInsideContentListener != null && mouseInsideContentListener.isMouseInside();
    }

    private class InsideTimerAction implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            Target target = hover.pending();
            if (target == null)
                return;
            if (isActive(target) && target.component.isShowing() && isEnabledFor(target.component)
                    && !editorActive() && (hover.displayed() == null || tipPopup.isShowing() && !isMouseOverTip())) {
                Point pointer = target.isSelected() ? null : target.event.getPoint();
                if (hover.displayed() != null) {
                    pointer = target.event.getLocationOnScreen();
                    SwingUtilities.convertPointFromScreen(pointer, target.component);
                    if (!target.component.getVisibleRect().contains(pointer))
                        return;
                }
                String text = hover.afterDelay(isPopupMenuOpen(), pointer);
                if (text != null && hover.pending() == target)
                    showTipWindow(target, text);
            }
            if (hover.displayed() == null && hover.pending() == target)
                hideTipWindow();
        }

        private boolean isActive(Target target) {
            return target.isSelected() ? target.component.isFocusOwner() : isMouseOverComponent();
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
            if (hover.displayed() == null)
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

            Target displayed = hover.displayed();
            boolean isSelectedNodeFocused = displayed.isSelected() && displayed.component.isFocusOwner();
            if (isSelectedNodeFocused && !displayed.component.getLocationOnScreen().equals(displayedComponentLocation)) {
                hideTipWindow();
                showAfterDelay(displayed.component);
                return;
            }

			if(isSelectedNodeFocused || isMouseOverTip() || isMouseOverComponent()){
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
