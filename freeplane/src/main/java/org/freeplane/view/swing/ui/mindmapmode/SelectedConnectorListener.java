package org.freeplane.view.swing.ui.mindmapmode;

import java.awt.AWTEvent;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.lang.ref.WeakReference;

import javax.swing.SwingUtilities;

import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.util.Compat;
import org.freeplane.features.link.ConnectorModel;
import org.freeplane.features.link.LinkController;
import org.freeplane.features.link.mindmapmode.MLinkController;
import org.freeplane.features.map.mindmapmode.DeleteAction;
import org.freeplane.features.mode.Controller;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.link.ConnectorView;

class SelectedConnectorListener implements KeyEventDispatcher, AWTEventListener {
	private static SelectedConnectorListener installed;
	private WeakReference<MapView> mapView;
	private Runnable cancelConnectorDrag;
	private int heldDeleteKey = KeyEvent.VK_UNDEFINED;

	static void install(MapView mapView, Runnable cancelConnectorDrag) {
		if (installed == null) {
			installed = new SelectedConnectorListener();
			KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(installed);
			Toolkit.getDefaultToolkit().addAWTEventListener(installed, AWTEvent.MOUSE_EVENT_MASK);
		}
		installed.mapView = new WeakReference<>(mapView);
		installed.cancelConnectorDrag = cancelConnectorDrag;
	}

	private static void uninstall() {
		if (installed != null) {
			KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(installed);
			Toolkit.getDefaultToolkit().removeAWTEventListener(installed);
		}
		installed = null;
	}

	private SelectedConnectorListener() {
	}

	@Override
	public boolean dispatchKeyEvent(KeyEvent e) {
		if (consumesHeldDelete(e))
			return true;
		final MapView map = selectingMap();
		if (map == null || e.getID() != KeyEvent.KEY_PRESSED || !isInWindowOf(map, e))
			return false;
		final int keyCode = e.getKeyCode();
		final int selectionKey = keyCode == KeyEvent.VK_BACK_SPACE && Compat.isMacOsX() ? KeyEvent.VK_DELETE : keyCode;
		switch (SelectedConnectorKey.of(selectionKey, e.getModifiersEx())) {
		case DESELECT:
			deselect(map);
			e.consume();
			return true;
		case REMOVE:
			if (ResourceController.getResourceController().getAcceleratorManager().getAccelerator(DeleteAction.NAME) == null) {
				deselect(map);
				return false;
			}
			final ConnectorModel connector = ConnectorView.selectedConnector(map);
			heldDeleteKey = keyCode;
			cancelConnectorDrag.run();
			deselect(map);
			linkController().removeArrowLink(connector);
			e.consume();
			return true;
		case DESELECT_AND_PASS:
			deselect(map);
			return false;
		default:
			return false;
		}
	}

	private boolean consumesHeldDelete(KeyEvent e) {
		if (heldDeleteKey == KeyEvent.VK_UNDEFINED)
			return false;
		if (e.getID() == KeyEvent.KEY_TYPED ? e.getKeyChar() != heldDeleteKey : e.getKeyCode() != heldDeleteKey)
			return false;
		if (e.getID() == KeyEvent.KEY_RELEASED) {
			heldDeleteKey = KeyEvent.VK_UNDEFINED;
			selectingMap();
		}
		e.consume();
		return true;
	}

	@Override
	public void eventDispatched(AWTEvent event) {
		if (event.getID() != MouseEvent.MOUSE_PRESSED)
			return;
		final MapView map = selectingMap();
		if (map != null && event.getSource() != map)
			deselect(map);
	}

	private MapView selectingMap() {
		final MapView map = mapView == null ? null : mapView.get();
		if (map != null && ConnectorView.selectedConnector(map) != null)
			return map;
		mapView = null;
		cancelConnectorDrag = null;
		if (heldDeleteKey == KeyEvent.VK_UNDEFINED)
			uninstall();
		return null;
	}

	private boolean isInWindowOf(MapView map, KeyEvent e) {
		final Window window = SwingUtilities.getWindowAncestor(map);
		return window != null && window == SwingUtilities.getWindowAncestor(e.getComponent());
	}

	private void deselect(MapView map) {
		ConnectorView.disableControlPoints(map);
		selectingMap();
	}

	private MLinkController linkController() {
		return (MLinkController) LinkController.getController(Controller.getCurrentController().getModeController());
	}
}
