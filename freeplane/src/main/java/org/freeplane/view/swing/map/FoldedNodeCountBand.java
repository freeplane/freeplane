package org.freeplane.view.swing.map;

import java.awt.Color;

import org.freeplane.core.resources.ResourceController;

enum FoldedNodeCountBand {
    WHITE(Color.WHITE, Color.BLACK),
    YELLOW(new Color(0xF2C300), Color.BLACK),
    ORANGE(new Color(0xEE7B00), Color.BLACK),
    RED(new Color(0xD82C1F), Color.WHITE);

    private final Color color;
    private final Color textColor;

    FoldedNodeCountBand(Color color, Color textColor) {
        this.color = color;
        this.textColor = textColor;
    }

    static FoldedNodeCountBand of(FoldedNodeCount count) {
        ResourceController resources = ResourceController.getResourceController();
        return of(count.getValue(),
                resources.getIntProperty(FoldedNodeCount.WHITE_LIMIT_PROPERTY),
                resources.getIntProperty(FoldedNodeCount.YELLOW_LIMIT_PROPERTY),
                resources.getIntProperty(FoldedNodeCount.ORANGE_LIMIT_PROPERTY));
    }

    static FoldedNodeCountBand of(int count, int whiteLimit, int yellowLimit, int orangeLimit) {
        if (count <= whiteLimit)
            return WHITE;
        if (count <= yellowLimit)
            return YELLOW;
        if (count <= orangeLimit)
            return ORANGE;
        return RED;
    }

    Color getColor() {
        return color;
    }

    Color getTextColor() {
        return textColor;
    }
}
