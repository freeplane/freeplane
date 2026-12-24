package org.freeplane.core.ui.components.html;

import javax.swing.text.Element;

import org.freeplane.api.Quantity;

public final class TooltipHtml {
    private static final String WRAPPING_WIDTH = "data-wrap-width";

    private TooltipHtml() {
    }

    public static String openDiv(String style, float zoom, Quantity<?>... widths) {
        int maximum = 0;
        for (Quantity<?> width : widths)
            if (width != null)
                maximum = Math.max(maximum, (int) (zoom * width.toBaseUnits() + 0.5d));
        String attribute = maximum > 0 ? " " + WRAPPING_WIDTH + "=\"" + maximum + "\"" : "";
        return "<div style=\"" + style + "\"" + attribute + ">";
    }

    static int wrappingWidth(Element paragraph, int availableWidth) {
        for (Element element = paragraph; element != null; element = element.getParentElement()) {
            Object value = element.getAttributes().getAttribute(WRAPPING_WIDTH);
            if (value == null)
                continue;
            try {
                int width = Integer.parseInt(value.toString());
                return width > 0 ? Math.min(width, availableWidth) : availableWidth;
            }
            catch (NumberFormatException e) {
                return availableWidth;
            }
        }
        return availableWidth;
    }
}
