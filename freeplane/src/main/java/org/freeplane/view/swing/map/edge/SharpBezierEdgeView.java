/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2008 Joerg Mueller, Daniel Polansky, Christian Foltin, Dimitry Polivaev
 *
 *  This file is modified by Dimitry Polivaev in 2008.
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
package org.freeplane.view.swing.map.edge;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Stroke;

import org.freeplane.core.ui.components.UITools;
import org.freeplane.view.swing.map.NodeView;
import org.freeplane.view.swing.map.link.CollisionDetector;

/**
 * This class represents a sharp Edge of a MindMap.
 */
public class SharpBezierEdgeView extends SharpEdgeView {
	private static final float XCTRL = 12;
	private SharpBezierGeometry geometry;

	SharpBezierEdgeView(NodeView source, NodeView target, Component paintedComponent,
			boolean highlightsAscendantEdge, boolean startsAtNodeCenter) {
		super(source, target, paintedComponent, highlightsAscendantEdge, startsAtNodeCenter);
	}

	@Override
	public Stroke getStroke() {
		return UITools.createStroke(SharpEdgeBase.OUTLINE_STROKE, getDash(), BasicStroke.JOIN_ROUND);
	}

	@Override
	protected void draw(final Graphics2D g) {
		paintShape(g, update().shape(), true);
	}

	private SharpBezierGeometry update() {
		final int[] endDirection = SharpEdgeBase.direction(getEndConnectorLocation());
		final float endHalfWidth = SharpEdgeBase.endHalfWidth(targetBorderWidth());
		geometry = new SharpBezierGeometry(startPoint(), endPoint(), endDirection[0], endDirection[1],
				startHalfWidth(), endHalfWidth, getMap().getZoom() * XCTRL, sourceShape(), compactStartSide);
		return geometry;
	}

	@Override
	public boolean detectCollision(final Point p) {
		if (isClippedAtSource(p))
			return false;
		final SharpBezierGeometry current = geometry != null ? geometry : update();
		return new CollisionDetector().detectCollision(p, current.centerLine());
	}
}
