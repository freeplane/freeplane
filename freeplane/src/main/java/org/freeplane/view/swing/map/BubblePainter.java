/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2008 Joerg Mueller, Daniel Polansky, Christian Foltin, Dimitry Polivaev
 *
 *  This file is modified by Dimitry Polivaev in 2008.
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General License as published by
 *  the Free Software Foundation, either version 2 of the License, or
 *  (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General License for more details.
 *
 *  You should have received a copy of the GNU General License
 *  along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package org.freeplane.view.swing.map;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;

import org.freeplane.api.Dash;
import org.freeplane.features.nodestyle.NodeGeometryModel;

class BubblePainter extends RectanglePainter {


    BubblePainter(MainView mainView, NodeGeometryModel shapeConfiguration) {
		super(mainView, shapeConfiguration);
	}

	@Override
	Shape getPaintedShape() {
		final Rectangle bounds = borderBounds();
		final int arcWidth = getArcWidth();
		return new RoundRectangle2D.Double(bounds.x, bounds.y, bounds.width, bounds.height, arcWidth, arcWidth);
	}

	@Override
	void paintNodeShape(final Graphics2D g) {
		final Rectangle bounds = borderBounds();
		final int arcWidth = getArcWidth();
		g.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, arcWidth, arcWidth);
	}

    private int getArcWidth() {
        int minimumArcWidth = mainView.getNodeView().getMap().getZoomed(10);
        return minimumArcWidth;
    }

	@Override
	void paintBackground(final Graphics2D graphics, final Color color) {
		graphics.setColor(color);
		final int borderWidth = mainView.getPaintedBorderWidth();
		int arcWidth =  getArcWidth() + 1 - borderWidth;
		final int overlapWidth = mainView.getDash() == Dash.SOLID  ? 1 : 0;
		if(arcWidth > 0)
			graphics.fillRoundRect(borderWidth, borderWidth, mainView.getWidth() - 2 * borderWidth + overlapWidth, mainView.getHeight() - 2 * borderWidth + overlapWidth, arcWidth, arcWidth);
		else
			graphics.fillRect(borderWidth, borderWidth, mainView.getWidth() - 2 * borderWidth + overlapWidth, mainView.getHeight() - 2 * borderWidth + overlapWidth);
	}

}
