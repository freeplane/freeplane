/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2013 Dimitry
 *
 *  This file author is Dimitry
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
import java.io.File;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JPanel;

import org.freeplane.core.util.Compat;
import org.freeplane.core.util.LogUtils;
import org.freeplane.features.map.DocuMapAttribute;
import org.freeplane.features.map.MapController;
import org.freeplane.features.mode.Controller;
import org.freeplane.features.mode.ModeController;
import org.freeplane.features.mode.mindmapmode.MModeController;
import org.freeplane.features.ui.IMapViewManager;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewScrollPane;
import org.freeplane.view.swing.map.overview.MapViewPane;

import net.infonode.docking.View;
import net.infonode.docking.ViewSerializer;

/**
 * @author Dimitry Polivaev
 * 29.04.2013
 */
class MapViewSerializer implements ViewSerializer {
    private Collection<View> viewsToBeRemoved = new ArrayList<View>();
    private List<View> restoredViews = new ArrayList<>();
    private List<URL> notRestoredMapUrls = new ArrayList<>();
    private final Map<File, List<View>> placeholders = new HashMap<>();

	public void writeView(View view, ObjectOutputStream out) throws IOException {
    	if(view.isDisplayable()) {
    		Component component = MapViewDockingWindows.getContainedMapView(view);
    		if (component instanceof MapView) {
    			MapView mapView = (MapView) component;
    			if(mapView.getModeController().getModeName().equals(MModeController.MODENAME)
    					&& ! mapView.getMap().containsExtension(DocuMapAttribute.class)){
    				out.writeBoolean(true);
    				out.writeUTF(mapView.getModeController().getModeName());
    				out.writeObject(mapView.getMap().getURL());
    				return;
    			}
            }
    	}
    	out.writeBoolean(false);
    }

    public View readView(ObjectInputStream in) throws IOException {
        URL mapUrl = null;
        try {
            if (!in.readBoolean())
                return newViewToBeRemoved();
            String modeName = in.readUTF();
            mapUrl = (URL) in.readObject();
            if (mapUrl == null)
                return newViewToBeRemoved();

            Controller controller = Controller.getCurrentController();
            controller.selectMode(modeName);
            ModeController modeController = Controller.getCurrentModeController();
            MapController mapController = modeController.getMapController();
            mapController.openMap(mapUrl);
            IMapViewManager viewManager = controller.getMapViewManager();
            if (!viewManager.tryToChangeToMapView(mapUrl))
                return newViewToBeRemoved(mapUrl, null);

            MapView mapView = (MapView) viewManager.getMapViewComponent();
            if (mapView.getParent() != null) {
                mapController.createMapView(mapView.getMap());
                mapView = (MapView) viewManager.getMapViewComponent();
            }
            View restoredView = newDockedView(mapView, mapView.getName());
            if (restoredView == null)
                return newViewToBeRemoved(mapUrl, null);

            restoredViews.add(restoredView);
            return restoredView;
        }
        catch (Exception e) {
            return newViewToBeRemoved(mapUrl, e);
        }
    }

    List<View> takeRestoredViews() {
        List<View> views = restoredViews;
        restoredViews = new ArrayList<>();
        return views;
    }

    List<URL> takeNotRestoredMapUrls() {
        List<URL> urls = notRestoredMapUrls;
        notRestoredMapUrls = new ArrayList<>();
        return urls;
    }

    private View newViewToBeRemoved(URL mapUrl, Exception cause) {
        if (mapUrl == null)
            return newViewToBeRemoved();
        notRestoredMapUrls.add(mapUrl);
        LogUtils.warn("Could not restore the map view for " + mapUrl, cause);
        final File file = Compat.urlToFile(mapUrl);
        if (file == null)
            return newViewToBeRemoved();
        final View placeholder = new View(file.getName(), null, new JPanel());
        placeholders.computeIfAbsent(file, key -> new ArrayList<>()).add(placeholder);
        return placeholder;
    }

    View takePlaceholder(File file) {
        final List<View> filePlaceholders = placeholders.get(file);
        if (filePlaceholders == null)
            return null;
        final View placeholder = filePlaceholders.remove(filePlaceholders.size() - 1);
        if (filePlaceholders.isEmpty())
            placeholders.remove(file);
        return placeholder;
    }

    void closePlaceholders() {
        for (List<View> filePlaceholders : placeholders.values()) {
            for (View placeholder : filePlaceholders)
                placeholder.close();
        }
        placeholders.clear();
    }

	private View newViewToBeRemoved() {
	    View view = new View("", null, new JPanel());
	    viewsToBeRemoved.add(view);
		return view;
    }

	protected View newDockedView(final Component pNewMap, final String title) {
		if(pNewMap.getParent() != null)
			return null;
		MapViewScrollPane mapViewScrollPane = new MapViewScrollPane();
		mapViewScrollPane.getViewport().setView(pNewMap);
		final MapViewPane mapViewPane = new MapViewPane(mapViewScrollPane);
		mapViewScrollPane.addViewportReservedAreaSupplier(mapViewPane::getMapOverviewReservedArea);
        final View viewFrame = new ConnectedToMenuView(title, null, mapViewPane);
        ((MapView) pNewMap).setCustomizedTabNameSupplier(() -> CustomTabTitleProvider.getCustomizedTabName(viewFrame));
	    return viewFrame;
	}

	public void removeDummyViews() {
	    for(View view : viewsToBeRemoved)
	    	view.close();
	    viewsToBeRemoved.clear();
    }




}