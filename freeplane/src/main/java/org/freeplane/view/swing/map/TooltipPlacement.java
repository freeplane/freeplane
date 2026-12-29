package org.freeplane.view.swing.map;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;

import javax.swing.JComponent;

class TooltipPlacement {
    static Rectangle bounds(JComponent component, Point location, Point origin, Dimension size, Rectangle screen) {
        boolean above = location == null && NodeTooltipManager.TOOLTIP_LOCATION_ABOVE.equals(
                component.getClientProperty(NodeTooltipManager.TOOLTIP_LOCATION_PROPERTY));
        int x = location == null ? 0 : location.x;
        int y = location != null ? location.y : above ? -size.height : component.getHeight() - 1;
        if (location != null && component instanceof MainView) {
            int rightmost = screen.x + screen.width - size.width;
            x = Math.max(screen.x, Math.min(origin.x + x, rightmost)) - origin.x;
        }
        int screenY = origin.y + y;
        int availableHeight = above ? screenY - screen.y : screen.y + screen.height - screenY;
        if (availableHeight <= 0)
            return null;
        return new Rectangle(x, y, size.width, Math.min(availableHeight, size.height));
    }
}
