/*
 *  Freeplane - mind map editor
 *  Copyright (C) 2011 dimitry
 *
 *  This file author is dimitry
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

/**
 * @author Dimitry Polivaev
 * May 8, 2011
 */
import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Point2D;

import org.freeplane.core.ui.components.UITools;
import org.freeplane.features.nodestyle.NodeStyleShape;
import org.freeplane.view.swing.map.MainView;
import org.freeplane.view.swing.map.MainView.ConnectorLocation;
import org.freeplane.view.swing.map.NodeView;

public abstract class SharpEdgeView extends EdgeView {
    private final boolean startsAtNodeCenter;
    private final Point sourceOrigin;
    protected final ConnectorLocation compactStartSide;

    protected SharpEdgeView(NodeView source, NodeView target, Component paintedComponent,
            boolean highlightsAscendantEdge, boolean startsAtNodeCenter) {
        super(source, target, paintedComponent, highlightsAscendantEdge, startsAtNodeCenter);
        this.startsAtNodeCenter = startsAtNodeCenter;
        final MainView view = source.getMainView();
        if (startsAtNodeCenter) {
            sourceOrigin = new Point(start.x - view.getWidth() / 2, start.y - view.getHeight() / 2);
        }
        else {
            sourceOrigin = new Point();
            UITools.convertPointToAncestor(view, sourceOrigin, paintedComponent);
        }
        if (startsAtNodeCenter && !source.isRoot() && source.isAutoCompactLayoutEnabled()) {
            Rectangle bounds = view.getPaintedShape().getBounds();
            bounds.translate(sourceOrigin.x, sourceOrigin.y);
            bounds.grow(-1, -1);
            compactStartSide = selectStartSide(bounds, endPoint());
            setShapeStart(sideMidpoint(bounds, compactStartSide));
        }
        else
            compactStartSide = null;
    }

    private ConnectorLocation selectStartSide(Rectangle bounds, Point2D.Float endpoint) {
        ConnectorLocation selected = getStartConnectorLocation();
        ConnectorLocation horizontal = endpoint.x <= bounds.getMinX() ? ConnectorLocation.LEFT
                : endpoint.x >= bounds.getMaxX() ? ConnectorLocation.RIGHT : null;
        ConnectorLocation vertical = endpoint.y <= bounds.getMinY() ? ConnectorLocation.TOP
                : endpoint.y >= bounds.getMaxY() ? ConnectorLocation.BOTTOM : null;
        if (selected == horizontal || selected == vertical)
            return selected;
        if (vertical != null && (horizontal == null || getSource().usesHorizontalLayout()))
            return vertical;
        return horizontal != null ? horizontal : selected;
    }

    private static Point sideMidpoint(Rectangle bounds, ConnectorLocation side) {
        int[] direction = SharpEdgeBase.direction(side);
        Point point = new Point();
        point.setLocation(bounds.getCenterX() + direction[0] * bounds.getWidth() / 2,
                bounds.getCenterY() + direction[1] * bounds.getHeight() / 2);
        return point;
    }

    protected final Point2D.Float startPoint() {
        return new Point2D.Float(start.x, start.y);
    }

    protected final Point2D.Float endPoint() {
        final MainView view = getTarget().getMainView();
        // A Fork underline is painted to the full width; its right connector is the last pixel inside it.
        final int x = getEndConnectorLocation() == ConnectorLocation.RIGHT
                && view.getShapeConfiguration().getShape() == NodeStyleShape.fork ? end.x + 1 : end.x;
        return new Point2D.Float(x, end.y);
    }

    protected final float startHalfWidth() {
        return getMap().getZoomed(getWidth() + 1);
    }

    protected final float targetBorderWidth() {
        return getTarget().getMainView().getPaintedBorderWidth();
    }

    protected final Shape sourceShape() {
        return startsAtNodeCenter ? paintedSourceShape() : null;
    }

    protected final void paintShape(Graphics2D g, Shape shape, boolean drawsOutline) {
        final Graphics2D graphics = clipsAtSource() ? clipAtSource(g, shape) : g;
        try {
            graphics.fill(shape);
            if (drawsOutline)
                graphics.draw(shape);
        }
        finally {
            if (graphics != g)
                graphics.dispose();
        }
    }

    protected final boolean isClippedAtSource(Point p) {
        return clipsAtSource() && paintedSourceShape().contains(p);
    }

    private boolean clipsAtSource() {
        return !startsAtNodeCenter && !getMap().paintsConnectorsBehindNodes();
    }

    private Shape paintedSourceShape() {
        return AffineTransform.getTranslateInstance(sourceOrigin.x, sourceOrigin.y)
                .createTransformedShape(getSource().getMainView().getPaintedShape());
    }

    private Graphics2D clipAtSource(Graphics2D g, Shape shape) {
        final Rectangle bounds = shape.getBounds();
        bounds.grow(1, 1);
        final Shape sourceShape = paintedSourceShape();
        if (!sourceShape.intersects(bounds))
            return g;
        final Area clip = new Area(bounds);
        clip.subtract(new Area(sourceShape));
        final Graphics2D clipped = (Graphics2D) g.create();
        clipped.clip(clip);
        return clipped;
    }
}
