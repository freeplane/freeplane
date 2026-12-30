package org.freeplane.view.swing.map;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import org.freeplane.core.ui.components.UITools;

class FoldedNodeCountBadge {
    private static final FontRenderContext UNSCALED = new FontRenderContext(null, true, true);
    private static final float OUTLINE_WIDTH = UITools.FONT_SCALE_FACTOR;
    private static final float HIGHLIGHTED_OUTLINE_WIDTH = 2 * OUTLINE_WIDTH;
    private static final float REFERENCE_FONT_SIZE = 100f;
    private static final float MINIMUM_FONT_SIZE = 5f;
    private static final double HEIGHT_RATIO = 0.8;
    private static final double MAXIMUM_TEXT_HEIGHT_RATIO = 0.6;
    private static final double MAXIMUM_TEXT_WIDTH_RATIO = 0.84;

    private final String label;
    private final FoldedNodeCountBand band;
    private final Color outlineColor;
    private final boolean isHighlighted;

    FoldedNodeCountBadge(String label, FoldedNodeCountBand band, Color outlineColor, boolean isHighlighted) {
        this.label = label;
        this.band = band;
        this.outlineColor = outlineColor;
        this.isHighlighted = isHighlighted;
    }

    void paint(Graphics2D graphics, Font font, Rectangle bounds) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            RoundRectangle2D shape = shapeInside(bounds, OUTLINE_WIDTH);
            g.setColor(band.getColor());
            g.fill(shape);
            float outlineWidth = isHighlighted ? HIGHLIGHTED_OUTLINE_WIDTH : OUTLINE_WIDTH;
            g.setColor(outlineColor);
            g.setStroke(new BasicStroke(outlineWidth));
            g.draw(shapeInside(bounds, outlineWidth));
            paintLabel(g, font, shape.getBounds2D());
        }
        finally {
            g.dispose();
        }
    }

    private RoundRectangle2D shapeInside(Rectangle bounds, float outlineWidth) {
        double width = Math.max(0, bounds.width - outlineWidth);
        double height = Math.max(0, bounds.height * HEIGHT_RATIO - outlineWidth);
        return new RoundRectangle2D.Double(bounds.getCenterX() - width / 2, bounds.getCenterY() - height / 2,
                width, height, height, height);
    }

    private void paintLabel(Graphics2D g, Font font, Rectangle2D area) {
        Font referenceFont = font.deriveFont(Font.BOLD, REFERENCE_FONT_SIZE);
        Rectangle2D referenceBounds = textBounds(referenceFont);
        double scale = Math.min(area.getWidth() * MAXIMUM_TEXT_WIDTH_RATIO / referenceBounds.getWidth(),
                area.getHeight() * MAXIMUM_TEXT_HEIGHT_RATIO / referenceBounds.getHeight());
        float fontSize = (float) (REFERENCE_FONT_SIZE * scale);
        if (fontSize < MINIMUM_FONT_SIZE)
            return;
        Font labelFont = referenceFont.deriveFont(fontSize);
        Rectangle2D labelBounds = textBounds(labelFont);
        g.setFont(labelFont);
        g.setColor(band.getTextColor());
        g.drawString(label, (float) (area.getCenterX() - labelBounds.getCenterX()),
                (float) (area.getCenterY() - labelBounds.getCenterY()));
    }

    private Rectangle2D textBounds(Font font) {
        return font.createGlyphVector(UNSCALED, label).getVisualBounds();
    }
}
