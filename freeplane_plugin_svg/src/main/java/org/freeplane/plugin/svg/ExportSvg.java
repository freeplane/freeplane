/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2008 Joerg Mueller, Daniel Polansky, Christian Foltin, Dimitry Polivaev
 *
 *  This file author is Christian Foltin
 *  It is modified by Dimitry Polivaev in 2008.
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
package org.freeplane.plugin.svg;

import org.apache.batik.svggen.SVGGraphics2D;
import org.freeplane.core.resources.ResourceController;
import org.freeplane.core.ui.components.UITools;
import org.freeplane.core.util.LogUtils;
import org.freeplane.features.export.mindmapmode.ExportController;
import org.freeplane.features.map.MapModel;
import org.freeplane.features.map.NodeModel;
import org.freeplane.features.mode.Controller;
import org.freeplane.view.swing.map.MapView;
import org.freeplane.view.swing.map.MapViewExportCapture;
import org.w3c.dom.Element;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.util.List;
import java.util.function.BiConsumer;

class ExportSvg extends ExportVectorGraphic {
    private final BiConsumer<String, Exception> onFailure;

    ExportSvg() {
        this((message, failure) -> {
            LogUtils.warn(failure);
            UITools.errorMessage(message);
        });
    }

    ExportSvg(BiConsumer<String, Exception> onFailure) {
        this.onFailure = onFailure;
    }

	public void export(List<NodeModel> branches, File chosenFile) {
		MapModel map = branches.get(0).getMap();
		if (!ExportController.getContoller().checkCurrentMap(map)){
			return;
		}
		try {
			final MapView view = (MapView) Controller.getCurrentController().getMapViewManager().getMapViewComponent();
			if (view == null) {
				return;
			}
			Controller.getCurrentController().getViewController().setWaitingCursor(true);
            SvgExportText text = SvgExportText.fromPreferences(ResourceController.getResourceController());
            if (text != null && text.embedsFonts())
                text.trackSelectableText();
            SVGGraphics2D graphics = text == null ? createSVGGraphics2D(view) : capture(view, text);
            try {
                Element root = text == null ? graphics.getRoot()
                        : graphics.getRoot(graphics.getDOMFactory().getDocumentElement());
                if (text != null)
                    text.addToSvg(root);
                try (OutputStreamWriter output = new OutputStreamWriter(new BufferedOutputStream(new FileOutputStream(chosenFile)), "UTF-8")) {
                    graphics.stream(root, output);
                }
            } finally {
                graphics.dispose();
            }
		}
		catch (final Exception ex) {
			onFailure.accept(ex.getLocalizedMessage(), ex);
		}
		finally{
			Controller.getCurrentController().getViewController().setWaitingCursor(false);
		}
	}

    private SVGGraphics2D capture(MapView view, SvgExportText text) {
        return new MapViewExportCapture(view).capturePrinting(text.fontResolver(), initialBounds -> {
            SVGGraphics2D graphics = createSVGGraphics2D(new Dimension(initialBounds.width, initialBounds.height), text);
            try {
                view.print(graphics);
                Rectangle bounds = view.getInnerBounds();
                graphics.setSVGCanvasSize(bounds.getSize());
                Element root = graphics.getDOMFactory().getDocumentElement();
                root.setAttribute("viewBox", bounds.x + " " + bounds.y + " " + bounds.width + " " + bounds.height);
                return graphics;
            } catch (RuntimeException | Error failure) {
                graphics.dispose();
                throw failure;
            }
        });
    }

}
