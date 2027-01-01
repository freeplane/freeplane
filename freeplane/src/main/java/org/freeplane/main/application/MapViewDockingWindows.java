/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2013 Joerg Mueller, Daniel Polansky, Christian Foltin, Dimitry Polivaev
 *
 *  This file is modified by Dimitry Polivaev in 2013.
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.freeplane.main.application;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Image;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.dnd.DropTarget;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Vector;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JDesktopPane;
import javax.swing.JFrame;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

import org.apache.commons.codec.binary.Base64;
import org.freeplane.api.TextWritingDirection;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.FileOpener;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.ui.textchanger.TranslatedElementFactory;
import org.freeplane.core.util.Compat;
import org.freeplane.core.util.LogUtils;
import org.freeplane.core.util.TextUtils;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.ui.IMapViewChangeListener;
import org.freeplane.features.ui.IMapViewManager;
import org.freeplane.features.url.mindmapmode.DroppedMindMapOpener;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewController;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.overview.MapViewPane;
import org.freeplane.view.swing.ui.DefaultMapMouseListener;
import org.freeplane.view.swing.ui.MapDisplayNameResolver;

import net.infonode.docking.AbstractTabWindow;
import net.infonode.docking.DockingWindow;
import net.infonode.docking.DockingWindowAdapter;
import net.infonode.docking.FloatingWindow;
import net.infonode.docking.OperationAbortedException;
import net.infonode.docking.RootWindow;
import net.infonode.docking.SplitWindow;
import net.infonode.docking.TabWindow;
import net.infonode.docking.View;
import net.infonode.docking.WindowPopupMenuFactory;
import net.infonode.docking.properties.DockingWindowProperties;
import net.infonode.docking.properties.RootWindowProperties;
import net.infonode.docking.properties.TabWindowProperties;
import net.infonode.docking.properties.WindowTabProperties;
import net.infonode.docking.properties.WindowTabStateProperties;
import net.infonode.docking.theme.ClassicDockingTheme;
import net.infonode.docking.theme.DockingWindowsTheme;
import net.infonode.docking.theme.LookAndFeelDockingTheme;
import net.infonode.docking.util.DockingUtil;
import net.infonode.gui.DynamicUIManager;
import net.infonode.gui.DynamicUIManagerListener;
import net.infonode.gui.icon.button.CloseIcon;
import net.infonode.gui.icon.button.DockIcon;
import net.infonode.gui.icon.button.DropDownIcon;
import net.infonode.gui.icon.button.MaximizeIcon;
import net.infonode.gui.icon.button.MinimizeIcon;
import net.infonode.gui.icon.button.RestoreIcon;
import net.infonode.gui.icon.button.UndockIcon;
import net.infonode.properties.gui.util.ComponentProperties;
import net.infonode.tabbedpanel.TabAreaComponentsProperties;
import net.infonode.tabbedpanel.TabAreaProperties;
import net.infonode.tabbedpanel.TabAreaVisiblePolicy;
import net.infonode.tabbedpanel.TabDropDownListVisiblePolicy;
import net.infonode.tabbedpanel.TabLayoutPolicy;
import net.infonode.tabbedpanel.TabbedPanelProperties;
import net.infonode.tabbedpanel.titledtab.TitledTabProperties;
import net.infonode.tabbedpanel.titledtab.TitledTabSizePolicy;
import net.infonode.tabbedpanel.titledtab.TitledTabStateProperties;
import net.infonode.util.Direction;

class MapViewDockingWindows implements IMapViewChangeListener, PropertyChangeListener {

	private static final String FREEPLANE_FLOATING_WINDOW = "freeplaneFloatingWindow";

	private static final String OPENED_NOW = "openedNow_1.3.04";
	private RootWindow rootWindow = null;
	final private Vector<Component> mapViews;
	private boolean mPaneSelectionUpdate = true;
	private boolean loadingLayoutFromObjectInputStream;
	private byte[] emptyConfigurations;
	private static final String MAP_NAVIGATION_BY_RECENT_USE = "map_navigation_by_recent_use";
	private final MapViewRecency<Component> mapViewRecency = new MapViewRecency<>();
	private final MapViewSerializer viewSerializer;
	private DockingWindowsTheme theme;
	private Dimension capturedWindowSize = null;
	private final ApplicationViewController applicationViewController;

    public MapViewDockingWindows(ApplicationViewController applicationViewController) {
		this.applicationViewController = applicationViewController;
		viewSerializer = new MapViewSerializer();
		rootWindow = new RootWindow(viewSerializer);
		configureDefaultDockingWindowProperties();

		try {
	        ByteArrayOutputStream byteStream = new ByteArrayOutputStream();
			ObjectOutputStream wrapper = new ObjectOutputStream(byteStream);
			rootWindow.write(wrapper);
			wrapper.close();
			emptyConfigurations = byteStream.toByteArray();
        }
        catch (IOException e1) {
        }
		removeDesktopPaneAccelerators();
		mapViews = new Vector<Component>();
		final FileOpener fileOpener = new FileOpener("mm", new DroppedMindMapOpener());
		new DropTarget(rootWindow, fileOpener);
		rootWindow.addMouseListener(new DefaultMapMouseListener());

		final Controller controller = Controller.getCurrentController();
		controller.getMapViewManager().addMapViewChangeListener(this);

		KeyboardFocusManager.getCurrentKeyboardFocusManager().addPropertyChangeListener("focusedWindow", evt -> {
			Window newWindow = (Window) evt.getNewValue();
			if (newWindow == null)
				return;
			IMapViewManager mgr = Controller.getCurrentController().getMapViewManager();
			JComponent candidate = null;
            try {
                JComponent selected = mgr.getMapViewComponent();
                if (selected != null && SwingUtilities.isDescendingFrom(selected, newWindow))
                    candidate = selected;
                else
                    candidate = mgr.getLastSelectedMapViewContainedIn(newWindow);
            } catch (Exception ignore) { }
            if (candidate == null) {
                candidate = findAnyVisibleMapViewInWindow(newWindow);
            }
			if (newWindow instanceof RootPaneContainer) {
				JRootPane root = ((RootPaneContainer) newWindow).getRootPane();
				root.putClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY, candidate);
			}
			if (mgr instanceof MapViewController) {
				((MapViewController) mgr).updateWindowLastSelectedMapView(newWindow,
						candidate instanceof MapView ? (MapView) candidate : null);
			}
        });
		rootWindow.addListener(new DockingWindowAdapter(){

			private IconColorReplacer iconColorReplacer;

			@Override
            public void viewFocusChanged(View previouslyFocusedView, View focusedView) {
                if (focusedView != null) {
                    Component containedMapView = getContainedMapView(focusedView);

                    Window top = (Window) focusedView.getTopLevelAncestor();
                    if (top instanceof RootPaneContainer && containedMapView instanceof MapView) {
                        JRootPane root = ((RootPaneContainer) top).getRootPane();
                        root.putClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY, containedMapView);
                        IMapViewManager mgr = Controller.getCurrentController().getMapViewManager();
                        if (mgr instanceof MapViewController) {
                            ((MapViewController) mgr).updateWindowLastSelectedMapView(top, (MapView) containedMapView);
                        }
                    }
                    final Component mapViewComponent = Controller.getCurrentController().getMapViewManager()
                            .getMapViewComponent();
                    if (containedMapView != mapViewComponent)
                        viewSelectionChanged(containedMapView);
                }
            }

			@Override
            public void windowClosing(DockingWindow window) throws OperationAbortedException {
				for(Component mapViewComponent : mapViews.toArray(new Component[]{}))
					if(SwingUtilities.isDescendingFrom(mapViewComponent, window))
					if (!Controller.getCurrentController().getMapViewManager().close(mapViewComponent))
						throw new OperationAbortedException("can not close view");
            }



			@Override
            public void windowAdded(final DockingWindow addedToWindow, final DockingWindow addedWindow) {
                if(addedWindow instanceof TabWindow) {
					final DockingWindowProperties windowProperties = addedWindow.getWindowProperties();
					windowProperties.setDockEnabled(false);
					windowProperties.setUndockEnabled(false);
					if(UITools.getCurrentFrame().isResizable())
						setTabAreaVisiblePolicy((TabWindow) addedWindow);
					else
						setTabAreaPolicy((TabWindow) addedWindow, TabAreaVisiblePolicy.NEVER);
                }
                else if(addedWindow instanceof FloatingWindow) {
                    final Container topLevelAncestor = addedWindow.getTopLevelAncestor();
                    if(topLevelAncestor instanceof JFrame){
						if(iconColorReplacer == null)
							iconColorReplacer = new IconColorReplacer((UITools.getFrame()).getIconImages());
						final List<Image> iconImages = iconColorReplacer.getNextIconImages();
						final JFrame frame = (JFrame)topLevelAncestor;
						frame.getRootPane().putClientProperty(FREEPLANE_FLOATING_WINDOW, addedWindow);
						frame.setIconImages(iconImages);

						applicationViewController.createAuxillaryPaneForFloatingWindow((Window) topLevelAncestor, addedWindow);

						applyCapturedSize(topLevelAncestor);

						Compat.registerFullScreenListener(frame);

                        addedWindow.addListener(new DockingWindowAdapter() {
                            @Override
                            public void viewFocusChanged(View previouslyFocusedView, View focusedView) {
                                if (focusedView != null) {
                                    Component containedMapView = getContainedMapView(focusedView);
                                    Window top = (Window) focusedView.getTopLevelAncestor();
                                    if (top instanceof RootPaneContainer && containedMapView instanceof MapView) {
                                        JRootPane root = ((RootPaneContainer) top).getRootPane();
                                        root.putClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY, containedMapView);
                                        IMapViewManager mgr = Controller.getCurrentController().getMapViewManager();
                                        if (mgr instanceof MapViewController) {
                                            ((MapViewController) mgr)
                                                    .updateWindowLastSelectedMapView(top, (MapView) containedMapView);
                                        }
                                    }
                                }
                            }

                            @Override
                            public void windowRemoved(DockingWindow removedFromWindow, DockingWindow removedWindow) {
                                if (removedWindow instanceof View && ((View)removedWindow).getComponent() instanceof MapViewPane) {
                                    Component contained = getContainedMapView((View) removedWindow);
                                    Window sourceTop = (Window) removedFromWindow.getTopLevelAncestor();
                                    if (sourceTop instanceof RootPaneContainer) {
                                        JRootPane root = ((RootPaneContainer) sourceTop).getRootPane();
                                        Object value = root.getClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY);
                                        if (value == contained) {
                                            root.putClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY, null);
                                            IMapViewManager mgr = Controller.getCurrentController().getMapViewManager();
                                            if (mgr instanceof MapViewController) {
                                                ((MapViewController) mgr)
                                                        .updateWindowLastSelectedMapView((Window) removedFromWindow.getTopLevelAncestor(), null);
                                            }
                                        }
                                    }
                                }
                            }
                        });
                    }
                }
                else
                	if (addedWindow instanceof View && ((View)addedWindow).getComponent() instanceof MapViewPane) {
                		Component contained = getContainedMapView((View) addedWindow);
                		Window sourceTop = (Window) addedToWindow.getTopLevelAncestor();
                		IMapViewManager mgr = Controller.getCurrentController().getMapViewManager();
                		if (sourceTop instanceof RootPaneContainer && mgr.getMapViewComponent() == contained) {
                			JRootPane root = ((RootPaneContainer) sourceTop).getRootPane();
                			Object value = root.getClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY);
                			if (value != contained) {
                				root.putClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY, contained);
                				if (mgr instanceof MapViewController) {
                					((MapViewController) mgr).updateWindowLastSelectedMapView(sourceTop, (JComponent) contained);
                				}
                			}
                		}
                	}

                setTabPolicies(addedWindow);
            }

			private void setTabPolicies(final DockingWindow window) {
				if(window instanceof TabWindow){
					TabbedPanelProperties tabbedPanelProperties = ((TabWindow)window).getTabWindowProperties().getTabbedPanelProperties();
					if(! tabbedPanelProperties.getTabLayoutPolicy().equals(TabLayoutPolicy.COMPRESSION))
						tabbedPanelProperties.setTabLayoutPolicy(TabLayoutPolicy.COMPRESSION);
					if(! tabbedPanelProperties.getTabDropDownListVisiblePolicy().equals(TabDropDownListVisiblePolicy.MORE_THAN_ONE_TAB))
						tabbedPanelProperties.setTabDropDownListVisiblePolicy(TabDropDownListVisiblePolicy.MORE_THAN_ONE_TAB);
				}
				for(int i = 0; i < window.getChildWindowCount(); i++){
					setTabPolicies(window.getChildWindow(i));
				}
			}



			@Override
            public void windowRemoved(DockingWindow removedFromWindow, DockingWindow removedWindow) {

                if (!(removedWindow instanceof View) && removedWindow.getWindowParent() == null
                        && removedWindow.getChildWindowCount() == 0)
                    CustomTabTitleProvider.CUSTOMIZED_TAB_NAME_PROPERTY.set(removedWindow.getWindowProperties().getMap(), null);

				captureCenterComponentSize(removedFromWindow);

				if(removedWindow instanceof TabWindow) {
                    if (removedFromWindow == rootWindow) {
                    	final TabAreaProperties tabAreaProperties = ((TabWindow)removedWindow).getTabWindowProperties().getTabbedPanelProperties().getTabAreaProperties();
                        tabAreaProperties.setTabAreaVisiblePolicy(TabAreaVisiblePolicy.ALWAYS);
                    }
                }
                else if(removedWindow instanceof FloatingWindow) {
                    final Container topLevelAncestor = removedFromWindow.getTopLevelAncestor();
                    if(topLevelAncestor instanceof Window) {
                        applicationViewController.removeAuxillaryPaneForFloatingWindow((Window) topLevelAncestor);

                        if (topLevelAncestor instanceof RootPaneContainer) {
                            JRootPane root = ((RootPaneContainer) topLevelAncestor).getRootPane();
                            Object old = root.getClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY);
                            if (old != null) {
                                root.putClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY, null);
                                IMapViewManager mgr = Controller.getCurrentController().getMapViewManager();
                                if (mgr instanceof MapViewController) {
                                    ((MapViewController) mgr).updateWindowLastSelectedMapView((Window) topLevelAncestor, null);
                                }
                            }
                        }
                    }
                }
                else if (removedWindow instanceof View && ((View)removedWindow).getComponent() instanceof MapViewPane) {
                    Component contained = getContainedMapView((View) removedWindow);
                    Window sourceTop = (Window) removedFromWindow.getTopLevelAncestor();
                    if (sourceTop instanceof RootPaneContainer) {
                        JRootPane root = ((RootPaneContainer) sourceTop).getRootPane();
                        Object value = root.getClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY);
                        if (value == contained) {

                            IMapViewManager mgr = Controller.getCurrentController().getMapViewManager();
                            JComponent replacement = findAnyVisibleMapViewInWindow(sourceTop);
                            root.putClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY, replacement);
                            if (mgr instanceof MapViewController) {
                                ((MapViewController) mgr).updateWindowLastSelectedMapView(sourceTop,
                                        replacement instanceof MapView ? (MapView) replacement : null);
                            }
                        }
                    }
                }
            }
		});

		addTabsPopupMenu(rootWindow);

	}

	private void captureCenterComponentSize(DockingWindow removedFromWindow) {
		Container topLevelAncestor = removedFromWindow.getTopLevelAncestor();
		if (topLevelAncestor instanceof RootPaneContainer) {
			JRootPane rootPane = ((RootPaneContainer) topLevelAncestor).getRootPane();
			capturedWindowSize = rootPane.getSize();
		}
	}

	private void applyCapturedSize(Container topLevelAncestor) {
		if (capturedWindowSize != null && topLevelAncestor instanceof RootPaneContainer) {

			((RootPaneContainer) topLevelAncestor).getRootPane().setPreferredSize(capturedWindowSize);
			((Window) topLevelAncestor).pack();
			((RootPaneContainer) topLevelAncestor).getRootPane().setPreferredSize(null);


			capturedWindowSize = null;
		}
	}

	private void addTabsPopupMenu(DockingWindow dockingWindow){
		dockingWindow.setPopupMenuFactory(new WindowPopupMenuFactory() {
			public JPopupMenu createPopupMenu(DockingWindow window) {
				if( window.getWindowParent() instanceof RootWindow || window.getWindowParent() instanceof SplitWindow) {
				   return null;
				}
				JPopupMenu menu = new JPopupMenu(window.getTitle());
                JMenuItem closeItem = TranslatedElementFactory.createMenuItem("close_map");
                closeItem.setIcon(new CloseIcon(tabIconSize()));
                closeItem.addActionListener(e -> {
                    Controller.getCurrentController().getMapViewManager().close(getContainedMapView(window));
                });
                menu.add(closeItem);
                JMenuItem renameItem = new JMenuItem(TextUtils.getText("TabPopUpMenu.rename.text","Rename"));
				renameItem.setToolTipText(TextUtils.getText("TabPopUpMenu.rename.persistent.tooltip",
                        "Empty input restores the automatic title. Names are saved with the tab's layout. Removing a group discards its name."));
                renameItem.addActionListener(e -> {
                    Component contained = getContainedMapView(window);
                    String storedName = CustomTabTitleProvider.getCustomizedTabName(window);
                    String initialName = storedName != null ? storedName : contained.getName();
                    String input = JOptionPane.showInputDialog(
                            TextUtils.getText("TabPopUpMenu.rename.inputDialog", "Input new tab name:"), initialName);
                    if (input == null)
                        return;
                    String name = input.isEmpty() ? null : input;
                    if (Objects.equals(storedName, name))
                        return;
                    CustomTabTitleProvider.CUSTOMIZED_TAB_NAME_PROPERTY.set(window.getWindowProperties().getMap(), name);
                    // Replacing the provider invalidates InfoNode's cached title for the changed property.
                    window.getWindowProperties().setTitleProvider(new CustomTabTitleProvider());
                    if (contained instanceof MapView)
                        ((MapView) contained).refreshTitle();
                });
				menu.add(renameItem);
				return menu;
			}
		});
	}

	private void configureDefaultDockingWindowProperties() {

		RootWindowProperties rootWindowProperties = rootWindow.getRootWindowProperties();
		String lf = UIManager.getLookAndFeel().getID();
		if(lf.endsWith("Aqua")) {
			theme = createClassicTheme();
		} else {
			theme = new LookAndFeelDockingTheme();
		}
		DynamicUIManager.getInstance().addListener(new DynamicUIManagerListener() {

			@Override
			public void propertiesChanging() {
			}

			@Override
			public void propertiesChanged() {
			}

			@Override
			public void lookAndFeelChanging() {
				DockingWindowsTheme newTheme;
				boolean existingDockingThemeMatchesLookAndFeel = lf.endsWith("Aqua") != (theme instanceof LookAndFeelDockingTheme);
				if(existingDockingThemeMatchesLookAndFeel)
					return;
				if(theme instanceof LookAndFeelDockingTheme) {
					((LookAndFeelDockingTheme)theme).dispose();
					newTheme = createClassicTheme();
				} else {
					newTheme = new LookAndFeelDockingTheme();
				}
				rootWindowProperties.replaceSuperObject(theme.getRootWindowProperties(), newTheme.getRootWindowProperties());
				theme = newTheme;
			}

			@Override
			public void lookAndFeelChanged() {
			}
		});
		rootWindowProperties.addSuperObject(theme.getRootWindowProperties());

		RootWindowProperties overwrittenProperties = new RootWindowProperties();

		overwrittenProperties.getWindowAreaProperties().setInsets(new Insets(0, 0, 0, 0)).setBorder(BorderFactory.createEmptyBorder());

		overwrittenProperties.getFloatingWindowProperties().setUseFrame(true);

		TabWindowProperties tabWindowProperties = overwrittenProperties.getTabWindowProperties();
		TabbedPanelProperties tabbedPanelProperties = tabWindowProperties.getTabbedPanelProperties();
		tabbedPanelProperties.getContentPanelProperties()
		    .getComponentProperties().setInsets(new Insets(0, 0, 0, 0)).setBorder(BorderFactory.createEmptyBorder());

		int buttonSize = tabIconSize();
		tabWindowProperties.getMaximizeButtonProperties().setIcon(new MaximizeIcon(buttonSize));
		tabWindowProperties.getMinimizeButtonProperties().setIcon(new MinimizeIcon(buttonSize));
		tabWindowProperties.getCloseButtonProperties().setIcon(new CloseIcon(buttonSize));
		tabWindowProperties.getRestoreButtonProperties().setIcon(new RestoreIcon(buttonSize));
        tabWindowProperties.getDockButtonProperties().setIcon(new DockIcon(buttonSize));
        tabWindowProperties.getUndockButtonProperties().setIcon(new UndockIcon(buttonSize));

		tabbedPanelProperties.setTabLayoutPolicy(TabLayoutPolicy.COMPRESSION);
		tabbedPanelProperties.setTabDropDownListVisiblePolicy(TabDropDownListVisiblePolicy.MORE_THAN_ONE_TAB);
		tabbedPanelProperties.setShadowEnabled(false);
        tabbedPanelProperties.getButtonProperties().getTabDropDownListButtonProperties().setIcon(new DropDownIcon(buttonSize, Direction.DOWN));

		Font tabFont = UITools.getUIFont();
		WindowTabProperties tabProperties = tabWindowProperties.getTabProperties();
        TitledTabProperties titledTabProperties = tabProperties.getTitledTabProperties();
		titledTabProperties.setSizePolicy(TitledTabSizePolicy.INDIVIDUAL_SIZE);
		ComponentProperties highlightedProperties = titledTabProperties.getHighlightedProperties().getComponentProperties();
		highlightedProperties.setFont(tabFont);
		ComponentProperties normalProperties = titledTabProperties.getNormalProperties().getComponentProperties();
		normalProperties.setFont(tabFont);
		rootWindowProperties.addSuperObject(overwrittenProperties);
        rootWindowProperties.getDockingWindowProperties().setTitleProvider(new CustomTabTitleProvider());

        WindowTabStateProperties normalButtonProperties = tabProperties.getNormalButtonProperties();
        normalButtonProperties.getDockButtonProperties().setIcon(new DockIcon(buttonSize));
        normalButtonProperties.getUndockButtonProperties().setIcon(new UndockIcon(buttonSize));
        normalButtonProperties.getCloseButtonProperties().setIcon(new CloseIcon(buttonSize));
        normalButtonProperties.getMinimizeButtonProperties().setIcon(new MinimizeIcon(buttonSize));
        normalButtonProperties.getRestoreButtonProperties().setIcon(new RestoreIcon(buttonSize));
	}

    private static int tabIconSize() {
        return UITools.getUIFontSize(0.8);
    }

    private JComponent findAnyVisibleMapViewInWindow(Window window) {
        for (Component c : mapViews.toArray(new Component[0])) {
            if (c instanceof MapView && c.isShowing() && SwingUtilities.isDescendingFrom(c, window)) {
                return (JComponent) c;
            }
        }
        return null;
    }

    private void removeDesktopPaneAccelerators() {
		 final InputMap map = new InputMap();
		 rootWindow.setInputMap(JDesktopPane.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT, map);
	}


    private DockingWindow getLastFocusedChildWindow(DockingWindow parentWindow) {
        DockingWindow lastFocusedChildWindow = parentWindow.getLastFocusedChildWindow();
        if(lastFocusedChildWindow == null)
            return parentWindow;
        else
            return getLastFocusedChildWindow(lastFocusedChildWindow);
    }



	@Override
	public void afterViewChange(final Component pOldMap, final Component pNewMap) {
		if (pNewMap == null) {
			return;
		}
		mapViewRecency.activate(pNewMap);
		if(loadingLayoutFromObjectInputStream) {
            if(mapViews.contains(pNewMap))
                return;
        } else {
			for (int i = 0; i < mapViews.size(); ++i) {
				if (mapViews.get(i) == pNewMap) {
					View dockedView = getContainingDockedWindow(pNewMap);
					Frame window = JOptionPane.getFrameForComponent(dockedView);
					int frameState = window.getExtendedState();
					if((frameState & Frame.ICONIFIED) != 0)
						window.setExtendedState(frameState & ~Frame.ICONIFIED);
					if(dockedView.isMinimized())
						dockedView.restore();
					else
						dockedView.restoreFocus();
					focusMapViewLater((MapView) pNewMap, () -> {/**/});
					return;
				}
			}
	        addDockedWindow(pOldMap, pNewMap);
		}
		mapViews.add(pNewMap);
        pNewMap.addPropertyChangeListener(MapView.TITLE_REFRESH_PROPERTY, this);
        if (!loadingLayoutFromObjectInputStream) {
            updateTitle(pNewMap);
        }
	}


	static private View getContainingDockedWindow(final Component pNewMap) {
	    return (View) SwingUtilities.getAncestorOfClass(View.class, pNewMap);
    }

	private void addDockedView(View oldSelected, View newView) {
		DockingWindow lastFocusedChildWindow = oldSelected != null ? oldSelected : getLastFocusedChildWindow(rootWindow);
	    if(lastFocusedChildWindow == null) {
	        DockingUtil.addWindow(newView, rootWindow);
       }
       else{
			Container parent = SwingUtilities.getAncestorOfClass(DockingWindow.class, lastFocusedChildWindow);
			if(parent instanceof TabWindow) {
				final TabWindow tabWindow = (TabWindow)parent;
				tabWindow.addTab(newView, tabWindow.getChildWindowIndex(lastFocusedChildWindow) + 1);
			} else
			    DockingUtil.addWindow(newView, lastFocusedChildWindow.getRootWindow());
       }
	}

	static private Component getContainedMapView(DockingWindow window) {
	    if (window == null)
	        return null;
	    else if (window instanceof View) {
	        return getContainedMapView((View) window);
	    }
	    else {
			return window;
		}
	}

	static Component getContainedMapView(View dockedWindow) {
	    Component pane = dockedWindow.getComponent();
	    if(pane instanceof MapViewPane) {
	    	JScrollPane scrollPane = ((MapViewPane) pane).getMapViewScrollPane();
	    	Component view = scrollPane.getViewport().getView();
	    	return view;
	    }
	    else
	    	return null;
    }

	private void addDockedWindow(final Component pOldMap, final Component pNewMap) {
	    final View viewFrame = viewSerializer.newDockedView(pNewMap, createTitle(pNewMap));
		addDockedView(pOldMap != null ? getContainingDockedWindow(pOldMap) : null, viewFrame);
        updateTabTooltip(pNewMap);
    }

    private void updateTabTooltip(final Component pNewMap) {
        File file = ((MapView)pNewMap).getMap().getFile();
        TitledTabStateProperties tabProperties = getContainingDockedWindow(pNewMap)
                .getWindowProperties().getTabProperties().getTitledTabProperties().getNormalProperties();
        String tooltip = file != null ? TextWritingDirection.LEFT_TO_RIGHT.isolatePathSeparators(file.getAbsolutePath()) : null;
        if (!Objects.equals(tabProperties.getToolTipText(), tooltip))
            tabProperties.setToolTipText(tooltip);
    }

    @Override
    public void afterViewClose(final Component pOldMapView) {
        mapViewRecency.remove(pOldMapView);
        pOldMapView.removePropertyChangeListener(MapView.TITLE_REFRESH_PROPERTY, this);
        ((MapView) pOldMapView).setCustomizedTabNameSupplier(null);
        for (int i = 0; i < mapViews.size(); ++i) {
            if (mapViews.get(i) == pOldMapView) {
                mPaneSelectionUpdate = false;
                getContainingDockedWindow(pOldMapView).close();
                mapViews.remove(i);
                mPaneSelectionUpdate = true;
                rootWindow.repaint();

                Window w = SwingUtilities.getWindowAncestor(pOldMapView);
                if (w instanceof RootPaneContainer) {
                    Object value = ((RootPaneContainer) w).getRootPane()
                            .getClientProperty(IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY);
                    if (value == pOldMapView) {
                        ((RootPaneContainer) w).getRootPane().putClientProperty(
                                IMapViewManager.LAST_SELECTED_MAP_VIEW_PROPERTY, null);
                    }
                }
                return;
            }
        }
    }
	private void viewSelectionChanged(final Component mapView) {
		if (!mPaneSelectionUpdate ||
				! SwingUtilities.isDescendingFrom(mapView, applicationViewController.getMenuComponent())
				&& ! FrameComponentMover.selectedMapFollowsActiveWindow()) {
			return;
		}
		Controller controller = Controller.getCurrentController();
		if (mapView != controller.getMapViewManager().getMapViewComponent()) {
			controller.getMapViewManager().changeToMapView(mapView);
		}
	}

	public RootWindow getRootWindow() {
	    return rootWindow;
    }

	public void saveLayout(){
		ByteArrayOutputStream byteStream = new ByteArrayOutputStream();
		try {
	        ObjectOutputStream objectStream = new ObjectOutputStream(byteStream);
			rootWindow.write(objectStream);
			objectStream.close();
			String encodedBytes = Base64.encodeBase64String(byteStream.toByteArray());
			ResourceController.getResourceController().setProperty(OPENED_NOW, encodedBytes);
        }
        catch (IOException e) {
	        e.printStackTrace();
        }
	}

    public void loadLayout() {
        String encodedBytes = ResourceController.getResourceController().getProperty(OPENED_NOW, null);
        if (encodedBytes != null)
            loadLayout(Base64.decodeBase64(encodedBytes), LogUtils::severe);
    }

    void loadLayout(byte[] bytes, Consumer<Exception> onFailure) {
        ByteArrayInputStream byteStream = new ByteArrayInputStream(bytes);
        loadingLayoutFromObjectInputStream = true;
        try {
            boolean layoutReadFailed = false;
            List<View> restoredViews;
            try (ObjectInputStream in = new ObjectInputStream(byteStream)) {
                rootWindow.read(in);
            }
            catch (Exception e) {
                onFailure.accept(e);
                layoutReadFailed = true;
            }
            finally {
                restoredViews = viewSerializer.takeRestoredViews();
            }
            if (layoutReadFailed)
                restoreMapViews(restoredViews);
        }
        finally {
            try {
                viewSerializer.removeDummyViews();
                rootWindow.getRootWindowProperties().getDockingWindowProperties()
                        .setTitleProvider(new CustomTabTitleProvider());
                installTitleProviders(rootWindow);
            }
            finally {
                loadingLayoutFromObjectInputStream = false;
            }
        }
        rootWindow.getWindowBar(Direction.DOWN).setEnabled(false);
        for (Component mapView : mapViews)
            ((MapView) mapView).refreshTitle();
    }

    void showAtPlaceholder(File file) {
        final View placeholder = viewSerializer.takePlaceholder(file);
        if (placeholder == null)
            return;
        final DockingWindow parent = placeholder.getWindowParent();
        final View view = viewShowingMapFile(file);
        if (view != null && parent instanceof TabWindow)
            ((TabWindow) parent).addTab(view, parent.getChildWindowIndex(placeholder));
        placeholder.close();
    }

    void closePlaceholders() {
        viewSerializer.closePlaceholders();
    }

    private View viewShowingMapFile(File file) {
        for (Component mapView : mapViews) {
            if (file.equals(((MapView) mapView).getMap().getFile()))
                return getContainingDockedWindow(mapView);
        }
        return null;
    }

    List<URL> takeNotRestoredMapUrls() {
        return viewSerializer.takeNotRestoredMapUrls();
    }

    private void restoreMapViews(List<View> restoredViews) {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(emptyConfigurations))) {
            rootWindow.read(in);
        }
        catch (IOException e) {
            LogUtils.severe("Could not reset the map docking layout", e);
            return;
        }

        if (!restoredViews.isEmpty()) {
            TabWindow tabs = new TabWindow(restoredViews.toArray(new DockingWindow[0]));
            rootWindow.setWindow(tabs);
            Controller.getCurrentController().getMapViewManager()
                    .changeToMapView(getContainedMapView(tabs.getSelectedWindow()));
        }
    }

    private void installTitleProviders(DockingWindow window) {
        window.getWindowProperties().setTitleProvider(new CustomTabTitleProvider());
        for (int i = 0; i < window.getChildWindowCount(); i++)
            installTitleProviders(window.getChildWindow(i));
    }

	public void focusMapViewLater(final MapView mapView, Runnable onFocus) {
		Timer timer = new Timer(40, new ActionListener() {
			int retryCount = 5;
		    @Override
			public void actionPerformed(final ActionEvent event) {
		    	final Timer eventTimer = (Timer)event.getSource();
		    	focusMapLater(mapView, eventTimer);
		    }
			private void focusMapLater(final MapView mapView, final Timer eventTimer) {
	            if(mapView.isShowing() && Controller.getCurrentController().getMapViewManager().getMapViewComponent() == mapView){
		    		final NodeView selected = mapView.getSelected();
		    		if(selected != null){
		    			final Frame frame = JOptionPane.getFrameForComponent(mapView);
						if (frame.isFocused())
		    				selected.requestFocusInWindow();
						else
							frame.addWindowFocusListener(new WindowAdapter() {
								@Override
                                public void windowGainedFocus(WindowEvent e) {
									frame.removeWindowFocusListener(this);
									selected.requestFocusInWindow();
									retryCount = 2;
									eventTimer.start();
                                }
							});
		    		}
		    	}
				if(retryCount > 1){
					retryCount--;
					eventTimer.start();
				}
				else
					onFocus.run();
            }
		  });
		timer.setRepeats(false);
		timer.start();
	}

    @Override
    public void propertyChange(PropertyChangeEvent event) {
        if (!loadingLayoutFromObjectInputStream && MapView.TITLE_REFRESH_PROPERTY.equals(event.getPropertyName()))
            updateTitle((Component) event.getSource());
    }

    private void updateTitle(Component mapViewComponent) {
		View containingDockedWindow = getContainingDockedWindow(mapViewComponent);
		if(containingDockedWindow != null) {
			String title = createTitle(mapViewComponent);
            if (!Objects.equals(containingDockedWindow.getViewProperties().getTitle(), title))
			    containingDockedWindow.getViewProperties().setTitle(title);
			updateTabTooltip(mapViewComponent);
		}
    }

	private String createTitle(Component mapViewComponent) {
        return MapDisplayNameResolver.resolveLabel((MapView) mapViewComponent);
	}

	void installMapViewCycleEnd() {
		KeyboardFocusManager.getCurrentKeyboardFocusManager()
		    .addKeyEventDispatcher(new MapViewCycleEndListener(mapViewRecency::endCycle));
	}

	private boolean cycleMostRecentlyUsedMapView(int direction) {
		if (!ResourceController.getResourceController().getBooleanProperty(MAP_NAVIGATION_BY_RECENT_USE))
			return false;
		final Component target = mapViewRecency.cycle(direction);
		if (target == null)
			return false;
		Controller.getCurrentController().getMapViewManager().changeToMapView(target);
		return true;
	}

	public void selectNextMapView() {
		if (!cycleMostRecentlyUsedMapView(1))
			selectMap(1);
	}

	public void selectPreviousMapView() {
		if (!cycleMostRecentlyUsedMapView(-1))
			selectMap(-1);
	}

	private void selectMap(final int tabIndexChange) {
		final Controller controller = Controller.getCurrentController();
		MapView mapView = (MapView)controller.getMapViewManager().getMapViewComponent();
		if(mapView != null){
			AbstractTabWindow tabWindow = (AbstractTabWindow) SwingUtilities.getAncestorOfClass(AbstractTabWindow.class, mapView);
			if(tabWindow != null){
				final DockingWindow selectedWindow = tabWindow.getSelectedWindow();
				final int childWindowIndex = tabWindow.getChildWindowIndex(selectedWindow);
				final int childWindowCount = tabWindow.getChildWindowCount();
				final int nextWindowIndex = (childWindowIndex + childWindowCount + tabIndexChange) % childWindowCount;
				final View nextWindow = (View) tabWindow.getChildWindow(nextWindowIndex);
				final Component nextMapView = getContainedMapView(nextWindow);
				Controller.getCurrentController().getMapViewManager().changeToMapView(nextMapView);
			}
		}
	}

	private void setTabAreaVisiblePolicy(final TabWindow window) {
		setTabAreaPolicy(window,
				window.getWindowParent() == rootWindow ?
						TabAreaVisiblePolicy.MORE_THAN_ONE_TAB :
							TabAreaVisiblePolicy.ALWAYS);
	}

	private void setTabAreaPolicy(TabWindow window, TabAreaVisiblePolicy tabAreaVisiblePolicy) {
		final TabAreaProperties tabAreaProperties = window.getTabWindowProperties().getTabbedPanelProperties().getTabAreaProperties();
		tabAreaProperties.setTabAreaVisiblePolicy(tabAreaVisiblePolicy);
	}

	public void setTabAreaVisiblePolicy(JFrame frame, boolean visible){
		DockingWindow window = (DockingWindow) (JOptionPane.getFrameForComponent(rootWindow) == frame ? rootWindow
				: frame.getRootPane().getClientProperty(FREEPLANE_FLOATING_WINDOW));
		if(visible)
			setTabAreaVisiblePolicies(window);
		else
			setTabAreaInvisiblePolicies(window);
	}

	private void setTabAreaVisiblePolicies(DockingWindow parentWindow) {
		for(int i = 0; i < parentWindow.getChildWindowCount(); i++){
			final DockingWindow window = parentWindow.getChildWindow(i);
			if(window instanceof TabWindow)
				setTabAreaVisiblePolicy((TabWindow) window);
			if (!(window instanceof FloatingWindow))
				setTabAreaVisiblePolicies(window);
		}
	}

	private void setTabAreaInvisiblePolicies(DockingWindow parentWindow) {
		for(int i = 0; i < parentWindow.getChildWindowCount(); i++){
			final DockingWindow window = parentWindow.getChildWindow(i);
			if(window instanceof TabWindow)
				setTabAreaPolicy((TabWindow) window, TabAreaVisiblePolicy.NEVER);
			if (!(window instanceof FloatingWindow))
				setTabAreaInvisiblePolicies(window);
		}
	}

	public List<? extends Component> getMapViewVector() {
		final ArrayList<Component> orderedMapViews = new ArrayList<Component>(mapViews.size());
		addMapViews(orderedMapViews, rootWindow);
		return orderedMapViews;
	}


	void visitAllFloatingWindows(Consumer<FloatingWindow> visitor) {
		visitAllFloatingWindowsRecursive(rootWindow, visitor);
	}

	private void visitAllFloatingWindowsRecursive(DockingWindow window, Consumer<FloatingWindow> visitor) {
		if (window instanceof FloatingWindow) {
			visitor.accept((FloatingWindow) window);
		}
		for (int i = 0; i < window.getChildWindowCount(); i++) {
			visitAllFloatingWindowsRecursive(window.getChildWindow(i), visitor);
		}
	}

	private void addMapViews(ArrayList<Component> orderedMapViews, DockingWindow window) {
		if(window instanceof View) {
			final Component mapView = getContainedMapView((View) window);
			if(mapView != null)
				orderedMapViews.add(mapView);
		}
		else
			for (int windowIndex = 0; windowIndex < window.getChildWindowCount(); windowIndex++)
				addMapViews(orderedMapViews, window.getChildWindow(windowIndex));
	}

	private ClassicDockingTheme createClassicTheme() {
		ClassicDockingTheme classicDockingTheme = new ClassicDockingTheme();
		RootWindowProperties rootWindowProperties = classicDockingTheme.getRootWindowProperties();
		final ComponentProperties windowAreaProperties = rootWindowProperties.getWindowAreaProperties();
		TabbedPanelProperties tabbedPanelProperties = rootWindowProperties.getTabWindowProperties().getTabbedPanelProperties();
		windowAreaProperties.setBackgroundColor(null);
		windowAreaProperties.setForegroundColor(null);
		TabAreaComponentsProperties tabAreaComponentsProperties = tabbedPanelProperties.getTabAreaComponentsProperties();
		tabAreaComponentsProperties.getComponentProperties().setBackgroundColor(null);
		tabAreaComponentsProperties.getComponentProperties().setForegroundColor(null);
		return classicDockingTheme;
	}

	public void selectMapNextView(JComponent current) {
	    selectMapViewRelative(current,  1);
	}

	public void selectMapPreviousView(JComponent current) {
	    selectMapViewRelative(current, -1);
	}

	private void selectMapViewRelative(JComponent current, int step) {
	    if (!(current instanceof MapView)) return;
	    int currentIndex = mapViews.indexOf(current);
	    if (currentIndex < 0) return;
	    MapModel map = ((MapView) current).getMap();
	    int n = mapViews.size();
	    int idx = Math.floorMod(currentIndex + step, n);
	    while (idx != currentIndex) {
	        Component c = mapViews.get(idx);
	        if (c instanceof MapView && ((MapView) c).getMap() == map) {
	            Controller.getCurrentController()
	                      .getMapViewManager()
	                      .changeToMapView(c);
	            return;
	        }
	        idx = Math.floorMod(idx + step, n);
	    }
	}
}
